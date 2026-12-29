// Package lobby connects the devices to their game: REST to create and join,
// WebSocket to play.
package lobby

import (
	"context"
	"crypto/rand"
	"encoding/json"
	"errors"
	"log/slog"
	"sync"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

const (
	codeLength   = 6
	codeAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O and 1/I; 32 symbols
	saveTimeout  = 5 * time.Second
)

// Hub holds the lobbies in use. The others live only in the store.
type Hub struct {
	store     Store
	hostGrace time.Duration // how long an absent host keeps the role

	// IsAdmin tells which accounts wear a crown. Nil: none.
	IsAdmin func(ctx context.Context, user string) bool

	// Quits remembers who abandons a game. Nil: nobody has an account.
	Quits interface {
		MarkQuit(ctx context.Context, user string) error
		QuitAt(ctx context.Context, user string) (time.Time, error) // zero for never
	}

	// PrizesOf gives what an account has won. Nil: nobody has an account.
	PrizesOf func(ctx context.Context, user string) int

	// Medals keeps the medals of the accounts. Nil: nobody has an account.
	Medals interface {
		// Medals also gives the kind chosen to be shown.
		Medals(ctx context.Context, user string) (game.Medals, string, error)
		SaveMedals(ctx context.Context, user string, medals game.Medals) error
	}

	// InGroup tells who may open a lobby for a group. Nil: there are no groups.
	InGroup func(ctx context.Context, user, group string) (bool, error)

	mu    sync.Mutex
	rooms map[string]*room
}

func NewHub(store Store) *Hub {
	return &Hub{store: store, hostGrace: time.Minute, rooms: map[string]*room{}}
}

// CleanUp deletes abandoned lobbies every hour until ctx ends.
func (h *Hub) CleanUp(ctx context.Context) {
	ticker := time.NewTicker(time.Hour)
	defer ticker.Stop()
	for {
		if n, err := h.store.DeleteStaleLobbies(ctx); err != nil {
			slog.Error("lobby clean-up", "error", err)
		} else if n > 0 {
			slog.Info("lobby clean-up", "deleted", n)
		}
		select {
		case <-ctx.Done():
			return
		case <-ticker.C:
		}
	}
}

func (h *Hub) create(ctx context.Context, member, user, name string, avatar int, o rules.Options, group string) (string, error) {
	if group != "" {
		ok, err := user != "" && h.InGroup != nil, error(nil)
		if ok {
			ok, err = h.InGroup(ctx, user, group)
		}
		if err != nil {
			return "", err
		}
		if !ok {
			return "", game.ErrNotAllowed
		}
	}
	for {
		l := game.New(newCode(), member, o, time.Now())
		l.Group = group
		if err := l.Join(member, name, h.wearable(ctx, user, avatar), false); err != nil {
			return "", err
		}
		if user != "" {
			l.Claim(user, member, h.admin(ctx, user))
		}
		err := h.store.CreateLobby(ctx, l)
		if errors.Is(err, ErrCodeTaken) {
			continue
		}
		return l.Code, err
	}
}

func (h *Hub) admin(ctx context.Context, user string) bool {
	return user != "" && h.IsAdmin != nil && h.IsAdmin(ctx, user)
}

func (h *Hub) prizes(ctx context.Context, user string) int {
	if user == "" || h.PrizesOf == nil {
		return 0
	}
	return h.PrizesOf(ctx, user)
}

// wearable gives back the avatar, or a common one when it has not been won.
// Those found in the app are trusted: guests have them too.
func (h *Hub) wearable(ctx context.Context, user string, avatar int) int {
	if avatar <= game.GoldenAvatar || game.MayWear(avatar, h.prizes(ctx, user)|game.FoundInApp) {
		return avatar
	}
	return 0
}

func newCode() string {
	b := make([]byte, codeLength)
	rand.Read(b)
	for i := range b {
		b[i] = codeAlphabet[int(b[i])%len(codeAlphabet)]
	}
	return string(b)
}

// room is a lobby in memory. Every field is guarded by mu, except users.
type room struct {
	hub   *Hub
	code  string
	users int // guarded by hub.mu

	mu         sync.Mutex
	state      *game.Lobby // nil until loaded
	conns      map[*conn]struct{}
	since      map[string]time.Time // connected members, from when
	hostLostAt time.Time            // zero while the host is connected
	hostTimer  *time.Timer
	closed     bool // by an admin: it is no longer in the store
}

// acquire returns the room of a lobby, loading it when needed. Callers must
// release it: a room without users leaves the memory.
func (h *Hub) acquire(ctx context.Context, code string) (*room, error) {
	h.mu.Lock()
	r := h.rooms[code]
	if r == nil {
		r = &room{hub: h, code: code, conns: map[*conn]struct{}{}, since: map[string]time.Time{}}
		h.rooms[code] = r
	}
	r.users++
	h.mu.Unlock()

	r.mu.Lock()
	defer r.mu.Unlock()
	if r.closed {
		h.release(r)
		return nil, ErrNotFound
	}
	if r.state == nil {
		state, err := h.store.LoadLobby(ctx, code)
		if err != nil {
			h.release(r)
			return nil, err
		}
		r.state = state
		r.hostLostAt = time.Now()
	}
	return r, nil
}

func (h *Hub) release(r *room) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if r.users--; r.users == 0 {
		delete(h.rooms, r.code)
	}
}

