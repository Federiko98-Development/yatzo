package store

import (
	"context"
	"errors"
	"os"
	"reflect"
	"testing"
	"time"

	"github.com/go-webauthn/webauthn/webauthn"
	"github.com/jackc/pgx/v5"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

func open(t *testing.T) (*Store, string) {
	t.Helper()
	dsn := os.Getenv("YATZO_TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("YATZO_TEST_DATABASE_URL is not set")
	}
	s, err := Open(context.Background(), dsn)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(s.Close)
	return s, dsn
}

// run changes the data behind the back of the store.
func run(t *testing.T, dsn, sql string, args ...any) {
	t.Helper()
	ctx := context.Background()
	conn, err := pgx.Connect(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer conn.Close(ctx)
	if _, err := conn.Exec(ctx, sql, args...); err != nil {
		t.Fatal(err)
	}
}

func newUser(t *testing.T, s *Store, dsn, email string) account.User {
	t.Helper()
	run(t, dsn, "DELETE FROM users WHERE email = $1", email) // left by an earlier run
	u, err := s.UserByEmail(context.Background(), email, "en")
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = s.DeleteUser(context.Background(), u.ID) })
	return u
}

func TestUsers(t *testing.T) {
	ctx := context.Background()
	s, dsn := open(t)
	u := newUser(t, s, dsn, "carla@example.com")
	if u.ID == "" || u.Email != "carla@example.com" || u.Language != "en" || time.Since(u.CreatedAt).Abs() > time.Minute {
		t.Errorf("new user: %+v", u)
	}
	if again, err := s.UserByEmail(ctx, "carla@example.com", "it"); err != nil || !reflect.DeepEqual(again, u) {
		t.Errorf("same address: %+v, %v", again, err)
	}
	u.Name, u.Avatar, u.Language, u.Dice, u.Golden, u.Premium, u.DiceSets = "Carla", 7, "it", true, true, true, 5
	if err := s.SaveUser(ctx, u); err != nil {
		t.Fatal(err)
	}
	if got, err := s.User(ctx, u.ID); err != nil || !reflect.DeepEqual(got, u) {
		t.Errorf("saved %+v, got %+v, %v", u, got, err)
	}
	medals := game.Medals{"wins": {1, 2}}
	if err := s.SaveMedals(ctx, u.ID, medals); err != nil {
		t.Fatal(err)
	}
	u.Medal = "wins"
	if err := s.SaveUser(ctx, u); err != nil {
		t.Fatal(err)
	}
	u.Medals = medals // saving the rest leaves them there
	if got, err := s.User(ctx, u.ID); err != nil || !reflect.DeepEqual(got, u) {
		t.Errorf("medals: %+v, %v", got, err)
	}
	u.Name, u.Avatar, u.Dice = "", 0, false // zero values are values too
	_ = s.SaveUser(ctx, u)
	if got, _ := s.User(ctx, u.ID); !reflect.DeepEqual(got, u) {
		t.Errorf("cleared %+v, got %+v", u, got)
	}
	if _, err := s.User(ctx, "nobody"); !errors.Is(err, account.ErrNotFound) {
		t.Errorf("missing user: %v", err)
	}
}

func TestSessions(t *testing.T) {
	ctx := context.Background()
	s, dsn := open(t)
	u := newUser(t, s, dsn, "dario@example.com")
	expires := time.Now().Add(time.Hour).Truncate(time.Millisecond)
	for _, hash := range []string{"dario-1", "dario-2"} {
		if err := s.CreateSession(ctx, hash, u.ID, expires); err != nil {
			t.Fatal(err)
		}
	}
	if user, until, err := s.Session(ctx, "dario-1"); err != nil || user != u.ID || !until.Equal(expires) {
		t.Errorf("session: %s %v %v", user, until, err)
	}
	if err := s.ExtendSession(ctx, "dario-1", expires.Add(time.Hour)); err != nil {
		t.Fatal(err)
	}
	if _, until, _ := s.Session(ctx, "dario-1"); !until.Equal(expires.Add(time.Hour)) {
		t.Errorf("extended until %v", until)
	}
	_ = s.ExtendSession(ctx, "dario-2", time.Now().Add(-time.Minute))
	if _, _, err := s.Session(ctx, "dario-2"); !errors.Is(err, account.ErrNotFound) {
		t.Errorf("expired session: %v", err)
	}
	if err := s.DeleteExpiredSessions(ctx); err != nil {
		t.Fatal(err)
	}
	_ = s.ExtendSession(ctx, "dario-2", expires) // no longer there
	if _, _, err := s.Session(ctx, "dario-2"); !errors.Is(err, account.ErrNotFound) {
		t.Errorf("expired session kept: %v", err)
	}
	if err := s.DeleteSession(ctx, "dario-1"); err != nil {
		t.Fatal(err)
	}
	if _, _, err := s.Session(ctx, "dario-1"); !errors.Is(err, account.ErrNotFound) {
		t.Errorf("deleted session: %v", err)
	}
}

