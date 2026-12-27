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
	"time"

	"github.com/go-webauthn/webauthn/webauthn"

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

	codes      codes
	ceremonies ceremonies
}

// Options come from the configuration.
type Options struct {
	RPID      string
	RPOrigins []string
	Secure    bool
}

// New needs a nil mail when no email can be sent.
func New(o Options, store Store, mail Mailer, lobbies *lobby.Hub) (*Service, error) {
	wa, err := webauthn.New(&webauthn.Config{RPID: o.RPID, RPDisplayName: "Yatzo", RPOrigins: o.RPOrigins})
	if err != nil {
		return nil, err
	}
	return &Service{store: store, mail: mail, lobbies: lobbies, wa: wa, secure: o.Secure}, nil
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
