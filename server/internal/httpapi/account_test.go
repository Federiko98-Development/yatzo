package httpapi

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"math/rand/v2"
	"net/http"
	"net/http/cookiejar"
	"net/http/httptest"
	"os"
	"regexp"
	"strings"
	"testing"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/config"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
	"github.com/Federiko98-Development/yatzo/server/internal/store"
)

type inbox struct{ subject string }

func (i *inbox) Send(_, subject, _ string) error { i.subject = subject; return nil }

type browser struct {
	t      *testing.T
	url    string
	device string
	http   http.Client
}

func (b *browser) call(want int, method, path, body string) map[string]any {
	b.t.Helper()
	req, _ := http.NewRequest(method, b.url+path, strings.NewReader(body))
	req.Header.Set("Authorization", "Bearer "+b.device)
	res, err := b.http.Do(req)
	if err != nil {
		b.t.Fatal(err)
	}
	defer res.Body.Close()
	data, _ := io.ReadAll(res.Body)
	if res.StatusCode != want {
		b.t.Fatalf("%s %s: got %d %s, want %d", method, path, res.StatusCode, data, want)
	}
	if len(data) > 0 && data[0] == '[' {
		data = []byte(`{"list":` + string(data) + `}`)
	}
	var out map[string]any
	_ = json.Unmarshal(data, &out)
	return out
}

func (b *browser) games() []any {
	b.t.Helper()
	return b.call(200, "GET", "/api/games", "")["list"].([]any)
}

