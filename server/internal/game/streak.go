package game

import (
	"slices"
	"time"
)

// Won tells whether a player has the highest total, alone or tied. counts is
// false when nobody else was left to beat.
func (l *Lobby) Won(p *Player) (won, counts bool) {
	total := p.Sheet.Score(l.Options).Total
	won = !slices.ContainsFunc(l.Players, func(other Player) bool {
		return !other.Removed && other.Sheet.Score(l.Options).Total > total
	})
	return won, l.active() > 1
}

// Streak counts the latest games won in a row by an account, since the last
// one it abandoned.
func Streak(finished []*Lobby, user string, quit time.Time) int {
	games := slices.Clone(finished)
	slices.SortFunc(games, func(a, b *Lobby) int { return b.EndedAt().Compare(a.EndedAt()) })
	streak := 0
	for _, l := range games {
		if !l.EndedAt().After(quit) {
			break
		}
		won, counts := l.Won(l.PlayerOf(user, ""))
		if !counts {
			continue
		}
		if !won {
			break
		}
		streak++
	}
	return streak
}

// abandons tells whether a member would abandon the game by leaving now: it has
// started, is not over, and someone else is still playing.
func (l *Lobby) abandons(member string) bool {
	return (l.Phase == Playing || l.Phase == Finished) &&
		slices.ContainsFunc(l.Players, func(p Player) bool { return !p.Removed && p.Owner != member })
}

// Quits gives the account of a member who would abandon the game by leaving now.
func (l *Lobby) Quits(member string) string {
	if !l.abandons(member) {
		return ""
	}
	for _, p := range l.Players {
		if !p.Removed && p.Owner == member && p.User != "" {
			return p.User
		}
	}
	return ""
}

// SetStreak updates the streak of an account until the end of the game, which
// then counts for itself. It tells whether something changed.
func (l *Lobby) SetStreak(user string, streak int) bool {
	p := l.PlayerOf(user, "")
	if user == "" || p == nil || l.Phase == Revealed || p.Streak == streak {
		return false
	}
	p.Streak = streak
	return true
}

// countStreaks adds the game that has just ended.
func (l *Lobby) countStreaks() {
	for i := range l.Players {
		p := &l.Players[i]
		if p.User == "" || p.Removed {
			continue
		}
		if won, counts := l.Won(p); counts && won {
			p.Streak++
		} else if counts {
			p.Streak = 0
		}
	}
}
