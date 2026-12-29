package lobby

import (
	"context"
	"errors"
	"log/slog"
	"reflect"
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

// MedalsOf counts the medals of an account, and saves the new ones: they stay
// also when a game is no longer there to prove them.
func (h *Hub) MedalsOf(ctx context.Context, user string) ([]game.Progress, game.Medals, error) {
	all, err := h.store.LobbiesOf(ctx, user, "")
	if err != nil {
		return nil, nil, err
	}
	before, _, err := h.Medals.Medals(ctx, user)
	if err != nil {
		return nil, nil, err
	}
	list, won := game.AwardMedals(all, user, before)
	if !reflect.DeepEqual(before, won) {
		err = h.Medals.SaveMedals(ctx, user, won)
	}
	return list, won, err
}

// Card is what the others see of an account.
type Card struct {
	Medal  *game.Held  `json:"medal,omitempty"` // the one it shows
	Medals []game.Held `json:"medals"`
	Games  int         `json:"games"`
	Wins   int         `json:"wins"`
	Best   int         `json:"best"`
	Streak int         `json:"streak,omitempty"`
}

func (h *Hub) Card(ctx context.Context, user string) (Card, error) {
	if user == "" || h.Medals == nil {
		return Card{}, ErrNotFound
	}
	_, won, err := h.MedalsOf(ctx, user)
	if err != nil {
		return Card{}, err
	}
	_, chosen, err := h.Medals.Medals(ctx, user)
	if err != nil {
		return Card{}, err
	}
	played, err := h.Played(ctx, user, "")
	if err != nil {
		return Card{}, err
	}
	streak, err := h.Streak(ctx, user)
	if err != nil {
		return Card{}, err
	}
	card := Card{Medal: won.Shown(chosen), Medals: won.Held(), Games: len(played), Streak: streak}
	for _, l := range played {
		p := l.PlayerOf(user, "")
		if first, counts := l.Won(p); first && counts {
			card.Wins++
		}
		card.Best = max(card.Best, p.Sheet.Score(l.Options).Total)
	}
	return card, nil
}

// award tells a lobby which medals its players have won with the game just ended.
func (r *room) award(ctx context.Context) {
	if r.hub.Medals == nil {
		return
	}
	r.mu.Lock()
	ended := r.state
	r.mu.Unlock()
	var medals []game.NewMedal
	for _, p := range ended.Players {
		if p.User == "" || p.Removed {
			continue
		}
		_, won, err := r.hub.MedalsOf(ctx, p.User)
		if err != nil {
			slog.Error("medals", "error", err) // the profile will count them again
			continue
		}
		medals = append(medals, ended.WonNow(p.ID, won)...)
	}
	if len(medals) == 0 {
		return
	}
	if err := r.change(func(l *game.Lobby) error { l.Medals = medals; return nil }); err != nil {
		slog.Error("medals in a lobby", "error", err)
	}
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
