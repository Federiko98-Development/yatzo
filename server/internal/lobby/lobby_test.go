package lobby

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"net/http/httptest"
	"slices"
	"strings"
	"sync"
	"testing"
	"time"

	"github.com/coder/websocket"
	"github.com/gin-gonic/gin"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

type fixture struct {
	*testing.T
	url string
	ctx context.Context
	hub *Hub
}

func newFixture(t *testing.T, store Store, grace time.Duration) (fixture, *httptest.Server) {
	gin.SetMode(gin.TestMode)
	hub := NewHub(store)
	hub.hostGrace = grace
	r := gin.New()
	hub.Register(r, "https://yatzo.example", func(*http.Request) string { return "" })
	srv := httptest.NewServer(r)
	t.Cleanup(srv.Close)
	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Second)
	t.Cleanup(cancel)
	return fixture{t, srv.URL, ctx, hub}, srv
}

func token(name string) string { return strings.Repeat(string("0123456789abcdef"[name[0]%16]), 64) }

func (f fixture) call(method, path, who, body string) (int, map[string]any) {
	f.Helper()
	req, _ := http.NewRequestWithContext(f.ctx, method, f.url+path, strings.NewReader(body))
	req.Header.Set("Authorization", "Bearer "+token(who))
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		f.Fatal(err)
	}
	defer res.Body.Close()
	data, _ := io.ReadAll(res.Body)
	var out map[string]any
	_ = json.Unmarshal(data, &out)
	return res.StatusCode, out
}

func (f fixture) create(who string) string {
	f.Helper()
	status, out := f.call("POST", "/api/lobbies", who, `{"name":"`+who+`","options":{"joker":true,"yahtzeeBonus":true}}`)
	if status != 201 {
		f.Fatalf("create: %d %v", status, out)
	}
	return out["code"].(string)
}

func (f fixture) join(code, who string) {
	f.Helper()
	if status, out := f.call("POST", "/api/lobbies/"+strings.ToLower(code)+"/join", who, `{"name":"`+who+`"}`); status != 200 {
		f.Fatalf("join: %d %v", status, out)
	}
}

type device struct {
	f  fixture
	ws *websocket.Conn
}

func (f fixture) dial(code, who string) device {
	f.Helper()
	ws, _, err := websocket.Dial(f.ctx, f.url+"/ws/lobbies/"+code, nil)
	if err != nil {
		f.Fatal(err)
	}
	f.Cleanup(func() { ws.CloseNow() })
	d := device{f, ws}
	d.send(`{"type":"hello","token":"` + token(who) + `"}`)
	return d
}

func (d device) send(message string) {
	d.f.Helper()
	if err := d.ws.Write(d.f.ctx, websocket.MessageText, []byte(message)); err != nil {
		d.f.Fatal(err)
	}
}

type message struct {
	game.View
	Error string `json:"-"`
}

// until reads messages until one satisfies want.
func (d device) until(what string, want func(message) bool) message {
	d.f.Helper()
	ctx, cancel := context.WithTimeout(d.f.ctx, 3*time.Second)
	defer cancel()
	for {
		_, data, err := d.ws.Read(ctx)
		if err != nil {
			d.f.Fatalf("waiting for %s: %v", what, err)
		}
		var m message
		var e errorMessage
		_ = json.Unmarshal(data, &m)
		_ = json.Unmarshal(data, &e)
		if e.Type == "error" {
			m.Error = e.Code
		}
		if want(m) {
			return m
		}
	}
}

func TestGameSurvivesARestart(t *testing.T) {
	store := NewMemoryStore()
	f, srv := newFixture(t, store, time.Minute)
	code := f.create("anna")
	f.join(code, "bruno")
	anna, bruno := f.dial(code, "anna"), f.dial(code, "bruno")
	anna.until("both online", func(m message) bool { return len(m.Players) == 2 && m.Players[1].Online })
	anna.send(`{"type":"start"}`)
	bruno.until("start", func(m message) bool { return m.Phase == game.Playing })
	bruno.send(`{"type":"move","turn":1,"move":{"category":"chance","value":20}}`)
	bruno.until("refusal", func(m message) bool { return m.Error == "not_allowed" })
	anna.send(`{"type":"move","turn":1,"move":{"category":"chance","value":20}}`)
	bruno.until("move", func(m message) bool { return m.Last != nil && m.Last.Move.Value == 20 && m.Players[0].Sheet == nil })
	srv.CloseClientConnections()

	f, _ = newFixture(t, store, time.Minute)
	m := f.dial(code, "bruno").until("same state", func(m message) bool { return m.Turn == 2 })
	if m.Current != m.Players[1].ID || m.Last == nil {
		t.Errorf("after the restart: %+v", m)
	}
}

