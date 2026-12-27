package store

import (
	"context"
	"encoding/json"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/store/db"
)

const uniqueViolation = "23505"

func (s *Store) CreateLobby(ctx context.Context, l *game.Lobby) error {
	err := s.q.CreateLobby(ctx, db.CreateLobbyParams{Code: l.Code, Phase: l.Phase, State: l, CreatedAt: l.CreatedAt})
	if pgErr, ok := errors.AsType[*pgconn.PgError](err); ok && pgErr.Code == uniqueViolation {
		return lobby.ErrCodeTaken
	}
	return err
}

func (s *Store) SaveLobby(ctx context.Context, l *game.Lobby) error {
	n, err := s.q.SaveLobby(ctx, db.SaveLobbyParams{Code: l.Code, Phase: l.Phase, State: l})
	if err == nil && n == 0 {
		return lobby.ErrNotFound
	}
	return err
}

func (s *Store) LoadLobby(ctx context.Context, code string) (*game.Lobby, error) {
	l, err := s.q.LoadLobby(ctx, code)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, lobby.ErrNotFound
	}
	return l, err
}

// LobbiesOf finds the lobbies with a player of the account, or of the device
// when user is empty.
func (s *Store) LobbiesOf(ctx context.Context, user, member string) ([]*game.Lobby, error) {
	key, value := "user", user
	if user == "" {
		key, value = "owner", member
	}
	player, err := json.Marshal([]map[string]string{{key: value}})
	if err != nil {
		return nil, err
	}
	return s.q.LobbiesWithPlayer(ctx, player)
}

// DeleteStaleLobbies removes lobbies never started and games left halfway.
// Games that reached the ranking are kept.
func (s *Store) DeleteStaleLobbies(ctx context.Context) (int64, error) {
	return s.q.DeleteStaleLobbies(ctx)
}

func (s *Store) OpenLobbies(ctx context.Context) ([]lobby.Open, error) {
	rows, err := s.q.OpenLobbies(ctx)
	list := make([]lobby.Open, len(rows))
	for i, row := range rows {
		list[i] = lobby.Open{Lobby: row.State, UpdatedAt: row.UpdatedAt}
	}
	return list, err
}

func (s *Store) CountRevealed(ctx context.Context) (int, error) {
	n, err := s.q.CountRevealed(ctx)
	return int(n), err
}

func (s *Store) DeleteOpenLobby(ctx context.Context, code string) error {
	n, err := s.q.DeleteOpenLobby(ctx, code)
	if err == nil && n == 0 {
		return lobby.ErrNotFound
	}
	return err
}
