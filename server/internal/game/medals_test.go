package game

import (
	"slices"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

func medal(list []Progress, kind string) Progress {
	i := slices.IndexFunc(list, func(p Progress) bool { return p.Kind == kind })
	if i < 0 {
		return Progress{}
	}
	return list[i]
}

func TestMedalsOfOneGame(t *testing.T) {
	zero := func(n int) rules.Sheet {
		sheet := chance(50)
		for _, c := range []rules.Category{rules.Ones, rules.Twos, rules.Threes, rules.Fours, rules.Fives}[:n] {
			sheet = append(sheet, rules.Move{Category: c})
		}
		return sheet
	}
	halves := func(first, second int) rules.Sheet {
		return rules.Sheet{{Category: rules.Chance, Value: first}, {Category: rules.Sixes, Value: second}}
	}
	change := func(l *Lobby, f func(*Lobby)) *Lobby { f(l); return l }
	three := func(l *Lobby) {
		l.Players = append(l.Players, Player{ID: "p3", Name: "guest", Sheet: halves(5, 6)})
	}
	for name, c := range map[string]struct {
		game *Lobby
		kind string
		won  int
	}{
		"a win":                      {played(1, chance(20), chance(10)), "wins", 1},
		"a tie is a win":             {played(1, chance(20), chance(20)), "wins", 1},
		"a defeat":                   {played(1, chance(10), chance(20)), "wins", 0},
		"with real dice":             {change(played(1, chance(20), chance(10)), func(l *Lobby) { l.Digital = false }), "wins", 1},
		"against a guest":            {change(played(1, chance(20), chance(10)), func(l *Lobby) { l.Players[1].User = "" }), "wins", 0},
		"not over":                   {change(played(1, chance(20), chance(10)), func(l *Lobby) { l.Phase = Finished }), "wins", 0},
		"by one point":               {played(1, chance(20), chance(19)), "photo", 1},
		"by two points":              {played(1, chance(20), chance(18)), "photo", 0},
		"tied":                       {played(1, chance(20), chance(20)), "photo", 0},
		"beaten by one point":        {played(1, chance(19), chance(20)), "photo", 0},
		"last, then first":           {played(1, halves(5, 30), halves(20, 6)), "comeback", 1},
		"last, then last":            {played(1, halves(5, 6), halves(20, 6)), "comeback", 0},
		"always first":               {played(1, halves(20, 30), halves(5, 6)), "comeback", 0},
		"last with another":          {change(played(1, halves(5, 30), halves(20, 6)), three), "comeback", 0},
		"five zeros":                 {played(1, zero(5), chance(9)), zeros, 1},
		"four zeros":                 {played(1, zero(4), chance(9)), zeros, 0},
		"both levels at once":        {played(1, chance(250), chance(9)), "score", 2},
		"almost":                     {played(1, chance(199), chance(9)), "score", 0},
		"a yahtzee scored elsewhere": {change(played(1, chance(25), chance(9)), func(l *Lobby) { l.Players[0].Yahtzees = 1 }), "yahtzee", 1},
	} {
		list, won := AwardMedals([]*Lobby{c.game}, "u1", nil)
		if got := medal(list, c.kind); len(got.Won) != c.won || len(won[c.kind]) != c.won {
			t.Errorf("%s: %+v, saved %v", name, got, won)
		}
		if c.won == 0 && c.kind == zeros && medal(list, zeros).Kind != "" {
			t.Errorf("%s: the surprise is told", name)
		}
	}
}

func TestMedalsOfManyGames(t *testing.T) {
	bonus := rules.Sheet{
		{Category: rules.Sixes, Value: 30}, {Category: rules.Fives, Value: 25}, {Category: rules.Fours, Value: 16},
	}
	var games []*Lobby
	for i := range 10 {
		l := played(i+1, bonus, chance(10))
		l.Group = "g"
		games = append(games, l)
	}
	slices.Reverse(games) // the order they come in does not matter
	list, won := AwardMedals(games, "u1", nil)
	for kind, want := range map[string][]int64{
		"games": {10_000}, "wins": {1_000, 10_000}, "streak": {3_000, 5_000, 10_000}, "bonus": {2_000, 3_000, 5_000},
		"nemesis": {5_000, 10_000}, "group": {10_000},
	} {
		if got := medal(list, kind).Won; !slices.Equal(got, want) {
			t.Errorf("%s: %v instead of %v", kind, got, want)
		}
	}
	if got := medal(list, "games"); got.Value != 10 || !slices.Equal(got.Goals, []int{10, 50, 100}) {
		t.Errorf("progress: %+v", got)
	}

	// What is won stays also without the games, with its own date.
	list, again := AwardMedals(games[:1], "u1", won)
	if got := medal(list, "streak"); len(got.Won) != 3 || got.Won[0] != 3_000 || got.Value != 1 {
		t.Errorf("a medal is lost: %+v", got)
	}
	if len(again["streak"]) != 3 || len(won["streak"]) != 3 {
		t.Errorf("saved: %v", again)
	}

	// Leaving a game breaks the streak, but takes nothing away.
	quit := played(5, bonus, chance(10))
	quit.Players[0].Removed, quit.Players[0].Quit, quit.Phase = true, true, Playing
	quit.CreatedAt, quit.Ended = time.Unix(5, 5), time.Time{}
	list, _ = AwardMedals(append(games, quit), "u1", nil)
	if got := medal(list, "streak"); got.Value != 5 || medal(list, "games").Value != 10 {
		t.Errorf("after leaving: %+v", got)
	}
}

func TestHeldMedals(t *testing.T) {
	won := Medals{"wins": {1, 2}, "photo": {2}, "games": {1}, zeros: {2}, "unknown": {1}}
	want := []Held{{"photo", 1, 1, 1}, {"wins", 2, 3, 10}, {"games", 1, 3, 10}, {zeros, 1, 1, 1}}
	if got := won.Held(); !slices.Equal(got, want) {
		t.Errorf("held: %v", got)
	}
	if got := won.Shown(""); got == nil || got.Kind != "photo" {
		t.Errorf("without a choice: %v", got)
	}
	if got := won.Shown("games"); got == nil || got.Kind != "games" {
		t.Errorf("the chosen one: %v", got)
	}
	if got := (Medals{}).Shown("games"); got != nil {
		t.Errorf("without medals: %v", got)
	}
	l := &Lobby{Ended: time.UnixMilli(2)}
	if got := l.WonNow("p1", won); len(got) != 3 || got[1] != (NewMedal{"p1", Held{"wins", 2, 3, 10}}) {
		t.Errorf("won now: %v", got)
	}
}