func TestPasskeys(t *testing.T) {
	ctx := context.Background()
	s, dsn := open(t)
	u, other := newUser(t, s, dsn, "elena@example.com"), newUser(t, s, dsn, "fabio@example.com")
	created := time.Now().Truncate(time.Millisecond)
	first := account.Passkey{ID: "elena-1", UserID: u.ID, CreatedAt: created, Credential: webauthn.Credential{
		ID: []byte{1, 2, 255}, PublicKey: []byte{4, 5}, Authenticator: webauthn.Authenticator{SignCount: 1},
	}}
	second := first
	second.ID, second.CreatedAt = "elena-2", created.Add(-time.Hour)
	for _, p := range []account.Passkey{first, second} {
		if err := s.SavePasskey(ctx, p); err != nil {
			t.Fatal(err)
		}
	}
	first.Credential.Authenticator.SignCount = 9
	if err := s.SavePasskey(ctx, first); err != nil {
		t.Fatal(err)
	}
	list, err := s.Passkeys(ctx, u.ID)
	if err != nil || len(list) != 2 || list[0].ID != "elena-2" { // the oldest first
		t.Fatalf("passkeys: %+v, %v", list, err)
	}
	if got := list[1]; got.UserID != u.ID || !got.CreatedAt.Equal(created) || !reflect.DeepEqual(got.Credential, first.Credential) {
		t.Errorf("saved %+v, got %+v", first, got)
	}
	stolen := first
	stolen.UserID = other.ID
	if err := s.SavePasskey(ctx, stolen); !errors.Is(err, errPasskeyTaken) {
		t.Errorf("took over a passkey: %v", err)
	}
	_ = s.DeletePasskey(ctx, other.ID, "elena-1")
	if list, _ := s.Passkeys(ctx, u.ID); len(list) != 2 {
		t.Error("deleted the passkey of someone else")
	}
	if err := s.DeletePasskey(ctx, u.ID, "elena-1"); err != nil {
		t.Fatal(err)
	}
	if list, _ := s.Passkeys(ctx, u.ID); len(list) != 1 {
		t.Errorf("after deleting one: %+v", list)
	}
}

func TestSoloGames(t *testing.T) {
	ctx := context.Background()
	s, dsn := open(t)
	u := newUser(t, s, dsn, "gina@example.com")
	play := func(at int64, value int) account.SoloGame {
		return account.SoloGame{UserID: u.ID, FinishedAt: at, Sheet: account.Sheet{
			Options: rules.Options{Joker: true}, Moves: rules.Sheet{{Category: rules.Chance, Value: value}},
		}}
	}
	if err := s.SaveSoloGames(ctx, nil); err != nil {
		t.Fatal(err)
	}
	if err := s.SaveSoloGames(ctx, []account.SoloGame{play(1, 10), play(2, 20)}); err != nil {
		t.Fatal(err)
	}
	// Sent again together with a new one: the known one stays as it was.
	if err := s.SaveSoloGames(ctx, []account.SoloGame{play(2, 30), play(3, 30)}); err != nil {
		t.Fatal(err)
	}
	list, err := s.SoloGames(ctx, u.ID)
	if err != nil || len(list) != 3 {
		t.Fatalf("games: %+v, %v", list, err)
	}
	for _, g := range list {
		if want := play(g.FinishedAt, int(g.FinishedAt)*10); !reflect.DeepEqual(g, want) {
			t.Errorf("saved %+v, got %+v", want, g)
		}
	}
	bad := []account.SoloGame{play(4, 5), {UserID: "nobody", FinishedAt: 1}}
	if err := s.SaveSoloGames(ctx, bad); err == nil {
		t.Error("saved the game of a missing user")
	}
	if list, _ := s.SoloGames(ctx, u.ID); len(list) != 3 {
		t.Error("a failed import must save nothing")
	}
}

func TestLobbiesOf(t *testing.T) {
	ctx := context.Background()
	s, dsn := open(t)
	run(t, dsn, "DELETE FROM lobbies WHERE code = 'DEF234'")
	t.Cleanup(func() { run(t, dsn, "DELETE FROM lobbies WHERE code = 'DEF234'") })
	l := game.New("DEF234", "device-h", rules.Options{}, time.Now())
	_ = l.Join("device-h", "Hugo", 0, false)
	_ = l.Join("device-i", "Irma", 1, false)
	l.Players[1].User = "user-i"
	if err := s.CreateLobby(ctx, l); err != nil {
		t.Fatal(err)
	}
	for _, c := range []struct {
		user, member string
		want         int
	}{{"", "device-h", 1}, {"user-i", "", 1}, {"user-i", "device-x", 1}, {"", "device-x", 0}, {"user-x", "device-h", 0}, {`"}]`, "", 0}} {
		if list, err := s.LobbiesOf(ctx, c.user, c.member); err != nil || len(list) != c.want || c.want == 1 && list[0].Code != "DEF234" {
			t.Errorf("%+v: %v, %v", c, list, err)
		}
	}
}
