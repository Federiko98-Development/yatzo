// Package httputil holds what the HTTP APIs of the server share.
package httputil

import (
	"net/http"
	"sync"

	"github.com/gin-gonic/gin"
	"golang.org/x/time/rate"
)

// LimitBody refuses request bodies longer than size bytes.
func LimitBody(size int64) gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, size)
	}
}

// Refuse ends the request with a stable code: the app turns it into a message.
func Refuse(c *gin.Context, status int, code string) {
	c.AbortWithStatusJSON(status, gin.H{"error": code})
}

// Limits keeps one rate limiter per key, such as an IP address.
type Limits struct {
	every rate.Limit
	burst int
	mu    sync.Mutex
	byKey map[string]*rate.Limiter
}

func NewLimits(every rate.Limit, burst int) *Limits {
	return &Limits{every: every, burst: burst, byKey: map[string]*rate.Limiter{}}
}

func (l *Limits) Of(key string) *rate.Limiter {
	l.mu.Lock()
	defer l.mu.Unlock()
	if len(l.byKey) > 10_000 {
		for key, limiter := range l.byKey {
			if limiter.Tokens() >= float64(l.burst) {
				delete(l.byKey, key)
			}
		}
	}
	limiter := l.byKey[key]
	if limiter == nil {
		limiter = rate.NewLimiter(l.every, l.burst)
		l.byKey[key] = limiter
	}
	return limiter
}
