// Package account holds the optional accounts: codes by email, passkeys,
// sessions, the profile and the history of the games.
package account

import (
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"errors"
	"log/slog"
	"net/http"
	"slices"
	"time"

	"github.com/go-webauthn/webauthn/webauthn"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

var ErrNotFound = errors.New("account data not found")

// The fields of User, Passkey and SoloGame follow the columns of their tables: package store converts them.
type User struct {
	ID        string
	Email     string
	Name      string
	Avatar    int
	Language  string
	Dice      bool
	Golden    bool
	CreatedAt time.Time
	Premium   bool
	LastSeen  *time.Time // the day, nil when it was before they were kept
	DiceSets  int        // one bit for each look of the dice
	QuitAt    *time.Time // the last abandoned game, nil without any
	Medals    game.Medals
	Medal     string // the kind shown to the others, empty for the best one
}

// Player is an account as the admin page shows it.
type Player struct {
	User                            User
	Passkeys, SoloGames, LobbyGames int
}

type Passkey struct {
	ID         string // base64url of the credential ID
	UserID     string
	Credential webauthn.Credential
	CreatedAt  time.Time
}

// Sheet is a complete game with its rules.
type Sheet struct {
	Options rules.Options `json:"options"`
	Moves   rules.Sheet   `json:"moves"`
}

type SoloGame struct {
	UserID     string `json:"-"`
	FinishedAt int64  `json:"finishedAt"`
	Sheet      Sheet  `json:"sheet"`
}

// Store keeps the accounts. What is missing gives ErrNotFound.
type Store interface {
	// UserByEmail creates the user when the address is new.
	UserByEmail(ctx context.Context, email, language string) (User, error)
	User(ctx context.Context, id string) (User, error)
	SaveUser(ctx context.Context, u User) error
	DeleteUser(ctx context.Context, id string) error
	// MarkSeen records that the user is here today.
	MarkSeen(ctx context.Context, user string) error
	SaveMedals(ctx context.Context, user string, medals game.Medals) error
	// MarkQuit records that the user has just abandoned a game.
	MarkQuit(ctx context.Context, user string) error
	// Players lists every account, the last seen first.
	Players(ctx context.Context) ([]Player, error)

	CreateSession(ctx context.Context, hash, user string, expires time.Time) error
	Session(ctx context.Context, hash string) (user string, expires time.Time, err error)
	ExtendSession(ctx context.Context, hash string, expires time.Time) error
	DeleteSession(ctx context.Context, hash string) error
	DeleteExpiredSessions(ctx context.Context) error

	Passkeys(ctx context.Context, user string) ([]Passkey, error)
	SavePasskey(ctx context.Context, p Passkey) error
	DeletePasskey(ctx context.Context, user, id string) error

	SaveSoloGames(ctx context.Context, games []SoloGame) error
	SoloGames(ctx context.Context, user string) ([]SoloGame, error)
}

const (
	cookieName = "yatzo_session"
	sessionTTL = 180 * 24 * time.Hour
)

type Service struct {
	store   Store // nil without a database: there are no accounts
	mail    Mailer
	lobbies *lobby.Hub
	wa      *webauthn.WebAuthn
	secure  bool // cookies only over HTTPS
	admins  []string

	codes      codes
	ceremonies ceremonies
}

// Options come from the configuration.
type Options struct {
	RPID      string
	RPOrigins []string
	Secure    bool
	Admins    []string // email addresses in lower case
}

// New needs a nil mail when no email can be sent.
func New(o Options, store Store, mail Mailer, lobbies *lobby.Hub) (*Service, error) {
	wa, err := webauthn.New(&webauthn.Config{RPID: o.RPID, RPDisplayName: "Yatzo", RPOrigins: o.RPOrigins})
	if err != nil {
		return nil, err
	}
	s := &Service{store: store, mail: mail, lobbies: lobbies, wa: wa, secure: o.Secure, admins: o.Admins}
	lobbies.IsAdmin = s.isAdmin
	if store != nil {
		lobbies.Quits = quits{store}
		lobbies.PrizesOf = s.prizesOf
		lobbies.Medals = medals{store}
	}
	return s, nil
}

// medals gives to the lobbies the medals already won.
type medals struct{ store Store }

func (m medals) Medals(ctx context.Context, user string) (game.Medals, string, error) {
	u, err := m.store.User(ctx, user)
	return u.Medals, u.Medal, err
}

func (m medals) SaveMedals(ctx context.Context, user string, won game.Medals) error {
	return m.store.SaveMedals(ctx, user, won)
}

// Card shows an account to who plays with it.
func (s *Service) Card(ctx context.Context, user string) (lobby.Card, error) {
	return s.lobbies.Card(ctx, user)
}

// quits tells the lobbies who has abandoned a game.
type quits struct{ store Store }

func (q quits) MarkQuit(ctx context.Context, user string) error { return q.store.MarkQuit(ctx, user) }

func (q quits) QuitAt(ctx context.Context, user string) (time.Time, error) {
	u, err := q.store.User(ctx, user)
	if err != nil || u.QuitAt == nil {
		return time.Time{}, err
	}
	return *u.QuitAt, nil
}

func (s *Service) isAdmin(ctx context.Context, id string) bool {
	if len(s.admins) == 0 || s.store == nil {
		return false
	}
	user, err := s.store.User(ctx, id)
	if err != nil {
		if !errors.Is(err, ErrNotFound) {
			slog.Error("read admin", "error", err)
		}
		return false
	}
	return s.admin(user)
}

// prizesOf gives what an account may wear in a lobby: at worst nothing, the
// game goes on anyway.
func (s *Service) prizesOf(ctx context.Context, id string) int {
	user, err := s.store.User(ctx, id)
	if err != nil {
		slog.Error("read prizes", "error", err)
		return 0
	}
	return s.unlocked(user).DiceSets
}

// unlocked gives an admin everything that the others have to find or win. It is
// not saved: who is no longer an admin goes back to its own prizes.
func (s *Service) unlocked(u User) User {
	if s.admin(u) {
		u.Dice, u.Golden, u.Premium, u.DiceSets = true, true, true, game.EveryPrize
	}
	return u
}

// IsAdmin tells who wears a crown.
func (s *Service) IsAdmin(u User) bool { return s.admin(u) }

// admin trusts the address of an account: a code sent there created it.
func (s *Service) admin(u User) bool { return slices.Contains(s.admins, u.Email) }

// Admin gives the user of a request, only when it is an admin.
func (s *Service) Admin(r *http.Request) (User, bool) {
	id := s.UserID(r)
	if id == "" {
		return User{}, false
	}
	user, err := s.store.User(r.Context(), id)
	return user, err == nil && s.admin(user)
}

// Players lists every account, for the admin page.
func (s *Service) Players(ctx context.Context) ([]Player, error) { return s.store.Players(ctx) }

func (s *Service) seen(ctx context.Context, user string) {
	if err := s.store.MarkSeen(ctx, user); err != nil {
		slog.Error("mark seen", "error", err)
	}
}

// UserID tells who sent a request, or "" for a guest.
func (s *Service) UserID(r *http.Request) string {
	hash, ok := sessionHash(r)
	if !ok || s.store == nil {
		return ""
	}
	user, _, err := s.store.Session(r.Context(), hash)
	if err != nil {
		if !errors.Is(err, ErrNotFound) {
			slog.Error("read session", "error", err)
		}
		return ""
	}
	return user
}

func sessionHash(r *http.Request) (string, bool) {
	cookie, err := r.Cookie(cookieName)
	if err != nil || cookie.Value == "" {
		return "", false
	}
	return hash(cookie.Value), true
}

func hash(secret string) string {
	sum := sha256.Sum256([]byte(secret))
	return hex.EncodeToString(sum[:])
}

func randomID() string {
	b := make([]byte, 32)
	_, _ = rand.Read(b) // never fails since Go 1.24
	return base64.RawURLEncoding.EncodeToString(b)
}

// CleanUp deletes the expired sessions every day until ctx ends.
func (s *Service) CleanUp(ctx context.Context) {
	if s.store == nil {
		return
	}
	ticker := time.NewTicker(24 * time.Hour)
	defer ticker.Stop()
	for {
		if err := s.store.DeleteExpiredSessions(ctx); err != nil {
			slog.Error("session clean-up", "error", err)
		}
		select {
		case <-ctx.Done():
			return
		case <-ticker.C:
		}
	}
}
