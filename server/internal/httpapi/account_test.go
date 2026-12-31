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
	"path/filepath"
	"regexp"
	"strings"
	"testing"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/config"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/group"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
	"github.com/Federiko98-Development/yatzo/server/internal/store"
)

type inbox struct{ subject string }

func (i *inbox) Send(_ string, m account.Message) error { i.subject = m.Subject; return nil }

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
	t.Cleanup(db.Close)
	for _, email := range []string{"anna@example.com", "bruno@example.com"} { // left by an earlier run
		if u, err := db.UserByEmail(ctx, email, "it"); err == nil {
			_ = db.DeleteUser(ctx, u.ID)
		}
	}
	web := t.TempDir()
	if err := os.WriteFile(filepath.Join(web, "index.html"), []byte("the app"), 0o600); err != nil {
		t.Fatal(err)
	}
	hub, mail := lobby.NewHub(db), &inbox{}
	accounts, err := account.New(account.Options{RPID: "localhost", RPOrigins: []string{"http://localhost"}, Admins: []string{"anna@example.com"}}, db, mail, hub)
	if err != nil {
		t.Fatal(err)
	}
	h, err := New(config.Config{PublicURL: "http://localhost", WebDir: web}, db, hub, accounts, group.New(db, accounts, hub, "http://localhost"))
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
	l.Players = append(l.Players,
		game.Player{ID: "p8", Name: "Carla", Removed: true, Quit: true, Sheet: rules.Sheet{{Category: rules.Chance, Value: 30}}},
		game.Player{ID: "p9", Name: "Dario", Removed: true})
	if err := db.SaveLobby(ctx, l); err != nil {
		t.Fatal(err)
	}
	if list := phone.games(); len(list) != 1 || strings.Contains(toJSON(list), device(phone)) {
		t.Errorf("history of the guest: %v", list)
	} else if seen := toJSON(list); !strings.Contains(seen, `"quitters":[{"avatar":0,"me":false,"name":"Carla","total":30}]`) || strings.Contains(seen, "Dario") {
		t.Errorf("who abandoned the game: %v", seen)
	}

	me := login(phone, "anna@example.com")
	if me["email"] != "anna@example.com" || me["admin"] != true {
		t.Errorf("me: %v", me)
	}
	if list := phone.games(); len(list) != 0 {
		t.Errorf("games of the device must wait for the import: %v", list)
	}
	if me = phone.call(200, "PATCH", "/api/me", `{"name":" Anna ","avatar":13}`); me["name"] != "Anna" || me["avatar"] != 13.0 || me["diceSets"] != 511.0 || me["golden"] != true || me["premium"] != true || me["dice"] != true {
		t.Errorf("an admin has everything: %v", me)
	}
	if u, err := db.UserByEmail(ctx, "anna@example.com", "it"); err != nil || u.DiceSets != 0 || u.Golden || u.Premium {
		t.Errorf("what an admin has not won must not be saved: %+v %v", u, err)
	}
	for _, medal := range phone.call(200, "GET", "/api/me", "")["medals"].([]any) {
		if len(medal.(map[string]any)["won"].([]any)) > 0 {
			t.Errorf("an admin wins medals like everyone else: %v", medal)
		}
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
	if me := login(stranger, "bruno@example.com"); me["admin"] != false {
		t.Errorf("anyone is an admin: %v", me)
	}
	stranger.call(404, "GET", "/api/games/"+code, "")
	if len(stranger.games()) != 0 {
		t.Error("a stranger sees the games of others")
	}
	stranger.call(400, "PATCH", "/api/me", `{"avatar":10}`)
	stranger.call(400, "PATCH", "/api/me", `{"avatar":13}`)
	stranger.call(200, "PATCH", "/api/me", `{"name":" Bruno ","avatar":10,"golden":true,"premium":true}`)
	if me := stranger.call(200, "PATCH", "/api/me", `{"golden":false}`); me["golden"] != true || me["premium"] != true || me["dice"] != true || me["name"] != "Bruno" {
		t.Errorf("the gold must stay: %v", me)
	}
	stranger.call(200, "PATCH", "/api/me", `{"diceSets":1}`)
	if me := stranger.call(200, "PATCH", "/api/me", `{"diceSets":1020}`); me["diceSets"] != 261.0 {
		t.Errorf("won dice must add up, without those that only the server gives: %v", me)
	}

	// The crown of an admin, and the page that only admins see.
	if me := tablet.call(200, "GET", "/api/me", ""); me["admin"] != true {
		t.Errorf("the admin is not one: %v", me)
	}
	crowns := func(b *browser, code string) string {
		member := device(b)
		l, err := db.LoadLobby(ctx, code)
		if err != nil {
			t.Fatal(err)
		}
		return toJSON(l.View(member, func(string) bool { return true }).Players)
	}
	if seen := crowns(guest, code); strings.Count(seen, `"crown":true`) != 1 {
		t.Errorf("crowns after the import: %s", seen)
	}
	secret := tablet.call(201, "POST", "/api/lobbies", `{"name":"Anna","options":{"joker":true}}`)["code"].(string)
	stranger.call(200, "POST", "/api/lobbies/"+secret+"/join", `{"name":"<b>Bruno</b>","crown":true}`)
	if seen := crowns(stranger, secret); strings.Count(seen, `"crown":true`) != 1 {
		t.Errorf("crowns in a new lobby: %s", seen)
	}
	if l, err = db.LoadLobby(ctx, secret); err != nil {
		t.Fatal(err)
	}
	l.Phase, l.Current = game.Playing, l.Players[0].ID
	l.Players[0].Sheet = rules.Sheet{{Category: rules.Chance, Value: 98765}}
	if err := db.SaveLobby(ctx, l); err != nil {
		t.Fatal(err)
	}
	page := func(b *browser) (string, http.Header) {
		t.Helper()
		res, err := b.http.Get(b.url + "/admin")
		if err != nil {
			t.Fatal(err)
		}
		defer res.Body.Close()
		data, _ := io.ReadAll(res.Body)
		return string(data), res.Header
	}
	for name, b := range map[string]*browser{"guest": guest, "other account": stranger} {
		if html, _ := page(b); html != "the app" {
			t.Errorf("admin page for a %s: %s", name, html)
		}
	}
	html, header := page(tablet)
	for _, want := range []string{"anna@example.com", "bruno@example.com", secret, "Round 2/13", "&lt;b&gt;Bruno&lt;/b&gt;", "1 in lobby, 1 da solo", "Oggi"} {
		if !strings.Contains(html, want) {
			t.Errorf("admin page without %q", want)
		}
	}
	for _, no := range []string{"98765", "<b>Bruno", device(tablet), "ZgotmplZ"} {
		if strings.Contains(strings.SplitN(html, "</style>", 2)[1], no) {
			t.Errorf("admin page shows %q", no)
		}
	}
	if header.Get("Cache-Control") != "no-store" || !strings.Contains(header.Get("Content-Security-Policy"), "default-src 'none'") {
		t.Errorf("headers of the admin page: %v", header)
	}

	// Only admins close a game, and never one that is over.
	closing := "/admin/lobbies/" + secret + "/close"
	guest.call(404, "POST", closing, "")
	stranger.call(404, "POST", closing, "")
	stranger.call(200, "GET", "/api/lobbies/"+secret, "")
	tablet.call(200, "POST", closing, "") // back to the page
	stranger.call(404, "GET", "/api/lobbies/"+secret, "")
	tablet.call(200, "POST", closing, "")
	tablet.call(200, "POST", "/admin/lobbies/"+code+"/close", "")
	tablet.call(200, "GET", "/api/games/"+code, "")

	tablet.call(204, "POST", "/api/auth/logout", "")
	if html, _ := page(tablet); html != "the app" {
		t.Error("admin page after signing out")
	}
	tablet.call(401, "GET", "/api/me", "")
	if len(phone.games()) != 2 {
		t.Error("signing out of one device must not touch the others")
	}

	phone.call(204, "DELETE", "/api/me", "")
	phone.call(401, "GET", "/api/me", "")
	seen := toJSON(guest.call(200, "GET", "/api/games/"+code, ""))
	if strings.Contains(seen, "Anna") || strings.Contains(seen, "crown") || !strings.Contains(seen, "Bruno") {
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
