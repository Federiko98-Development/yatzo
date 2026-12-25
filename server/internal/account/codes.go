package account

import (
	"crypto/rand"
	"crypto/subtle"
	"fmt"
	"math/big"
	"sync"
	"time"
)

const (
	codeTTL      = 10 * time.Minute
	codeAttempts = 5
)

// codes are the ones sent by email and not used yet. They live only in memory:
// after a restart one just asks for another.
type codes struct {
	mu      sync.Mutex
	byEmail map[string]*pendingCode
}

type pendingCode struct {
	code     string
	expires  time.Time
	attempts int
}

// issue replaces the previous code of the address.
func (c *codes) issue(email string) string {
	n, _ := rand.Int(rand.Reader, big.NewInt(1_000_000)) // never fails since Go 1.24
	code := fmt.Sprintf("%06d", n)
	now := time.Now()
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.byEmail == nil {
		c.byEmail = map[string]*pendingCode{}
	}
	for key, old := range c.byEmail {
		if now.After(old.expires) {
			delete(c.byEmail, key)
		}
	}
	c.byEmail[email] = &pendingCode{code: code, expires: now.Add(codeTTL)}
	return code
}

// use accepts a code once, within its time and its attempts.
func (c *codes) use(email, code string) bool {
	c.mu.Lock()
	defer c.mu.Unlock()
	pending := c.byEmail[email]
	if pending == nil {
		return false
	}
	pending.attempts++
	right := subtle.ConstantTimeCompare([]byte(pending.code), []byte(code)) == 1
	valid := right && time.Now().Before(pending.expires)
	if valid || pending.attempts >= codeAttempts {
		delete(c.byEmail, email)
	}
	return valid
}
