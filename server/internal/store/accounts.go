package store

import (
	"context"
	"errors"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/store/db"
)

var errPasskeyTaken = errors.New("passkey of another account")

func missing(err error) error {
	if errors.Is(err, pgx.ErrNoRows) {
		return account.ErrNotFound
	}
	return err
}

func (s *Store) UserByEmail(ctx context.Context, email, language string) (account.User, error) {
	err := s.q.CreateUser(ctx, db.CreateUserParams{ID: uuid.NewString(), Email: email, Language: language, CreatedAt: time.Now()})
	if err != nil {
		return account.User{}, err
	}
	u, err := s.q.UserByEmail(ctx, email)
	return account.User(u), missing(err)
}

func (s *Store) User(ctx context.Context, id string) (account.User, error) {
	u, err := s.q.User(ctx, id)
	return account.User(u), missing(err)
}

func (s *Store) SaveUser(ctx context.Context, u account.User) error {
	return s.q.SaveUser(ctx, db.SaveUserParams{
		ID: u.ID, Name: u.Name, Avatar: u.Avatar, Language: u.Language, Dice: u.Dice, Golden: u.Golden, Premium: u.Premium,
		DiceSets: u.DiceSets, Medal: u.Medal,
	})
}

func (s *Store) SaveMedals(ctx context.Context, user string, medals game.Medals) error {
	return s.q.SaveMedals(ctx, db.SaveMedalsParams{ID: user, Medals: medals})
}

// DeleteUser also deletes, by cascade, everything that belongs to the user.
func (s *Store) DeleteUser(ctx context.Context, id string) error {
	if err := s.q.DeleteUser(ctx, id); err != nil {
		return err
	}
	return s.q.DeleteEmptyGroups(ctx)
}

func (s *Store) CreateSession(ctx context.Context, hash, user string, expires time.Time) error {
	return s.q.CreateSession(ctx, db.CreateSessionParams{TokenHash: hash, UserID: user, ExpiresAt: expires})
}

func (s *Store) Session(ctx context.Context, hash string) (string, time.Time, error) {
	row, err := s.q.Session(ctx, hash)
	return row.UserID, row.ExpiresAt, missing(err)
}

func (s *Store) ExtendSession(ctx context.Context, hash string, expires time.Time) error {
	return s.q.ExtendSession(ctx, db.ExtendSessionParams{TokenHash: hash, ExpiresAt: expires})
}

func (s *Store) DeleteSession(ctx context.Context, hash string) error {
	return s.q.DeleteSession(ctx, hash)
}

func (s *Store) DeleteExpiredSessions(ctx context.Context) error {
	return s.q.DeleteExpiredSessions(ctx)
}

func (s *Store) Passkeys(ctx context.Context, user string) ([]account.Passkey, error) {
	rows, err := s.q.Passkeys(ctx, user)
	list := make([]account.Passkey, len(rows))
	for i, row := range rows {
		list[i] = account.Passkey(row)
	}
	return list, err
}

func (s *Store) SavePasskey(ctx context.Context, p account.Passkey) error {
	n, err := s.q.SavePasskey(ctx, db.SavePasskeyParams(p))
	if err == nil && n == 0 {
		return errPasskeyTaken
	}
	return err
}

func (s *Store) DeletePasskey(ctx context.Context, user, id string) error {
	return s.q.DeletePasskey(ctx, db.DeletePasskeyParams{ID: id, UserID: user})
}

// SaveSoloGames saves all the games or none. Those already known stay as they are.
func (s *Store) SaveSoloGames(ctx context.Context, games []account.SoloGame) error {
	if len(games) == 0 {
		return nil
	}
	rows := make([]db.SaveSoloGameParams, len(games))
	for i, g := range games {
		rows[i] = db.SaveSoloGameParams(g)
	}
	return pgx.BeginFunc(ctx, s.pool, func(tx pgx.Tx) error {
		var failed error
		s.q.WithTx(tx).SaveSoloGame(ctx, rows).Exec(func(_ int, err error) {
			if failed == nil {
				failed = err // the later ones only say that the transaction is over
			}
		})
		return failed
	})
}

func (s *Store) SoloGames(ctx context.Context, user string) ([]account.SoloGame, error) {
	rows, err := s.q.SoloGames(ctx, user)
	list := make([]account.SoloGame, len(rows))
	for i, row := range rows {
		list[i] = account.SoloGame(row)
	}
	return list, err
}

func (s *Store) MarkSeen(ctx context.Context, user string) error { return s.q.MarkSeen(ctx, user) }

func (s *Store) Players(ctx context.Context) ([]account.Player, error) {
	rows, err := s.q.Players(ctx)
	list := make([]account.Player, len(rows))
	for i, row := range rows {
		list[i] = account.Player{
			User: account.User(row.User), Passkeys: int(row.Passkeys),
			SoloGames: int(row.SoloGames), LobbyGames: int(row.LobbyGames),
		}
	}
	return list, err
}

func (s *Store) MarkQuit(ctx context.Context, user string) error { return s.q.MarkQuit(ctx, user) }
