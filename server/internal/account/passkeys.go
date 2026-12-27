package account

import (
	"encoding/base64"
	"errors"
	"log/slog"
	"net/http"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/go-webauthn/webauthn/protocol"
	"github.com/go-webauthn/webauthn/webauthn"

	"github.com/Federiko98-Development/yatzo/server/internal/httputil"
)

const (
	ceremonyTTL   = 5 * time.Minute
	maxCeremonies = 2000
	maxPasskeys   = 20
)

// owner is a user as WebAuthn wants it.
type owner struct {
	user     User
	passkeys []Passkey
}

func (o owner) WebAuthnID() []byte          { return []byte(o.user.ID) }
func (o owner) WebAuthnName() string        { return o.user.Email }
func (o owner) WebAuthnDisplayName() string { return o.user.Email }
func (o owner) WebAuthnCredentials() []webauthn.Credential {
	list := make([]webauthn.Credential, len(o.passkeys))
	for i, p := range o.passkeys {
		list[i] = p.Credential
	}
	return list
}

type ceremony struct {
	data    webauthn.SessionData
	user    string // empty for sign-ins
	expires time.Time
}

// ceremonies are the passkey prompts still open on some device.
type ceremonies struct {
	mu   sync.Mutex
	byID map[string]ceremony
}

func (c *ceremonies) add(data webauthn.SessionData, user string) (string, bool) {
	id, now := randomID(), time.Now()
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.byID == nil {
		c.byID = map[string]ceremony{}
	}
	for key, old := range c.byID {
		if now.After(old.expires) {
			delete(c.byID, key)
		}
	}
	if len(c.byID) >= maxCeremonies {
		return "", false
	}
	c.byID[id] = ceremony{data, user, now.Add(ceremonyTTL)}
	return id, true
}

// take also removes the ceremony, so each challenge is used once.
func (c *ceremonies) take(id string) (ceremony, bool) {
	c.mu.Lock()
	defer c.mu.Unlock()
	found, ok := c.byID[id]
	delete(c.byID, id)
	return found, ok && time.Now().Before(found.expires)
}

func (s *Service) begin(c *gin.Context, data *webauthn.SessionData, user string, options any) {
	id, ok := s.ceremonies.add(*data, user)
	if !ok {
		httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
		return
	}
	c.JSON(http.StatusOK, gin.H{"session": id, "options": options})
}

func (s *Service) registerBegin(c *gin.Context, user User) {
	passkeys, err := s.store.Passkeys(c.Request.Context(), user.ID)
	if err != nil {
		fail(c, err)
		return
	}
	if len(passkeys) >= maxPasskeys {
		httputil.Refuse(c, http.StatusConflict, "too_many_passkeys")
		return
	}
	me := owner{user, passkeys}
	options, data, err := s.wa.BeginRegistration(me,
		webauthn.WithResidentKeyRequirement(protocol.ResidentKeyRequirementRequired),
		webauthn.WithExclusions(webauthn.Credentials(me.WebAuthnCredentials()).CredentialDescriptors()))
	if err != nil {
		fail(c, err)
		return
	}
	s.begin(c, data, user.ID, options.Response)
}

func (s *Service) registerFinish(c *gin.Context, user User) {
	pending, ok := s.ceremonies.take(c.Query("session"))
	if !ok || pending.user != user.ID {
		httputil.Refuse(c, http.StatusBadRequest, "passkey_refused")
		return
	}
	credential, err := s.wa.FinishRegistration(owner{user: user}, pending.data, c.Request)
	if err != nil {
		refusePasskey(c, err)
		return
	}
	if err := s.store.SavePasskey(c.Request.Context(), Passkey{
		ID: passkeyID(credential.ID), UserID: user.ID, Credential: *credential, CreatedAt: time.Now(),
	}); err != nil {
		fail(c, err)
		return
	}
	if s.mail != nil {
		go func() {
			subject, text := passkeyMessage(user.Language)
			if err := s.mail.Send(user.Email, subject, text); err != nil {
				slog.Error("passkey notice", "error", err)
			}
		}()
	}
	s.replyMe(c, user)
}

func (s *Service) loginBegin(c *gin.Context) {
	options, data, err := s.wa.BeginDiscoverableLogin()
	if err != nil {
		fail(c, err)
		return
	}
	s.begin(c, data, "", options.Response)
}

func (s *Service) loginFinish(c *gin.Context) {
	pending, ok := s.ceremonies.take(c.Query("session"))
	if !ok || pending.user != "" {
		httputil.Refuse(c, http.StatusBadRequest, "passkey_refused")
		return
	}
	ctx := c.Request.Context()
	var me owner
	credential, err := s.wa.FinishDiscoverableLogin(func(_, handle []byte) (webauthn.User, error) {
		user, err := s.store.User(ctx, string(handle))
		if err != nil {
			return nil, err
		}
		passkeys, err := s.store.Passkeys(ctx, user.ID)
		me = owner{user, passkeys}
		return me, err
	}, pending.data, c.Request)
	if err != nil {
		refusePasskey(c, err)
		return
	}
	for _, p := range me.passkeys {
		if p.ID == passkeyID(credential.ID) { // the counter has changed
			p.Credential = *credential
			if err := s.store.SavePasskey(ctx, p); err != nil {
				fail(c, err)
				return
			}
		}
	}
	s.signIn(c, me.user)
}

func refusePasskey(c *gin.Context, err error) {
	if detail, ok := errors.AsType[*protocol.Error](err); ok {
		slog.Warn("passkey refused", "error", detail.Details, "info", detail.DevInfo)
	}
	_ = c.Error(err)
	httputil.Refuse(c, http.StatusUnauthorized, "passkey_refused")
}

func passkeyID(raw []byte) string { return base64.RawURLEncoding.EncodeToString(raw) }
