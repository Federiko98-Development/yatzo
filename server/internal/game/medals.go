package game

import (
	"slices"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Medals are when an account won each level of each kind of medal, in Unix
// milliseconds.
type Medals map[string][]int64

// goals are the levels of the medals, in the order they are shown. Those with
// one level only are won once.
var goals = []struct {
	kind   string
	levels []int
}{
	{"wins", []int{1, 10, 50}},
	{"games", []int{10, 50, 100}},
	{"streak", []int{3, 5, 10}},
	{"yahtzee", []int{1, 10, 50}},
	{"score", []int{200, 250, 300}},
	{"bonus", []int{2, 3, 5}},
	{"nemesis", []int{5, 10, 25}},
	{"group", []int{10, 25, 50}},
	{"comeback", []int{1}},
	{"photo", []int{1}},
	{zeros, []int{1}},
}

const (
	// zeros is a surprise: nobody is told about it before winning it.
	zeros     = "zeros"
	manyZeros = 5
)

// Progress is a medal as its owner sees it.
type Progress struct {
	Kind  string  `json:"kind"`
	Goals []int   `json:"goals"`
	Value int     `json:"value"`
	Won   []int64 `json:"won"` // when, for each level already won
}

// Held is a medal as the others see it.
type Held struct {
	Kind  string `json:"kind"`
	Level int    `json:"level"` // from 1
	Of    int    `json:"of"`    // how many levels there are
	Goal  int    `json:"goal"`  // what this level asks for
}

// AwardMedals counts the finished games of an account for its medals, and adds
// to those already won. Only games against another account count.
func AwardMedals(lobbies []*Lobby, user string, before Medals) ([]Progress, Medals) {
	values := map[string]int{}
	won := Medals{}
	for kind, dates := range before {
		won[kind] = slices.Clone(dates)
	}
	streak, bonuses := 0, 0
	beaten, groups := map[string]int{}, map[string]int{}
	reach := func(kind string, value int) { values[kind] = max(values[kind], value) }

	games := slices.Clone(lobbies)
	slices.SortStableFunc(games, func(a, b *Lobby) int { return a.EndedAt().Compare(b.EndedAt()) })
	for _, l := range games {
		if l.quitBy(user) {
			streak = 0
			continue
		}
		p := l.PlayerOf(user, "")
		if p == nil || l.Phase != Revealed || !l.contended() {
			continue
		}
		score := p.Sheet.Score(l.Options)
		first, _ := l.Won(p)
		values["games"]++
		values["yahtzee"] += p.yahtzees()
		reach("score", score.Total)
		if first {
			values["wins"]++
			streak++
			if l.trailed(p) {
				values["comeback"] = 1
			}
			if l.margin(p) == 1 {
				values["photo"] = 1
			}
		} else {
			streak = 0
		}
		reach("streak", streak)
		if score.UpperBonus > 0 {
			bonuses++
		} else {
			bonuses = 0
		}
		reach("bonus", bonuses)
		for _, other := range l.Players {
			if !other.Removed && other.User != "" && other.User != user && other.Sheet.Score(l.Options).Total < score.Total {
				beaten[other.User]++
				reach("nemesis", beaten[other.User])
			}
		}
		if l.Group != "" {
			groups[l.Group]++
			reach("group", groups[l.Group])
		}
		if p.zeros() >= manyZeros {
			values[zeros] = 1
		}
		for _, g := range goals {
			for len(won[g.kind]) < len(g.levels) && values[g.kind] >= g.levels[len(won[g.kind])] {
				won[g.kind] = append(won[g.kind], l.EndedAt().UnixMilli())
			}
		}
	}

	list := []Progress{}
	for _, g := range goals {
		dates := won[g.kind]
		if g.kind == zeros && len(dates) == 0 {
			continue
		}
		list = append(list, Progress{g.kind, g.levels, values[g.kind], append([]int64{}, dates...)})
	}
	return list, won
}

// quitBy tells whether an account left the game while the others were playing.
func (l *Lobby) quitBy(user string) bool {
	return slices.ContainsFunc(l.Players, func(p Player) bool { return p.User == user && p.Quit })
}

// margin is how much better than everyone else a player did.
func (l *Lobby) margin(p *Player) int {
	best := 0
	for _, other := range l.Players {
		if !other.Removed && other.ID != p.ID {
			best = max(best, other.Sheet.Score(l.Options).Total)
		}
	}
	return p.Sheet.Score(l.Options).Total - best
}

// trailed tells whether a player was alone in the last place at half time.
func (l *Lobby) trailed(p *Player) bool {
	half := func(s rules.Sheet) int { return s[:len(s)/2].Score(l.Options).Total }
	return !slices.ContainsFunc(l.Players, func(other Player) bool {
		return !other.Removed && other.ID != p.ID && half(other.Sheet) <= half(p.Sheet)
	})
}

func (p *Player) zeros() int {
	n := 0
	for _, m := range p.Sheet {
		if m.Value == 0 {
			n++
		}
	}
	return n
}

// Held lists the medals won, the most precious first.
func (m Medals) Held() []Held {
	list := []Held{}
	for _, g := range goals {
		if level := min(len(m[g.kind]), len(g.levels)); level > 0 {
			list = append(list, Held{g.kind, level, len(g.levels), g.levels[level-1]})
		}
	}
	slices.SortStableFunc(list, func(a, b Held) int { return b.worth() - a.worth() })
	return list
}

func (h Held) worth() int {
	switch {
	case h.Kind == zeros:
		return 0
	case h.Of == 1:
		return 3 // made of gold like the last level of the others
	}
	return h.Level
}

// Shown is the medal chosen by its owner, or the most precious one. Nil without any.
func (m Medals) Shown(chosen string) *Held {
	list := m.Held()
	if len(list) == 0 {
		return nil
	}
	i := slices.IndexFunc(list, func(h Held) bool { return h.Kind == chosen })
	return &list[max(i, 0)]
}

// NewMedal is won by a player with the game that has just ended.
type NewMedal struct {
	Player string `json:"player"`
	Held
}

// WonNow lists the medals that a player owes to this game: the highest level of each.
func (l *Lobby) WonNow(player string, m Medals) []NewMedal {
	var list []NewMedal
	at := l.EndedAt().UnixMilli()
	for _, h := range m.Held() {
		if m[h.Kind][h.Level-1] == at {
			list = append(list, NewMedal{player, h})
		}
	}
	return list
}
