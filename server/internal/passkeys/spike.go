// Package passkeys implements WebAuthn ceremonies.
//
// Phase 0 only proves that passkeys work on every platform: credentials are
// kept in memory, bounded, and lost on restart. Phase 3 replaces this storage
// with real accounts in PostgreSQL.
package passkeys

import (
	"crypto/rand"
	"encoding/base64"
	"errors"
	"net/http"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/go-webauthn/webauthn/protocol"
	"github.com/go-webauthn/webauthn/webauthn"
)

const (
	maxEntries  = 500
	sessionTTL  = 5 * time.Minute
	maxBodySize = 64 << 10
)

type testUser struct {
	id          []byte
	credentials []webauthn.Credential
}

func (u *testUser) WebAuthnID() []byte                         { return u.id }
func (u *testUser) WebAuthnName() string                       { return "Yatzo test" }
func (u *testUser) WebAuthnDisplayName() string                { return "Yatzo test" }
func (u *testUser) WebAuthnCredentials() []webauthn.Credential { return u.credentials }

type session struct {
	data    webauthn.SessionData
	user    *testUser // nil for logins
	expires time.Time
}

type Spike struct {
	wa *webauthn.WebAuthn

	mu       sync.Mutex
	sessions map[string]session
	users    map[string]*testUser
}

func NewSpike(rpID string, origins []string) (*Spike, error) {
	wa, err := webauthn.New(&webauthn.Config{RPID: rpID, RPDisplayName: "Yatzo", RPOrigins: origins})
	if err != nil {
		return nil, err
	}
	return &Spike{wa: wa, sessions: map[string]session{}, users: map[string]*testUser{}}, nil
}

func (s *Spike) Register(g *gin.RouterGroup) {
	g.Use(func(c *gin.Context) {
		c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxBodySize)
	})
	g.POST("/register/begin", s.registerBegin)
	g.POST("/register/finish", s.registerFinish)
	g.POST("/login/begin", s.loginBegin)
	g.POST("/login/finish", s.loginFinish)
}

func (s *Spike) registerBegin(c *gin.Context) {
	user := &testUser{id: randomBytes()}
	options, data, err := s.wa.BeginRegistration(user,
		webauthn.WithResidentKeyRequirement(protocol.ResidentKeyRequirementRequired))
	if err != nil {
		fail(c, http.StatusInternalServerError, err)
		return
	}
	s.begin(c, session{data: *data, user: user}, options.Response)
}

func (s *Spike) registerFinish(c *gin.Context) {
	sess, err := s.take(c.Query("session"))
	if err != nil || sess.user == nil {
		fail(c, http.StatusBadRequest, errors.New("unknown or expired session"))
		return
	}
	credential, err := s.wa.FinishRegistration(sess.user, sess.data, c.Request)
	if err != nil {
		fail(c, http.StatusBadRequest, err)
		return
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	if len(s.users) >= maxEntries {
		clear(s.users)
	}
	sess.user.credentials = []webauthn.Credential{*credential}
	s.users[string(sess.user.id)] = sess.user
	c.JSON(http.StatusOK, gin.H{"ok": true})
}

func (s *Spike) loginBegin(c *gin.Context) {
	options, data, err := s.wa.BeginDiscoverableLogin()
	if err != nil {
		fail(c, http.StatusInternalServerError, err)
		return
	}
	s.begin(c, session{data: *data}, options.Response)
}

func (s *Spike) loginFinish(c *gin.Context) {
	sess, err := s.take(c.Query("session"))
	if err != nil || sess.user != nil {
		fail(c, http.StatusBadRequest, errors.New("unknown or expired session"))
		return
	}
	lookup := func(_, handle []byte) (webauthn.User, error) {
		s.mu.Lock()
		defer s.mu.Unlock()
		if user, ok := s.users[string(handle)]; ok {
			return user, nil
		}
		return nil, errors.New("unknown passkey")
	}
	if _, err := s.wa.FinishDiscoverableLogin(lookup, sess.data, c.Request); err != nil {
		fail(c, http.StatusUnauthorized, err)
		return
	}
	c.JSON(http.StatusOK, gin.H{"ok": true})
}

func (s *Spike) begin(c *gin.Context, sess session, options any) {
	id := base64.RawURLEncoding.EncodeToString(randomBytes())
	now := time.Now()
	sess.expires = now.Add(sessionTTL)

	s.mu.Lock()
	for key, old := range s.sessions {
		if now.After(old.expires) {
			delete(s.sessions, key)
		}
	}
	full := len(s.sessions) >= maxEntries
	if !full {
		s.sessions[id] = sess
	}
	s.mu.Unlock()

	if full {
		fail(c, http.StatusTooManyRequests, errors.New("too many pending sessions"))
		return
	}
	c.JSON(http.StatusOK, gin.H{"session": id, "options": options})
}

// take returns a session and removes it, so each challenge is used once.
func (s *Spike) take(id string) (session, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	sess, ok := s.sessions[id]
	delete(s.sessions, id)
	if !ok || time.Now().After(sess.expires) {
		return session{}, errors.New("unknown or expired session")
	}
	return sess, nil
}

func fail(c *gin.Context, status int, err error) {
	_ = c.Error(err)
	c.AbortWithStatusJSON(status, gin.H{"error": err.Error()})
}

func randomBytes() []byte {
	b := make([]byte, 32)
	_, _ = rand.Read(b) // never fails since Go 1.24
	return b
}
