package game

import (
	"slices"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Prizes are looks of the dice, one bit each: the same numbers as in the app.
// Those from Carbon to Galaxy are won here, in digital games, where nobody can
// make up a score. The others are found in the app, which says so itself.
const (
	Rainbow = 1 << iota
	TwoTone
	Night
	Carbon
	Crystal
	Electric
	Lava
	Galaxy
	CrystalAvatar

	FoundInApp = Rainbow | TwoTone | Night | CrystalAvatar
)

const (
	carbonStreak  = 5
	galaxyPoints  = 300
	electricRolls = 2
	lavaRolls     = 1
)

// avatarPrizes gives the prize behind the avatars after GoldenAvatar.
var avatarPrizes = []int{Carbon, CrystalAvatar, Electric, Lava, Galaxy}

// MayWear tells whether an avatar is for everyone or goes with these prizes.
func MayWear(avatar, prizes int) bool {
	i := avatar - GoldenAvatar - 1
	return avatar >= 0 && (i < 0 || i < len(avatarPrizes) && prizes&avatarPrizes[i] != 0)
}

// SetPrizes updates what a member may wear.
func (l *Lobby) SetPrizes(member string, prizes int) {
	if m := l.member(member); m != nil {
		m.Prizes = prizes
	}
}

// Prizes gives what an account has won in its digital games. They count only
// against another account: alone with a guest it would be too easy.
func Prizes(lobbies []*Lobby, user string) int {
	games := slices.Clone(lobbies)
	slices.SortStableFunc(games, func(a, b *Lobby) int { return a.EndedAt().Compare(b.EndedAt()) })
	prizes, streak := 0, 0
	for _, l := range games {
		if !l.Digital {
			continue
		}
		if slices.ContainsFunc(l.Players, func(p Player) bool { return p.User == user && p.Quit }) {
			streak = 0
			continue
		}
		p := l.PlayerOf(user, "")
		if p == nil || l.Phase != Revealed || !l.contended() {
			continue
		}
		if won, _ := l.Won(p); won {
			streak++
		} else {
			streak = 0
		}
		if streak >= carbonStreak {
			prizes |= Carbon
		}
		if !slices.ContainsFunc(p.Sheet, func(m rules.Move) bool { return m.Value == 0 }) {
			prizes |= Crystal
		}
		if p.Sheet.Score(l.Options).Total >= galaxyPoints {
			prizes |= Galaxy
		}
		rolled := p.yahtzees()
		if rolled >= lavaRolls {
			prizes |= Lava
		}
		if rolled >= electricRolls {
			prizes |= Electric
		}
	}
	return prizes
}

// contended tells whether at least two accounts played until the end.
func (l *Lobby) contended() bool {
	first := ""
	for _, p := range l.Players {
		switch {
		case p.Removed || p.User == "":
		case first == "":
			first = p.User
		case p.User != first:
			return true
		}
	}
	return false
}

// yahtzees counts five equal dice wherever they were scored. The sheet does not
// tell all of them, but it is all there is about games from before the count.
func (p *Player) yahtzees() int {
	n := 0
	for _, m := range p.Sheet {
		if m.ExtraYahtzee != 0 || m.Category == rules.Yahtzee && m.Value > 0 {
			n++
		}
	}
	return max(n, p.Yahtzees)
}
