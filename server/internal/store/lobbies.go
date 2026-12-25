package store

import (
	"context"
	"encoding/json"
	"errors"
	"time"

	"gorm.io/gorm"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
)

type lobbyRow struct {
	Code      string `gorm:"primaryKey"`
	Phase     game.Phase
	State     string `gorm:"type:jsonb"`
	CreatedAt time.Time
	UpdatedAt time.Time
}

func (lobbyRow) TableName() string { return "lobbies" }

func toRow(l *game.Lobby) (lobbyRow, error) {
	state, err := json.Marshal(l)
	return lobbyRow{Code: l.Code, Phase: l.Phase, State: string(state), CreatedAt: l.CreatedAt}, err
}

func (s *Store) CreateLobby(ctx context.Context, l *game.Lobby) error {
	row, err := toRow(l)
	if err != nil {
		return err
	}
	err = s.db.WithContext(ctx).Create(&row).Error
	if errors.Is(err, gorm.ErrDuplicatedKey) {
		return lobby.ErrCodeTaken
	}
	return err
}

func (s *Store) SaveLobby(ctx context.Context, l *game.Lobby) error {
	row, err := toRow(l)
	if err != nil {
		return err
	}
	res := s.db.WithContext(ctx).Model(&row).Select("phase", "state", "updated_at").Updates(&row)
	if res.Error == nil && res.RowsAffected == 0 {
		return lobby.ErrNotFound
	}
	return res.Error
}

func (s *Store) LoadLobby(ctx context.Context, code string) (*game.Lobby, error) {
	var row lobbyRow
	err := s.db.WithContext(ctx).First(&row, "code = ?", code).Error
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, lobby.ErrNotFound
	}
	if err != nil {
		return nil, err
	}
	var l game.Lobby
	return &l, json.Unmarshal([]byte(row.State), &l)
}

// DeleteStaleLobbies removes lobbies never started and games left halfway.
// Games that reached the ranking are kept.
func (s *Store) DeleteStaleLobbies(ctx context.Context) (int64, error) {
	res := s.db.WithContext(ctx).Exec(`DELETE FROM lobbies
		WHERE (phase = 'waiting' AND updated_at < now() - interval '24 hours')
		   OR (phase IN ('playing', 'finished') AND updated_at < now() - interval '7 days')`)
	return res.RowsAffected, res.Error
}
