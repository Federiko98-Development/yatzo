package store

import (
	"context"
	"encoding/json"
	"errors"
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
	"gorm.io/gorm/clause"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
)

type sessionRow struct {
	TokenHash string `gorm:"primaryKey"`
	UserID    string
	ExpiresAt time.Time
}

func (sessionRow) TableName() string { return "sessions" }

func missing(err error) error {
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return account.ErrNotFound
	}
	return err
}

func (s *Store) UserByEmail(ctx context.Context, email, language string) (account.User, error) {
	created := account.User{ID: uuid.NewString(), Email: email, Language: language, CreatedAt: time.Now()}
	db := s.db.WithContext(ctx)
	if err := db.Clauses(clause.OnConflict{Columns: []clause.Column{{Name: "email"}}, DoNothing: true}).Create(&created).Error; err != nil {
		return created, err
	}
	var u account.User
	return u, missing(db.First(&u, "email = ?", email).Error)
}

func (s *Store) User(ctx context.Context, id string) (account.User, error) {
	var u account.User
	err := s.db.WithContext(ctx).First(&u, "id = ?", id).Error
	return u, missing(err)
}

func (s *Store) SaveUser(ctx context.Context, u account.User) error {
	return s.db.WithContext(ctx).Model(&u).Select("name", "avatar", "language", "dice", "golden", "premium").Updates(&u).Error
}

func (s *Store) DeleteUser(ctx context.Context, id string) error {
	return s.db.WithContext(ctx).Delete(&account.User{}, "id = ?", id).Error // the rest cascades
}

func (s *Store) CreateSession(ctx context.Context, hash, user string, expires time.Time) error {
	return s.db.WithContext(ctx).Create(&sessionRow{hash, user, expires}).Error
}

func (s *Store) Session(ctx context.Context, hash string) (string, time.Time, error) {
	var row sessionRow
	err := s.db.WithContext(ctx).First(&row, "token_hash = ? AND expires_at > now()", hash).Error
	return row.UserID, row.ExpiresAt, missing(err)
}

func (s *Store) ExtendSession(ctx context.Context, hash string, expires time.Time) error {
	return s.db.WithContext(ctx).Model(&sessionRow{}).Where("token_hash = ?", hash).Update("expires_at", expires).Error
}

func (s *Store) DeleteSession(ctx context.Context, hash string) error {
	return s.db.WithContext(ctx).Delete(&sessionRow{}, "token_hash = ?", hash).Error
}

func (s *Store) DeleteExpiredSessions(ctx context.Context) error {
	return s.db.WithContext(ctx).Delete(&sessionRow{}, "expires_at <= now()").Error
}

func (s *Store) Passkeys(ctx context.Context, user string) ([]account.Passkey, error) {
	var list []account.Passkey
	return list, s.db.WithContext(ctx).Order("created_at").Find(&list, "user_id = ?", user).Error
}

func (s *Store) SavePasskey(ctx context.Context, p account.Passkey) error {
	return s.db.WithContext(ctx).Save(&p).Error
}

func (s *Store) DeletePasskey(ctx context.Context, user, id string) error {
	return s.db.WithContext(ctx).Delete(&account.Passkey{}, "id = ? AND user_id = ?", id, user).Error
}

func (s *Store) SaveSoloGames(ctx context.Context, games []account.SoloGame) error {
	if len(games) == 0 {
		return nil
	}
	return s.db.WithContext(ctx).Clauses(clause.OnConflict{DoNothing: true}).Create(&games).Error
}

func (s *Store) SoloGames(ctx context.Context, user string) ([]account.SoloGame, error) {
	var list []account.SoloGame
	return list, s.db.WithContext(ctx).Find(&list, "user_id = ?", user).Error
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
	var rows []lobbyRow
	if err := s.db.WithContext(ctx).Where("state->'players' @> ?::jsonb", string(player)).Find(&rows).Error; err != nil {
		return nil, err
	}
	list := make([]*game.Lobby, len(rows))
	for i, row := range rows {
		if err := json.Unmarshal([]byte(row.State), &list[i]); err != nil {
			return nil, err
		}
	}
	return list, nil
}
