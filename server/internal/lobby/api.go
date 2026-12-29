package lobby

import (
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"log/slog"
	"net/http"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"golang.org/x/time/rate"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/httputil"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Register adds the routes. publicURL is the start of the links in the QR codes;
// userOf gives the account of a request, or "".
func (h *Hub) Register(r gin.IRouter, publicURL string, userOf func(*http.Request) string) {
	creations := httputil.NewLimits(rate.Every(20*time.Second), 20)
	misses := httputil.NewLimits(rate.Every(6*time.Second), 30) // slows down who guesses codes

	r.POST("/api/lobbies", httputil.LimitBody(maxMessage), func(c *gin.Context) {
		if !creations.Of(c.ClientIP()).Allow() {
			httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
			return
		}
		var body struct {
			Name    string         `json:"name"`
			Avatar  int            `json:"avatar"`
			Options *rules.Options `json:"options"`
			Group   string         `json:"group"`
		}
		member, ok := Device(c)
		if !ok || c.ShouldBindJSON(&body) != nil || body.Options == nil {
			httputil.Refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		code, err := h.create(c.Request.Context(), member, userOf(c.Request), body.Name, body.Avatar, *body.Options, body.Group)
		if err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusCreated, gin.H{"code": code})
	})

	byCode := r.Group("/api/lobbies/:code", httputil.LimitBody(maxMessage), func(c *gin.Context) {
		if misses.Of(c.ClientIP()).Tokens() < 1 {
			httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
		}
	})
	// with loads the lobby of the URL and passes it to the handler.
	with := func(handle func(*gin.Context, *room, string)) gin.HandlerFunc {
		return func(c *gin.Context) {
			member, ok := Device(c)
			if !ok {
				httputil.Refuse(c, http.StatusBadRequest, "bad_request")
				return
			}
			room, err := h.acquire(c.Request.Context(), normalize(c.Param("code")))
			if err != nil {
				if errors.Is(err, ErrNotFound) {
					misses.Of(c.ClientIP()).Allow()
				}
				fail(c, err)
				return
			}
			defer h.release(room)
			handle(c, room, member)
		}
	}
	byCode.GET("", with(func(c *gin.Context, r *room, member string) {
		r.mu.Lock()
		preview := r.state.Preview(member)
		r.mu.Unlock()
		c.JSON(http.StatusOK, preview)
	}))
	byCode.POST("/join", with(func(c *gin.Context, r *room, member string) {
		var body struct {
			Name      string `json:"name"`
			Avatar    int    `json:"avatar"`
			Spectator bool   `json:"spectator"`
		}
		if c.ShouldBindJSON(&body) != nil {
			httputil.Refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		user := userOf(c.Request)
		admin := h.admin(c.Request.Context(), user)
		avatar := h.wearable(c.Request.Context(), user, body.Avatar)
		if err := r.change(func(l *game.Lobby) error {
			err := l.Join(member, body.Name, avatar, body.Spectator)
			if err == nil && user != "" {
				l.Claim(user, member, admin)
			}
			return err
		}); err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusOK, gin.H{"code": r.code})
	}))
	byCode.GET("/players/:player", with(func(c *gin.Context, r *room, member string) {
		r.mu.Lock()
		user := ""
		if r.state.IsMember(member) {
			user = r.state.UserOf(c.Param("player"))
		}
		r.mu.Unlock()
		card, err := h.Card(c.Request.Context(), user)
		if err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusOK, card)
	}))
	byCode.POST("/rematch", with(func(c *gin.Context, r *room, member string) {
		if !creations.Of(c.ClientIP()).Allow() {
			httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
			return
		}
		code, err := h.rematch(c.Request.Context(), r, member)
		if err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusOK, gin.H{"code": code})
	}))
	byCode.GET("/qr", with(func(c *gin.Context, r *room, _ string) {
		link := publicURL + "/j/" + r.code
		rows, err := httputil.QR(link)
		if err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusOK, gin.H{"link": link, "rows": rows})
	}))

	r.GET("/ws/lobbies/:code", func(c *gin.Context) {
		limit := misses.Of(c.ClientIP())
		if limit.Tokens() < 1 {
			httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
			return
		}
		h.serve(c.Writer, c.Request, normalize(c.Param("code")), userOf(c.Request), func() { limit.Allow() })
	})
}

// memberID derives the identity from the secret token kept on the device.
func memberID(token string) (string, bool) {
	if raw, err := hex.DecodeString(token); err != nil || len(raw) != 32 {
		return "", false
	}
	sum := sha256.Sum256([]byte(token))
	return hex.EncodeToString(sum[:]), true
}

// Device identifies who sent a request from the secret token of its device.
func Device(c *gin.Context) (string, bool) { return DeviceOf(c.Request) }

func DeviceOf(r *http.Request) (string, bool) {
	token, ok := strings.CutPrefix(r.Header.Get("Authorization"), "Bearer ")
	if !ok {
		return "", false
	}
	return memberID(token)
}

func normalize(code string) string { return strings.ToUpper(strings.TrimSpace(code)) }

func fail(c *gin.Context, err error) {
	var refusal game.Error
	switch {
	case errors.Is(err, ErrNotFound):
		httputil.Refuse(c, http.StatusNotFound, "not_found")
	case errors.As(err, &refusal):
		httputil.Refuse(c, http.StatusConflict, string(refusal))
	default:
		slog.Error("lobby request", "error", err)
		httputil.Refuse(c, http.StatusInternalServerError, "server_error")
	}
}
