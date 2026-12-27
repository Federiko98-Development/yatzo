package lobby

import (
	"context"
	"encoding/json"
	"errors"
	"sync"
	"time"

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
	DeleteOpenLobby(ctx context.Context, code string) error // ErrNotFound also when it is revealed
	// LobbiesOf finds those with a player of the account, or of the device when user is empty.
	LobbiesOf(ctx context.Context, user, member string) ([]*game.Lobby, error)
	// OpenLobbies are the games not revealed yet, the last used first.
	OpenLobbies(ctx context.Context) ([]Open, error)
	CountRevealed(ctx context.Context) (int, error)
}

// Open is a game not revealed yet, with the time of its last change.
type Open struct {
	Lobby     *game.Lobby
	UpdatedAt time.Time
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

func (s *MemoryStore) LobbiesOf(_ context.Context, user, member string) ([]*game.Lobby, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	var list []*game.Lobby
	for _, data := range s.lobbies {
		var l game.Lobby
		if err := json.Unmarshal(data, &l); err != nil {
			return nil, err
		}
		for _, p := range l.Players {
			if (user != "" && p.User == user) || (user == "" && p.Owner == member) {
				list = append(list, &l)
				break
			}
		}
	}
	return list, nil
}

func (s *MemoryStore) OpenLobbies(context.Context) ([]Open, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	var list []Open
	for _, data := range s.lobbies {
		var l game.Lobby
		if err := json.Unmarshal(data, &l); err != nil {
			return nil, err
		}
		if l.Phase != game.Revealed {
			list = append(list, Open{&l, l.CreatedAt})
		}
	}
	return list, nil
}

func (s *MemoryStore) CountRevealed(ctx context.Context) (int, error) {
	open, err := s.OpenLobbies(ctx)
	s.mu.Lock()
	defer s.mu.Unlock()
	return len(s.lobbies) - len(open), err
}

func (s *MemoryStore) DeleteOpenLobby(ctx context.Context, code string) error {
	l, err := s.LoadLobby(ctx, code)
	if err != nil {
		return err
	}
	if l.Phase == game.Revealed {
		return ErrNotFound
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	delete(s.lobbies, code)
	return nil
}
