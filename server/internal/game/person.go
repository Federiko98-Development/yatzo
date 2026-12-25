package game

import (
	"slices"
	"time"
)

// Reactions is how many short phrases a device can send. The app knows them.
const Reactions = 8

// PlayerOf finds the player of an account, or the first guest of a device when
// user is empty. Removed players do not count.
func (l *Lobby) PlayerOf(user, member string) *Player {
	i := slices.IndexFunc(l.Players, func(p Player) bool {
		if p.Removed || p.User != user {
			return false
		}
		return user != "" || p.Owner == member
	})
	if i < 0 {
		return nil
	}
	return &l.Players[i]
}

// Claim links the player of a device to an account, once per lobby and device.
func (l *Lobby) Claim(user, member string) bool {
	if slices.ContainsFunc(l.Players, func(p Player) bool {
		return p.User == user || (p.Owner == member && p.User != "")
	}) {
		return false
	}
	p := l.PlayerOf("", member)
	if p == nil {
		return false
	}
	p.User = user
	return true
}

// Forget takes the name of a deleted account out of the lobby.
func (l *Lobby) Forget(user string) {
	for i := range l.Players {
		p := &l.Players[i]
		if p.User != user {
			continue
		}
		for j := range l.Contests {
			if l.Contests[j].By == p.Name {
				l.Contests[j].By = ""
			}
		}
		if m := l.member(p.Owner); m != nil {
			m.Name = ""
		}
		p.User, p.Name = "", ""
	}
}

// Follow brings a member of a finished game into its rematch, with the same
// players. When the rematch has already started one can only watch.
func (l *Lobby) Follow(old *Lobby, id string) error {
	m := old.member(id)
	if m == nil {
		return ErrNotMember
	}
	if l.member(id) != nil {
		return nil
	}
	joined := false
	for _, p := range old.Players {
		if p.Owner != id || p.Removed || l.Phase != Waiting {
			continue
		}
		var err error
		if joined {
			err = l.addPlayer(id, p.Name, p.Avatar)
		} else {
			err = l.Join(id, p.Name, p.Avatar, false)
		}
		if err != nil {
			return err
		}
		l.Players[len(l.Players)-1].User = p.User
		joined = true
	}
	if joined {
		return nil
	}
	return l.Join(id, m.Name, 0, true)
}

// EndedAt is when the game finished, as far as it is known.
func (l *Lobby) EndedAt() time.Time {
	if l.Ended.IsZero() {
		return l.CreatedAt
	}
	return l.Ended
}

// FirstPlayer has the name and avatar of a member; the avatar is -1 when it only watches.
func (l *Lobby) FirstPlayer(member string) (name string, avatar int) {
	for _, p := range l.Players {
		if p.Owner == member && !p.Removed {
			return p.Name, p.Avatar
		}
	}
	return l.memberName(member), -1
}
