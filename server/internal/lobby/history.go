package lobby

import (
	"context"
	"errors"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
)

// Played lists the finished games of an account, or of a device when user is empty.
func (h *Hub) Played(ctx context.Context, user, member string) ([]*game.Lobby, error) {
	all, err := h.store.LobbiesOf(ctx, user, member)
	if err != nil {
		return nil, err
	}
	list := all[:0]
	for _, l := range all {
		if l.Phase == game.Revealed && l.PlayerOf(user, member) != nil {
			list = append(list, l)
		}
	}
	return list, nil
}

// Streak counts the games an account has won in a row.
func (h *Hub) Streak(ctx context.Context, user string) (int, error) {
	var quit time.Time
	if h.Quits != nil {
		var err error
		if quit, err = h.Quits.QuitAt(ctx, user); err != nil {
			return 0, err
		}
	}
	played, err := h.Played(ctx, user, "")
	if err != nil {
		return 0, err
	}
	return game.Streak(played, user, quit), nil
}

// Prizes gives what an account has won in its digital games.
func (h *Hub) Prizes(ctx context.Context, user string) (int, error) {
	all, err := h.store.LobbiesOf(ctx, user, "")
	return game.Prizes(all, user), err
}

// refreshStreak shows in a lobby the games an account has won in a row.
func (h *Hub) refreshStreak(ctx context.Context, r *room, user string) error {
	streak, err := h.Streak(ctx, user)
	if err != nil {
		return err
	}
	r.mu.Lock()
	defer r.mu.Unlock()
	next, err := clone(r.state)
	if err != nil || r.closed || !next.SetStreak(user, streak) {
		return err
	}
	return r.changeLocked(func(l *game.Lobby) error { l.SetStreak(user, streak); return nil })
}

// Result is a finished game as its players saw it. ErrNotFound for the others.
func (h *Hub) Result(ctx context.Context, code, user, member string) (game.View, error) {
	r, err := h.acquire(ctx, normalize(code))
	if err != nil {
		return game.View{}, err
	}
	defer h.release(r)
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.state.Phase != game.Revealed || r.state.PlayerOf(user, member) == nil {
		return game.View{}, ErrNotFound
	}
	return r.state.View(member, r.online), nil
}

// Claim links to an account the games played on a device as a guest.
func (h *Hub) Claim(ctx context.Context, user, member string) error {
	admin := h.admin(ctx, user)
	return h.each(ctx, "", member, func(l *game.Lobby) { l.Claim(user, member, admin) })
}

// Forget takes a deleted account out of every lobby.
func (h *Hub) Forget(ctx context.Context, user string) error {
	return h.each(ctx, user, "", func(l *game.Lobby) { l.Forget(user) })
}

func (h *Hub) each(ctx context.Context, user, member string, fn func(*game.Lobby)) error {
	list, err := h.store.LobbiesOf(ctx, user, member)
	if err != nil {
		return err
	}
	for _, l := range list {
		err := h.update(ctx, l.Code, func(l *game.Lobby) error { fn(l); return nil })
		if err != nil && !errors.Is(err, ErrNotFound) { // it may have just expired
			return err
		}
	}
	return nil
}

func (h *Hub) update(ctx context.Context, code string, fn func(*game.Lobby) error) error {
	r, err := h.acquire(ctx, code)
	if err != nil {
		return err
	}
	defer h.release(r)
	return r.change(fn)
}

// rematch brings a member of a finished game to the next one. The first who
// asks creates it and becomes its host.
func (h *Hub) rematch(ctx context.Context, r *room, member string) (string, error) {
	var code string
	var created bool
	r.mu.Lock()
	defer r.mu.Unlock()
	old := r.state
	if old.Phase != game.Revealed {
		return "", game.ErrStale
	}
	if old.Next != "" {
		code = old.Next
		// The rooms are locked from the old one to the new one, never backwards.
		err := h.update(ctx, code, func(l *game.Lobby) error { return l.Follow(old, member) })
		if err == nil {
			return code, nil
		}
		if !errors.Is(err, ErrNotFound) {
			return "", err
		}
	}
	for !created {
		l := game.New(newCode(), member, old.Options, time.Now())
		l.Group = old.Group
		if err := l.Follow(old, member); err != nil {
			return "", err
		}
		err := h.store.CreateLobby(ctx, l)
		if err != nil && !errors.Is(err, ErrCodeTaken) {
			return "", err
		}
		code, created = l.Code, err == nil
	}
	return code, r.changeLocked(func(l *game.Lobby) error { l.Next = code; return nil })
}
