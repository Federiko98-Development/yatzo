package lobby

import (
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"log/slog"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
	"golang.org/x/time/rate"
	"rsc.io/qr"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Register adds the routes. publicURL is the start of the links in the QR codes.
func (h *Hub) Register(r gin.IRouter, publicURL string) {
	creations := newLimits(rate.Every(20*time.Second), 20)
	misses := newLimits(rate.Every(6*time.Second), 30) // slows down who guesses codes

	r.POST("/api/lobbies", limitBody, func(c *gin.Context) {
		if !creations.of(c.ClientIP()).Allow() {
			refuse(c, http.StatusTooManyRequests, "too_many_requests")
			return
		}
		var body struct {
			Name    string         `json:"name"`
			Avatar  int            `json:"avatar"`
			Options *rules.Options `json:"options"`
		}
		member, ok := bearer(c)
		if !ok || c.ShouldBindJSON(&body) != nil || body.Options == nil {
			refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		code, err := h.create(c.Request.Context(), member, body.Name, body.Avatar, *body.Options)
		if err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusCreated, gin.H{"code": code})
	})

	byCode := r.Group("/api/lobbies/:code", limitBody, func(c *gin.Context) {
		if misses.of(c.ClientIP()).Tokens() < 1 {
			refuse(c, http.StatusTooManyRequests, "too_many_requests")
		}
	})
	// with loads the lobby of the URL and passes it to the handler.
	with := func(handle func(*gin.Context, *room, string)) gin.HandlerFunc {
		return func(c *gin.Context) {
			member, ok := bearer(c)
			if !ok {
				refuse(c, http.StatusBadRequest, "bad_request")
				return
			}
			room, err := h.acquire(c.Request.Context(), normalize(c.Param("code")))
			if err != nil {
				if errors.Is(err, ErrNotFound) {
					misses.of(c.ClientIP()).Allow()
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
			refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		if err := r.change(func(l *game.Lobby) error {
			return l.Join(member, body.Name, body.Avatar, body.Spectator)
		}); err != nil {
			fail(c, err)
			return
		}
		c.JSON(http.StatusOK, gin.H{"code": r.code})
	}))
	// Rows of dark (1) and light (0) squares: the app draws them.
	byCode.GET("/qr", with(func(c *gin.Context, r *room, _ string) {
		link := publicURL + "/j/" + r.code
		code, err := qr.Encode(link, qr.M)
		if err != nil {
			fail(c, err)
			return
		}
		rows := make([]string, code.Size)
		for y := range rows {
			var row strings.Builder
			for x := range code.Size {
				if code.Black(x, y) {
					row.WriteByte('1')
				} else {
					row.WriteByte('0')
				}
			}
			rows[y] = row.String()
		}
		c.JSON(http.StatusOK, gin.H{"link": link, "rows": rows})
	}))

	r.GET("/ws/lobbies/:code", func(c *gin.Context) {
		limit := misses.of(c.ClientIP())
		if limit.Tokens() < 1 {
			refuse(c, http.StatusTooManyRequests, "too_many_requests")
			return
		}
		h.serve(c.Writer, c.Request, normalize(c.Param("code")), func() { limit.Allow() })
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

func bearer(c *gin.Context) (string, bool) {
	token, ok := strings.CutPrefix(c.GetHeader("Authorization"), "Bearer ")
	if !ok {
		return "", false
	}
	return memberID(token)
}

func normalize(code string) string { return strings.ToUpper(strings.TrimSpace(code)) }

func limitBody(c *gin.Context) {
	c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxMessage)
}

func refuse(c *gin.Context, status int, code string) {
	c.AbortWithStatusJSON(status, gin.H{"error": code})
}

func fail(c *gin.Context, err error) {
	var refusal game.Error
	switch {
	case errors.Is(err, ErrNotFound):
		refuse(c, http.StatusNotFound, "not_found")
	case errors.As(err, &refusal):
		refuse(c, http.StatusConflict, string(refusal))
	default:
		slog.Error("lobby request", "error", err)
		refuse(c, http.StatusInternalServerError, "server_error")
	}
}

// limits keeps one rate limiter per IP address.
type limits struct {
	every rate.Limit
	burst int
	mu    sync.Mutex
	byIP  map[string]*rate.Limiter
}

func newLimits(every rate.Limit, burst int) *limits {
	return &limits{every: every, burst: burst, byIP: map[string]*rate.Limiter{}}
}

func (l *limits) of(ip string) *rate.Limiter {
	l.mu.Lock()
	defer l.mu.Unlock()
	if len(l.byIP) > 10_000 {
		for key, limiter := range l.byIP {
			if limiter.Tokens() >= float64(l.burst) {
				delete(l.byIP, key)
			}
		}
	}
	limiter := l.byIP[ip]
	if limiter == nil {
		limiter = rate.NewLimiter(l.every, l.burst)
		l.byIP[ip] = limiter
	}
	return limiter
}