func TestHostChange(t *testing.T) {
	f, _ := newFixture(t, NewMemoryStore(), 200*time.Millisecond)
	code := f.create("anna")
	f.join(code, "bruno")
	f.join(code, "carla")
	anna, bruno := f.dial(code, "anna"), f.dial(code, "bruno")
	anna.until("bruno", func(m message) bool { return m.Players[1].Online })
	carla := f.dial(code, "carla")
	anna.ws.CloseNow()
	bruno.until("role", func(m message) bool { return m.Host })
	carla.until("bruno host", func(m message) bool { return m.Players[1].Host && !m.Host })
	bruno.send(`{"type":"leave"}`)
	carla.until("role at once", func(m message) bool { return m.Host })
}

func TestCreatorIsHostAgain(t *testing.T) {
	store := NewMemoryStore()
	f, srv := newFixture(t, store, 200*time.Millisecond)
	code := f.create("anna")
	f.join(code, "bruno")
	anna, bruno := f.dial(code, "anna"), f.dial(code, "bruno")
	anna.until("bruno", func(m message) bool { return m.Players[1].Online })
	anna.send(`{"type":"start"}`)
	anna.ws.CloseNow()
	bruno.until("role", func(m message) bool { return m.Host })
	anna = f.dial(code, "anna")
	anna.until("role back", func(m message) bool { return m.Host && m.Players[0].Host })
	bruno.until("role returned", func(m message) bool { return !m.Host && m.Players[0].Host && !m.Players[1].Host })

	// Also after a restart of the server that happens while someone else is the host.
	anna.ws.CloseNow()
	bruno.until("role", func(m message) bool { return m.Host })
	srv.CloseClientConnections()
	f, _ = newFixture(t, store, time.Minute)
	bruno = f.dial(code, "bruno")
	bruno.until("still host", func(m message) bool { return m.Host })
	f.dial(code, "anna").until("role back", func(m message) bool { return m.Host })
	bruno.until("role returned", func(m message) bool { return !m.Host })
}

func TestStreakInALobby(t *testing.T) {
	store := NewMemoryStore()
	f, _ := newFixture(t, store, time.Minute)
	sheet := func(total int) rules.Sheet { return rules.Sheet{{Category: rules.Chance, Value: total}} }
	for i, code := range []string{"AAA222", "BBB222"} {
		l := game.New(code, "x", rules.Options{}, time.Unix(int64(i), 0))
		l.Phase, l.Ended = game.Revealed, time.Unix(int64(i), 0)
		l.Players = []game.Player{{ID: "1", User: "u1", Sheet: sheet(20)}, {ID: "2", Sheet: sheet(10)}}
		if err := store.CreateLobby(f.ctx, l); err != nil {
			t.Fatal(err)
		}
	}
	code := f.create("anna")
	anna := f.dial(code, "anna")
	anna.until("a guest without streak", func(m message) bool { return len(m.Players) == 1 && m.Players[0].Streak == 0 })
	r, err := f.hub.acquire(f.ctx, code)
	if err != nil {
		t.Fatal(err)
	}
	defer f.hub.release(r)
	if err := r.change(func(l *game.Lobby) error { l.Players[0].User = "u1"; return nil }); err != nil {
		t.Fatal(err)
	}
	if err := f.hub.refreshStreak(f.ctx, r, "u1"); err != nil {
		t.Fatal(err)
	}
	anna.until("streak", func(m message) bool { return m.Players[0].Streak == 2 })

	// Abandoning a game costs the streak.
	quits := &fakeQuits{}
	f.hub.Quits = quits
	f.join(code, "bruno")
	bruno := f.dial(code, "bruno")
	anna.send(`{"type":"start"}`)
	bruno.until("start", func(m message) bool { return m.Phase == game.Playing })
	anna.send(`{"type":"leave"}`)
	bruno.until("alone", func(m message) bool { return m.Players[0].Removed })
	for range 100 {
		if streak, err := f.hub.Streak(f.ctx, "u1"); err == nil && streak == 0 {
			return
		}
		time.Sleep(10 * time.Millisecond)
	}
	t.Error("who abandons a game keeps the streak")
}

func TestMedalsInALobby(t *testing.T) {
	f, _ := newFixture(t, NewMemoryStore(), time.Minute)
	medals := &fakeMedals{won: map[string]game.Medals{}}
	f.hub.Medals = medals
	code := f.create("anna")
	f.join(code, "bruno")
	anna, bruno := f.dial(code, "anna"), f.dial(code, "bruno")
	r, err := f.hub.acquire(f.ctx, code)
	if err != nil {
		t.Fatal(err)
	}
	defer f.hub.release(r)
	if err := r.change(func(l *game.Lobby) error {
		l.Phase = game.Finished
		for i, value := range []int{20, 19} {
			l.Players[i].User = []string{"u1", "u2"}[i]
			l.Players[i].Sheet = rules.Sheet{{Category: rules.Chance, Value: value}}
		}
		return nil
	}); err != nil {
		t.Fatal(err)
	}
	anna.send(`{"type":"reveal"}`)
	end := bruno.until("medals", func(m message) bool { return len(m.Medals) > 0 })
	want := []game.NewMedal{{Player: "p1", Kind: "photo", Level: 1, Of: 1, Goal: 1}, {Player: "p1", Kind: "wins", Level: 1, Of: 3, Goal: 1}}
	if !slices.Equal(end.Medals, want) {
		t.Errorf("medals of the game: %+v", end.Medals)
	}
	if card, err := f.hub.Card(f.ctx, "u2"); err != nil || card.Medal != nil || card.Games != 1 || card.Wins != 0 || card.Best != 19 {
		t.Errorf("card of the loser: %+v, %v", card, err)
	}
}