// change applies fn to a copy, saves it, and only then shows it to everyone.
func (r *room) change(fn func(*game.Lobby) error) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.changeLocked(fn)
}

func (r *room) changeLocked(fn func(*game.Lobby) error) error {
	if r.closed {
		return ErrNotFound
	}
	next, err := clone(r.state)
	if err != nil {
		return err
	}
	if err := fn(next); err != nil {
		return err
	}
	// The host may have left.
	if !next.IsMember(next.Host) {
		if id := r.nextHost(next); id != "" {
			next.Promote(id)
		} else if len(next.Members) > 0 {
			next.Promote(next.Members[0].ID)
		}
	}
	// Not the request's context: a device that disconnects must not lose its move.
	ctx, cancel := context.WithTimeout(context.Background(), saveTimeout)
	defer cancel()
	if err := r.hub.store.SaveLobby(ctx, next); err != nil {
		return err
	}
	r.state = next
	r.watchHost()
	r.broadcast()
	return nil
}

func clone(l *game.Lobby) (*game.Lobby, error) {
	data, err := json.Marshal(l)
	if err != nil {
		return nil, err
	}
	var c game.Lobby
	return &c, json.Unmarshal(data, &c)
}

func (r *room) online(member string) bool {
	_, ok := r.since[member]
	return ok
}

func (r *room) broadcast() {
	for c := range r.conns {
		c.send(r.state.View(c.member, r.online))
	}
}

// connect adds a device and sends the state to everyone.
func (r *room) connect(c *conn) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.closed {
		return errClosed
	}
	if !r.state.IsMember(c.member) {
		return game.ErrNotMember
	}
	r.conns[c] = struct{}{}
	if !r.online(c.member) {
		r.since[c.member] = time.Now()
	}
	if c.member == r.state.Creator && c.member != r.state.Host {
		err := r.changeLocked(func(l *game.Lobby) error { l.Promote(c.member); return nil })
		if err == nil {
			return nil // everyone has the new state
		}
		slog.Error("host return", "error", err) // still in the lobby, without the role
	}
	r.watchHost()
	r.broadcast()
	return nil
}

func (r *room) disconnect(c *conn) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if _, ok := r.conns[c]; !ok {
		return
	}
	delete(r.conns, c)
	for other := range r.conns {
		if other.member == c.member {
			return // still here with another device
		}
	}
	delete(r.since, c.member)
	r.watchHost()
	r.broadcast()
}

// watchHost starts or stops the countdown that replaces an absent host.
func (r *room) watchHost() {
	if r.closed {
		return
	}
	if r.online(r.state.Host) {
		r.hostLostAt = time.Time{}
		if r.hostTimer != nil {
			r.hostTimer.Stop()
			r.hostTimer = nil
		}
		return
	}
	if r.hostLostAt.IsZero() {
		r.hostLostAt = time.Now()
	}
	if r.hostTimer == nil && len(r.conns) > 0 {
		r.hostTimer = time.AfterFunc(time.Until(r.hostLostAt.Add(r.hub.hostGrace)), r.replaceHost)
	}
}

func (r *room) replaceHost() {
	r.mu.Lock()
	defer r.mu.Unlock()
	r.hostTimer = nil
	if r.online(r.state.Host) {
		return
	}
	id := r.nextHost(r.state)
	if id == "" {
		return // the next device to connect starts the countdown again
	}
	if err := r.changeLocked(func(l *game.Lobby) error { l.Promote(id); return nil }); err != nil {
		slog.Error("host change", "error", err)
	}
}

// nextHost is the player connected for the longest time, or a spectator when
// no player is connected.
func (r *room) nextHost(l *game.Lobby) string {
	best := ""
	better := func(id string) bool {
		if best == "" || l.Owns(id) != l.Owns(best) {
			return best == "" || l.Owns(id)
		}
		return r.since[id].Before(r.since[best])
	}
	for id := range r.since {
		if l.IsMember(id) && better(id) {
			best = id
		}
	}
	return best
}
