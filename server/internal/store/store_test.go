package store

import (
	"context"
	"errors"
	"os"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Needs an empty PostgreSQL in YATZO_TEST_DATABASE_URL.
func TestLobbies(t *testing.T) {
	dsn := os.Getenv("YATZO_TEST_DATABASE_URL")
	if dsn == "" {
		t.Skip("YATZO_TEST_DATABASE_URL is not set")
	}
	ctx := context.Background()
	s, err := Open(ctx, dsn)
	if err != nil {
		t.Fatal(err)
	}
	defer s.Close()
	again, err := Open(ctx, dsn) // migrations already applied
	if err != nil {
		t.Fatal(err)
	}
	again.Close()

	l := game.New("ABC234", "anna", rules.Options{Joker: true}, time.Now())
	_ = l.Join("anna", "Anna", 0, false)
	_ = l.Join("bruno", "Bruno", 0, false)
	if err := s.CreateLobby(ctx, l); err != nil {
		t.Fatal(err)
	}
	if err := s.CreateLobby(ctx, l); !errors.Is(err, lobby.ErrCodeTaken) {
		t.Errorf("same code: %v", err)
	}
	_ = l.Apply("anna", game.Action{Type: "start"}, func(string) bool { return true })
	if err := s.SaveLobby(ctx, l); err != nil {
		t.Fatal(err)
	}
	got, err := s.LoadLobby(ctx, "ABC234")
	if err != nil || got.Phase != game.Playing || len(got.Players) != 2 || !got.Options.Joker {
		t.Errorf("loaded %+v, %v", got, err)
	}
	if _, err := s.LoadLobby(ctx, "NOPE22"); !errors.Is(err, lobby.ErrNotFound) {
		t.Errorf("missing lobby: %v", err)
	}
	if n, err := s.DeleteStaleLobbies(ctx); n != 0 || err != nil {
		t.Errorf("fresh lobby deleted: %d %v", n, err)
	}
	// Only this one: other packages test on the same database meanwhile.
	s.db.Exec("UPDATE lobbies SET updated_at = now() - interval '8 days' WHERE code = 'ABC234'")
	if n, err := s.DeleteStaleLobbies(ctx); n != 1 || err != nil {
		t.Errorf("stale lobby kept: %d %v", n, err)
	}
}