// Needs a PostgreSQL in YATZO_TEST_DATABASE_URL.
func TestAccounts(t *testing.T) {
	dsn := os.Getenv("YATZO_TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("YATZO_TEST_DATABASE_URL is not set")
	}
	ctx := context.Background()
	db, err := store.Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = db.Close() })
	for _, email := range []string{"anna@example.com", "bruno@example.com"} { // left by an earlier run
		if u, err := db.UserByEmail(ctx, email, "it"); err == nil {
			_ = db.DeleteUser(ctx, u.ID)
		}
	}
	hub, mail := lobby.NewHub(db), &inbox{}
	accounts, err := account.New(account.Options{RPID: "localhost", RPOrigins: []string{"http://localhost"}}, db, mail, hub)
	if err != nil {
		t.Fatal(err)
	}
	h, err := New(config.Config{PublicURL: "http://localhost", WebDir: t.TempDir()}, db, hub, accounts)
	if err != nil {
		t.Fatal(err)
	}
	srv := httptest.NewServer(h)
	t.Cleanup(srv.Close)
	open := func() *browser {
		jar, _ := cookiejar.New(nil)
		return &browser{t: t, url: srv.URL, device: fmt.Sprintf("%064x", rand.Int64()), http: http.Client{Jar: jar}}
	}
	login := func(b *browser, email string) map[string]any {
		t.Helper()
		b.call(204, "POST", "/api/auth/code", `{"email":" `+strings.ToUpper(email)+`","language":"it"}`)
		code := regexp.MustCompile(`\d{6}`).FindString(mail.subject)
		return b.call(200, "POST", "/api/auth/verify", `{"email":"`+email+`","code":"`+code+`"}`)
	}

	phone := open()
	phone.call(401, "GET", "/api/me", "")
	phone.call(400, "POST", "/api/auth/code", `{"email":"a@b.it\r\nBcc: x@y.it"}`)
	phone.call(401, "POST", "/api/auth/verify", `{"email":"anna@example.com","code":"000000"}`)

	// A lobby game finished as a guest.
	device := func(b *browser) string {
		req := httptest.NewRequest("GET", "/", nil)
		req.Header.Set("Authorization", "Bearer "+b.device)
		id, _ := lobby.DeviceOf(req)
		return id
	}
	code := phone.call(201, "POST", "/api/lobbies", `{"name":"Anna","options":{"joker":true,"yahtzeeBonus":true}}`)["code"].(string)
	guest := open()
	guest.call(200, "POST", "/api/lobbies/"+code+"/join", `{"name":"Bruno"}`)
	l, err := db.LoadLobby(ctx, code)
	if err != nil {
		t.Fatal(err)
	}
	l.Phase = game.Revealed
	l.Players[0].Sheet = rules.Sheet{{Category: rules.Chance, Value: 20}}
	if err := db.SaveLobby(ctx, l); err != nil {
		t.Fatal(err)
	}
	if list := phone.games(); len(list) != 1 || strings.Contains(toJSON(list), device(phone)) {
		t.Errorf("history of the guest: %v", list)
	}

	me := login(phone, "anna@example.com")
	if me["email"] != "anna@example.com" || me["golden"] != false {
		t.Errorf("me: %v", me)
	}
	if list := phone.games(); len(list) != 0 {
		t.Errorf("games of the device must wait for the import: %v", list)
	}
	phone.call(400, "PATCH", "/api/me", `{"avatar":10}`)
	phone.call(200, "PATCH", "/api/me", `{"name":" Anna ","avatar":10,"golden":true,"premium":true}`)
	if me = phone.call(200, "PATCH", "/api/me", `{"golden":false}`); me["golden"] != true || me["premium"] != true || me["dice"] != true || me["name"] != "Anna" {
		t.Errorf("the gold must stay: %v", me)
	}

	solo := `{"finishedAt":1700000000000,"sheet":{"options":{"joker":true,"yahtzeeBonus":true},"moves":[` + fullSheet + `]}}`
	phone.call(400, "POST", "/api/games/import", `{"games":[`+strings.Replace(solo, `"value":25`, `"value":26`, 1)+`]}`)
	for range 2 {
		phone.call(204, "POST", "/api/games/import", `{"games":[`+solo+`],"device":true}`)
	}
	tablet := open()
	login(tablet, "anna@example.com")
	list := tablet.games()
	if len(list) != 2 || !strings.Contains(toJSON(list), `"me":true`) {
		t.Fatalf("history on another device: %v", list)
	}
	tablet.call(200, "GET", "/api/games/"+code, "")

	stranger := open()
	login(stranger, "bruno@example.com")
	stranger.call(404, "GET", "/api/games/"+code, "")
	if len(stranger.games()) != 0 {
		t.Error("a stranger sees the games of others")
	}

	tablet.call(204, "POST", "/api/auth/logout", "")
	tablet.call(401, "GET", "/api/me", "")
	if len(phone.games()) != 2 {
		t.Error("signing out of one device must not touch the others")
	}

	phone.call(204, "DELETE", "/api/me", "")
	phone.call(401, "GET", "/api/me", "")
	seen := toJSON(guest.call(200, "GET", "/api/games/"+code, ""))
	if strings.Contains(seen, "Anna") || !strings.Contains(seen, "Bruno") {
		t.Errorf("after deleting the account: %s", seen)
	}

	// Another site cannot act for a signed-in browser.
	req, _ := http.NewRequest("POST", srv.URL+"/api/auth/logout", nil)
	req.Header.Set("Origin", "https://evil.example")
	if res, err := http.DefaultClient.Do(req); err != nil || res.StatusCode != 403 {
		t.Errorf("foreign origin: %v %v", res, err)
	}
}

func toJSON(v any) string { data, _ := json.Marshal(v); return string(data) }

const fullSheet = `{"category":"ones","value":3},{"category":"twos","value":6},{"category":"threes","value":9},
{"category":"fours","value":12},{"category":"fives","value":15},{"category":"sixes","value":18},
{"category":"threeOfAKind","value":20},{"category":"fourOfAKind","value":22},{"category":"fullHouse","value":25},
{"category":"smallStraight","value":30},{"category":"largeStraight","value":40},{"category":"yahtzee","value":50},
{"category":"chance","value":17}`
