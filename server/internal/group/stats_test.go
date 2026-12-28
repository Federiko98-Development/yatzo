package group

import (
	"reflect"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// played is a finished game, some days after the first one.
func played(day int, totals map[string]int) *game.Lobby {
	l := &game.Lobby{Phase: game.Revealed, Ended: time.UnixMilli(0).AddDate(0, 0, day)}
	for user, total := range totals {
		l.Players = append(l.Players, game.Player{User: user, Sheet: rules.Sheet{{Category: rules.Chance, Value: total}}})
	}
	return l
}

func TestStats(t *testing.T) {
	yahtzee := played(3, map[string]int{"anna": 20, "bruno": 10})
	for i := range yahtzee.Players {
		if yahtzee.Players[i].User == "bruno" {
			yahtzee.Players[i].Sheet = rules.Sheet{{Category: rules.Yahtzee, Value: 50}, {Category: rules.Chance, Value: 30, ExtraYahtzee: 6}}
		}
	}
	left := played(4, map[string]int{"anna": 5, "bruno": 30})
	left.Players[0].Removed = true
	games := []*game.Lobby{
		yahtzee, // not in order
		played(1, map[string]int{"anna": 30, "bruno": 20, "": 99, "stranger": 100}), // the others do not count
		played(2, map[string]int{"anna": 25, "bruno": 25}),
		left, // someone gave up: nobody to play against
	}
	got := stats(games, []string{"anna", "bruno", "carla"})
	day := func(n int) int64 { return time.UnixMilli(0).AddDate(0, 0, n).UnixMilli() }
	for i := range got.Members {
		got.Members[i].sum, got.Members[i].streak, got.Members[i].longest = 0, 0, 0
	}
	want := Stats{
		Games: 3,
		Members: []Member{
			{ID: "bruno", Games: 3, Wins: 2, Average: 42, Best: 80, Yahtzees: 2},
			{ID: "anna", Games: 3, Wins: 2, Average: 25, Best: 30},
		},
		Pairs: []Pair{{A: "anna", B: "bruno", Games: 3, WinsA: 1, WinsB: 1}},
		Records: []Record{
			{Kind: "best", Member: "bruno", Value: 80, At: day(3)},
			{Kind: "gap", Member: "bruno", Value: 60, At: day(3)},
			{Kind: "streak", Member: "anna", Value: 2},
			{Kind: "yahtzees", Member: "bruno", Value: 2},
			{Kind: "worst", Member: "anna", Value: 20, At: day(3)},
		},
	}
	// Anna's 20 is of the third day, Bruno's 20 of the first: the first one stays.
	want.Records[4] = Record{Kind: "worst", Member: "bruno", Value: 20, At: day(1)}
	if !reflect.DeepEqual(got, want) {
		t.Errorf("got  %+v\nwant %+v", got, want)
	}
	if empty := stats(nil, []string{"anna"}); empty.Games != 0 || empty.Members == nil || empty.Records == nil || empty.Pairs == nil {
		t.Errorf("without games: %+v", empty)
	}
}
