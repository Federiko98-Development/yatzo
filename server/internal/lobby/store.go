package lobby

import (
	"context"
	"encoding/json"
	"errors"
	"sync"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
)

var (
	ErrNotFound  = errors.New("lobby not found")
	ErrCodeTaken = errors.New("lobby code already used")
)

// Store keeps the lobbies across restarts.
type Store interface {
	CreateLobby(context.Context, *game.Lobby) error // ErrCodeTaken when the code exists
	SaveLobby(context.Context, *game.Lobby) error
	LoadLobby(context.Context, string) (*game.Lobby, error) // ErrNotFound
	DeleteStaleLobbies(context.Context) (int64, error)
}

// MemoryStore is for tests and for running without a database.
type MemoryStore struct {
	mu      sync.Mutex
	lobbies map[string][]byte
}

func NewMemoryStore() *MemoryStore { return &MemoryStore{lobbies: map[string][]byte{}} }

func (s *MemoryStore) CreateLobby(ctx context.Context, l *game.Lobby) error {
	if _, err := s.LoadLobby(ctx, l.Code); err == nil {
		return ErrCodeTaken
	}
	return s.SaveLobby(ctx, l)
}

func (s *MemoryStore) SaveLobby(_ context.Context, l *game.Lobby) error {
	data, err := json.Marshal(l)
	if err != nil {
		return err
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	s.lobbies[l.Code] = data
	return nil
}

func (s *MemoryStore) LoadLobby(_ context.Context, code string) (*game.Lobby, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	data, ok := s.lobbies[code]
	if !ok {
		return nil, ErrNotFound
	}
	var l game.Lobby
	return &l, json.Unmarshal(data, &l)
}

func (s *MemoryStore) DeleteStaleLobbies(context.Context) (int64, error) { return 0, nil }
