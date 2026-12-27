package lobby

import (
	"context"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
)

// Summary is what an admin sees of a game in progress. It has no scores: the
// admin may be one of its players.
type Summary struct {
	Code       string
	Phase      game.Phase
	Round      int    // 0 when nobody is playing
	Current    string // name of who has to play
	Players    []Seat
	Spectators int // connected now
	UpdatedAt  time.Time
}

type Seat struct {
	Name   string
	Online bool
	Crown  bool
}

// Summaries lists the games not revealed yet, the last used first.
func (h *Hub) Summaries(ctx context.Context) ([]Summary, error) {
	open, err := h.store.OpenLobbies(ctx)
	if err != nil {
		return nil, err
	}
	list := make([]Summary, len(open))
	for i, o := range open {
		view := o.Lobby.View("", h.onlineIn(o.Lobby.Code))
		s := Summary{Code: view.Code, Phase: view.Phase, Round: view.Round, Spectators: len(view.Spectators), UpdatedAt: o.UpdatedAt}
		for _, p := range view.Players {
			if p.Removed {
				continue
			}
			if p.ID == view.Current {
				s.Current = p.Name
			}
			s.Players = append(s.Players, Seat{p.Name, p.Online, p.Crown})
		}
		list[i] = s
	}
	return list, nil
}

func (h *Hub) CountRevealed(ctx context.Context) (int, error) { return h.store.CountRevealed(ctx) }

// errClosed has the code that the devices get when they come back too.
const errClosed game.Error = "not_found"

// Close ends for everyone a game not revealed yet. Its scores are lost.
func (h *Hub) Close(ctx context.Context, code string) error {
	r, err := h.acquire(ctx, normalize(code))
	if err != nil {
		return err
	}
	defer h.release(r)
	r.mu.Lock()
	defer r.mu.Unlock()
	if err := h.store.DeleteOpenLobby(ctx, r.code); err != nil {
		return err
	}
	r.closed = true
	if r.hostTimer != nil {
		r.hostTimer.Stop()
	}
	for c := range r.conns {
		c.cancel() // the device connects again and learns that the lobby is gone
	}
	return nil
}

// onlineIn tells who is connected to a lobby now.
func (h *Hub) onlineIn(code string) func(member string) bool {
	h.mu.Lock()
	r := h.rooms[code]
	h.mu.Unlock() // before locking the room: a room may release itself while locked
	online := map[string]bool{}
	if r != nil {
		r.mu.Lock()
		defer r.mu.Unlock()
		for member := range r.since {
			online[member] = true
		}
	}
	return func(member string) bool { return online[member] }
}
