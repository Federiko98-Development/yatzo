package httpapi

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"math/rand/v2"
	"net/http"
	"net/http/cookiejar"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/config"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/group"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
	"github.com/Federiko98-Development/yatzo/server/internal/store"
)

// Needs a PostgreSQL in YATZO_TEST_DATABASE_URL.
func TestGroups(t *testing.T) {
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
	hub := lobby.NewHub(db)
	accounts, err := account.New(account.Options{RPID: "localhost", RPOrigins: []string{"http://localhost"}}, db, nil, hub)
	if err != nil {
		t.Fatal(err)
	}
	h, err := New(config.Config{WebDir: t.TempDir()}, db, hub, accounts, group.New(db, accounts, hub, "https://yatzo.example"))
	if err != nil {
		t.Fatal(err)
	}
	srv := httptest.NewServer(h)
	t.Cleanup(srv.Close)
	ids := map[string]string{}
	person := func(name string) *browser {
		t.Helper()
		email := strings.ToLower(name) + "@groups.example.com"
		u, err := db.UserByEmail(ctx, email, "it")
		if err != nil {
			t.Fatal(err)
		}
		t.Cleanup(func() { _ = db.DeleteUser(ctx, u.ID) })
		u.Name = name
		if err := db.SaveUser(ctx, u); err != nil {
			t.Fatal(err)
		}
		ids[name] = u.ID
		secret := fmt.Sprintf("%s-%x", name, rand.Int64())
		sum := sha256.Sum256([]byte(secret))
		if err := db.CreateSession(ctx, hex.EncodeToString(sum[:]), u.ID, time.Now().Add(time.Hour)); err != nil {
			t.Fatal(err)
		}
		jar, _ := cookiejar.New(nil)
		b := &browser{t: t, url: srv.URL, device: fmt.Sprintf("%064x", rand.Int64()), http: http.Client{Jar: jar}}
		req, _ := http.NewRequest("GET", srv.URL, nil)
		jar.SetCookies(req.URL, []*http.Cookie{{Name: "yatzo_session", Value: secret, Path: "/"}})
		return b
	}
	anna, bruno, carla := person("Anna"), person("Bruno"), person("Carla")
	guest := &browser{t: t, url: srv.URL, device: fmt.Sprintf("%064x", rand.Int64())}

	// A game from before the group.
	finish := func(digital bool, scores map[string]int) {
		t.Helper()
		l := game.New(fmt.Sprintf("T%x", rand.Int64()), "x", rules.Options{}, time.Now())
		l.Phase, l.Ended, l.Digital = game.Revealed, time.Now(), digital
		for name, value := range scores {
			l.Players = append(l.Players, game.Player{ID: name, Name: name, User: ids[name], Sheet: rules.Sheet{{Category: rules.Chance, Value: value}}})
		}
		if err := db.CreateLobby(ctx, l); err != nil {
			t.Fatal(err)
		}
	}
	finish(false, map[string]int{"Anna": 20, "Bruno": 10})
	finish(false, map[string]int{"Anna": 20, "Carla": 30})

	guest.call(401, "POST", "/api/groups", `{"name":"Noi"}`)
	anna.call(409, "POST", "/api/groups", `{"name":"  "}`)
	g := anna.call(200, "POST", "/api/groups", `{"name":" I soliti  noti "}`)
	path := "/api/groups/" + g["id"].(string)
	invite, ok := strings.CutPrefix(g["link"].(string), "https://yatzo.example/g/")
	if g["name"] != "I soliti noti" || !ok || len(invite) < 10 || len(g["qr"].([]any)) < 21 {
		t.Errorf("new group: %v", g)
	}

	// Nobody gets in, or reads anything, without the link.
	bruno.call(404, "GET", path, "")
	bruno.call(404, "PATCH", path, `{"name":"Mio"}`)
	bruno.call(404, "POST", "/api/groups/join", `{"invite":"nothing"}`)
	if p := toJSON(guest.call(200, "GET", "/api/groups/invite/"+invite, "")); !strings.Contains(p, "Anna") || strings.Contains(p, "example.com") || strings.Contains(p, ids["Anna"]) {
		t.Errorf("preview: %s", p)
	}
	guest.call(401, "POST", "/api/groups/join", `{"invite":"`+invite+`"}`)
	bruno.call(200, "POST", "/api/groups/join", `{"invite":"`+invite+`"}`)
	g = bruno.call(200, "POST", "/api/groups/join", `{"invite":"`+invite+`"}`) // twice is fine
	stats := g["stats"].(map[string]any)
	if len(g["members"].([]any)) != 2 || stats["games"] != 1.0 || strings.Contains(toJSON(g), "@") {
		t.Errorf("group of two: %v", g)
	}
	g = carla.call(200, "POST", "/api/groups/join", `{"invite":"`+invite+`"}`)
	if g["stats"].(map[string]any)["games"] != 2.0 {
		t.Errorf("group of three: %v", g["stats"])
	}

	// The medals of the account, and its card for the others.
	me := toJSON(anna.call(200, "GET", "/api/me", ""))
	if !strings.Contains(me, `"kind":"wins"`) || !strings.Contains(me, `"medal":"wins"`) || strings.Contains(me, "zeros") {
		t.Errorf("medals: %s", me)
	}
	anna.call(400, "PATCH", "/api/me", `{"medal":"photo"}`) // not won
	anna.call(200, "PATCH", "/api/me", `{"medal":"wins"}`)
	card := bruno.call(200, "GET", path+"/members/"+ids["Anna"], "")
	if card["games"] != 2.0 || card["wins"] != 1.0 || card["best"] != 20.0 || card["medal"].(map[string]any)["kind"] != "wins" || strings.Contains(toJSON(card), "@") {
		t.Errorf("card: %v", card)
	}
	guest.call(401, "GET", path+"/members/"+ids["Anna"], "")
	stranger := person("Dario")
	stranger.call(404, "GET", path+"/members/"+ids["Anna"], "")
	bruno.call(404, "GET", path+"/members/"+ids["Dario"], "")

	// In a lobby only who is in reads the card, and the end tells the new medals.
	code := anna.call(201, "POST", "/api/lobbies", `{"name":"Anna","options":{}}`)["code"].(string)
	stranger.call(404, "GET", "/api/lobbies/"+code+"/players/p1", "")
	bruno.call(200, "POST", "/api/lobbies/"+code+"/join", `{"name":"Bruno"}`)
	guest.call(200, "POST", "/api/lobbies/"+code+"/join", `{"name":"Guest"}`)
	if card = guest.call(200, "GET", "/api/lobbies/"+code+"/players/p1", ""); card["wins"] != 1.0 || strings.Contains(toJSON(card), ids["Anna"]) {
		t.Errorf("card in a lobby: %v", card)
	}
	bruno.call(404, "GET", "/api/lobbies/"+code+"/players/p3", "") // a guest has none
	bruno.call(404, "GET", "/api/lobbies/"+code+"/players/p9", "")

	// Digital games are a secret for who has not found the dice.
	finish(true, map[string]int{"Anna": 10, "Bruno": 15})
	if g = carla.call(200, "GET", path, ""); g["stats"].(map[string]any)["games"] != 3.0 || strings.Contains(toJSON(g), "digital") {
		t.Errorf("carla reads: %v", g)
	}
	anna.call(200, "PATCH", "/api/me", `{"dice":true}`)
	g = anna.call(200, "GET", path, "")
	if g["table"].(map[string]any)["games"] != 2.0 || g["digital"].(map[string]any)["games"] != 1.0 {
		t.Errorf("games apart: %v", g)
	}

	// A lobby for the group.
	lobbyFor := `{"name":"Bruno","options":{},"group":"` + g["id"].(string) + `"}`
	guest.call(409, "POST", "/api/lobbies", lobbyFor)
	code = bruno.call(201, "POST", "/api/lobbies", lobbyFor)["code"].(string)
	if seen := toJSON(anna.call(200, "GET", "/api/groups", "")); !strings.Contains(seen, `"code":"`+code+`"`) {
		t.Errorf("anna does not see the lobby: %s", seen)
	}

	// Only the oldest member looks after the group.
	bruno.call(409, "PATCH", path, `{"name":"Mio"}`)
	bruno.call(409, "DELETE", path+"/members/"+ids["Carla"], "")
	anna.call(200, "PATCH", path, `{"name":"Noi"}`)
	anna.call(204, "DELETE", path+"/members/"+ids["Carla"], "")
	carla.call(404, "GET", path, "")
	carla.call(404, "POST", "/api/groups/join", `{"invite":"`+invite+`"}`) // the old link
	anna.call(204, "DELETE", path+"/members/"+ids["Anna"], "")
	bruno.call(200, "PATCH", path, `{"name":"Mio"}`)
	bruno.call(204, "DELETE", "/api/me", "") // the last one: the group goes too
	if _, err := db.Group(ctx, g["id"].(string)); err == nil {
		t.Error("a group without members is still there")
	}
}
