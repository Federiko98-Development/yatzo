package group

import (
	"slices"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Stats are the games of the members against each other: who else was playing
// does not count, not even for the wins.
type Stats struct {
	Games   int      `json:"games"`
	Members []Member `json:"members"` // the best first, without who never played
	Pairs   []Pair   `json:"pairs"`
	Records []Record `json:"records"`
}

type Member struct {
	ID       string `json:"id"`
	Games    int    `json:"games"`
	Wins     int    `json:"wins"`
	Average  int    `json:"average"`
	Best     int    `json:"best"`
	Yahtzees int    `json:"yahtzees"`

	sum, streak, longest int
}

// Pair counts who did better when both were playing. The rest are draws.
type Pair struct {
	A     string `json:"a"`
	B     string `json:"b"`
	Games int    `json:"games"`
	WinsA int    `json:"winsA"`
	WinsB int    `json:"winsB"`
}

type Record struct {
	Kind   string `json:"kind"` // best, worst, gap, streak or yahtzees
	Member string `json:"member"`
	Value  int    `json:"value"`
	At     int64  `json:"at,omitempty"` // when it is of one game
}

type score struct {
	user            string
	total, yahtzees int
}

func scores(l *game.Lobby, users []string) []score {
	var list []score
	for _, p := range l.Players {
		if p.Removed || p.User == "" || !slices.Contains(users, p.User) {
			continue
		}
		s := score{user: p.User, total: p.Sheet.Score(l.Options).Total}
		for _, m := range p.Sheet {
			if m.ExtraYahtzee != 0 || m.Category == rules.Yahtzee && m.Value > 0 {
				s.yahtzees++
			}
		}
		list = append(list, s)
	}
	slices.SortStableFunc(list, func(a, b score) int { return b.total - a.total })
	return list
}

func stats(games []*game.Lobby, users []string) Stats {
	games = slices.SortedStableFunc(slices.Values(games), func(a, b *game.Lobby) int { return a.EndedAt().Compare(b.EndedAt()) })
	members := map[string]*Member{}
	pairs := map[[2]string]*Pair{}
	records := map[string]Record{}
	// The first who sets a record keeps it until someone does better.
	record := func(kind string, r Record, better bool) {
		if _, ok := records[kind]; !ok || better {
			r.Kind = kind
			records[kind] = r
		}
	}
	result := Stats{Members: []Member{}, Pairs: []Pair{}, Records: []Record{}}
	for _, l := range games {
		list := scores(l, users)
		if len(list) < 2 {
			continue
		}
		result.Games++
		at := l.EndedAt().UnixMilli()
		for i, s := range list {
			m := members[s.user]
			if m == nil {
				m = &Member{ID: s.user}
				members[s.user] = m
			}
			m.Games++
			m.sum += s.total
			m.Best = max(m.Best, s.total)
			m.Yahtzees += s.yahtzees
			if s.total == list[0].total {
				m.Wins++
				m.streak++
				m.longest = max(m.longest, m.streak)
			} else {
				m.streak = 0
			}
			record("best", Record{Member: s.user, Value: s.total, At: at}, s.total > records["best"].Value)
			record("worst", Record{Member: s.user, Value: s.total, At: at}, s.total < records["worst"].Value)
			for _, other := range list[i+1:] {
				countPair(pairs, s, other)
			}
		}
		if gap := list[0].total - list[1].total; gap > 0 {
			record("gap", Record{Member: list[0].user, Value: gap, At: at}, gap > records["gap"].Value)
		}
	}
	for _, user := range users { // in the order of the group, to be always the same
		m := members[user]
		if m == nil {
			continue
		}
		m.Average = (m.sum + m.Games/2) / m.Games
		result.Members = append(result.Members, *m)
		if m.longest > 1 {
			record("streak", Record{Member: user, Value: m.longest}, m.longest > records["streak"].Value)
		}
		if m.Yahtzees > 0 {
			record("yahtzees", Record{Member: user, Value: m.Yahtzees}, m.Yahtzees > records["yahtzees"].Value)
		}
		for _, other := range users {
			if p := pairs[[2]string{user, other}]; p != nil {
				result.Pairs = append(result.Pairs, *p)
			}
		}
	}
	slices.SortStableFunc(result.Members, func(a, b Member) int {
		if a.Wins != b.Wins {
			return b.Wins - a.Wins
		}
		return b.Average - a.Average
	})
	for _, kind := range []string{"best", "gap", "streak", "yahtzees", "worst"} {
		if r, ok := records[kind]; ok {
			result.Records = append(result.Records, r)
		}
	}
	return result
}

// countPair takes the better score first. The key is in alphabetical order.
func countPair(pairs map[[2]string]*Pair, better, other score) {
	key := [2]string{min(better.user, other.user), max(better.user, other.user)}
	p := pairs[key]
	if p == nil {
		p = &Pair{A: key[0], B: key[1]}
		pairs[key] = p
	}
	p.Games++
	switch {
	case better.total == other.total:
	case better.user == p.A:
		p.WinsA++
	default:
		p.WinsB++
	}
}