type fakeMedals struct {
	mu  sync.Mutex
	won map[string]game.Medals
}

func (m *fakeMedals) Medals(_ context.Context, user string) (game.Medals, string, error) {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.won[user], "", nil
}

func (m *fakeMedals) SaveMedals(_ context.Context, user string, medals game.Medals) error {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.won[user] = medals
	return nil
}

type fakeQuits struct {
	mu sync.Mutex
	at map[string]time.Time
}

func (q *fakeQuits) MarkQuit(_ context.Context, user string) error {
	q.mu.Lock()
	defer q.mu.Unlock()
	q.at = map[string]time.Time{user: time.Now()}
	return nil
}

func (q *fakeQuits) QuitAt(_ context.Context, user string) (time.Time, error) {
	q.mu.Lock()
	defer q.mu.Unlock()
	return q.at[user], nil
}

func TestAccess(t *testing.T) {
	f, _ := newFixture(t, NewMemoryStore(), time.Minute)
	code := f.create("anna")
	stranger := f.dial(code, "bruno")
	stranger.until("refusal", func(m message) bool { return m.Error == "not_member" })
	f.dial("ZZZZZZ", "bruno").until("refusal", func(m message) bool { return m.Error == "not_found" })

	if status, out := f.call("GET", "/api/lobbies/"+code, "bruno", ""); status != 200 || out["member"] != false {
		t.Errorf("preview: %d %v", status, out)
	}
	status, out := f.call("GET", "/api/lobbies/"+code+"/qr", "anna", "")
	if rows, _ := out["rows"].([]any); status != 200 || out["link"] != "https://yatzo.example/j/"+code || len(rows) < 21 {
		t.Errorf("qr: %d %v", status, out)
	}
	req, _ := http.NewRequest("GET", f.url+"/api/lobbies/"+code, nil)
	if res, err := http.DefaultClient.Do(req); err != nil || res.StatusCode != 400 {
		t.Errorf("without a token: %v %v", res, err)
	}
	last := 0
	for range 40 {
		last, _ = f.call("GET", "/api/lobbies/ZZZZZZ", "bruno", "")
	}
	if last != 429 {
		t.Errorf("guessing codes: got %d, want 429", last)
	}
}

func TestClose(t *testing.T) {
	store := NewMemoryStore()
	f, _ := newFixture(t, store, time.Minute)
	code := f.create("anna")
	f.join(code, "bruno")
	anna := f.dial(code, "anna")
	anna.until("online", func(m message) bool { return len(m.Players) == 2 })
	if err := f.hub.Close(f.ctx, code); err != nil {
		t.Fatal(err)
	}
	if _, _, err := anna.ws.Read(f.ctx); err == nil {
		t.Error("still connected to a closed lobby")
	}
	f.dial(code, "anna").until("refusal", func(m message) bool { return m.Error == "not_found" })
	if err := f.hub.Close(f.ctx, code); !errors.Is(err, ErrNotFound) {
		t.Errorf("closed twice: %v", err)
	}
	f.hub.mu.Lock()
	defer f.hub.mu.Unlock()
	if len(f.hub.rooms) > 1 { // the last connection may still be leaving
		t.Errorf("rooms left in memory: %d", len(f.hub.rooms))
	}
}

func TestRematch(t *testing.T) {
	store := NewMemoryStore()
	f, _ := newFixture(t, store, time.Minute)
	code := f.create("anna")
	f.join(code, "bruno")
	if status, out := f.call("POST", "/api/lobbies/"+code+"/rematch", "anna", ""); status != 409 {
		t.Errorf("rematch before the end: %d %v", status, out)
	}
	l, _ := store.LoadLobby(f.ctx, code)
	l.Phase = game.Revealed
	_ = store.SaveLobby(f.ctx, l)

	_, first := f.call("POST", "/api/lobbies/"+code+"/rematch", "bruno", "")
	_, second := f.call("POST", "/api/lobbies/"+code+"/rematch", "anna", "")
	if first["code"] == nil || first["code"] != second["code"] || first["code"] == code {
		t.Fatalf("rematch: %v, %v", first, second)
	}
	next, err := store.LoadLobby(f.ctx, first["code"].(string))
	if err != nil || len(next.Players) != 2 || next.Players[0].Name != "bruno" || next.Host != next.Players[0].Owner || !next.Options.Joker {
		t.Errorf("rematch lobby: %+v, %v", next, err)
	}
	if status, _ := f.call("POST", "/api/lobbies/"+code+"/rematch", "carla", ""); status != 409 {
		t.Errorf("a stranger joined the rematch: %d", status)
	}
}
