package game

import "slices"

// Won tells whether a player has the highest total, alone or tied. counts is
// false when nobody else was left to beat.
func (l *Lobby) Won(p *Player) (won, counts bool) {
	total := p.Sheet.Score(l.Options).Total
	won = !slices.ContainsFunc(l.Players, func(other Player) bool {
		return !other.Removed && other.Sheet.Score(l.Options).Total > total
	})
	return won, l.active() > 1
}

// Streak counts the latest games won in a row by an account.
func Streak(finished []*Lobby, user string) int {
	games := slices.Clone(finished)
	slices.SortFunc(games, func(a, b *Lobby) int { return b.EndedAt().Compare(a.EndedAt()) })
	streak := 0
	for _, l := range games {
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
