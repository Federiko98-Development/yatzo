package game

import (
	"slices"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// played is a finished digital game of u1 against another account.
func played(at int, mine, others rules.Sheet) *Lobby {
	return &Lobby{Phase: Revealed, Digital: true, Ended: time.Unix(int64(at), 0), Players: []Player{
		{ID: "p1", User: "u1", Sheet: mine}, {ID: "p2", User: "u2", Sheet: others},
	}}
}

func chance(points int) rules.Sheet { return rules.Sheet{{Category: rules.Chance, Value: points}} }

func TestPrizes(t *testing.T) {
	yahtzee := rules.Move{Category: rules.Yahtzee, Value: 50}
	zero := rules.Move{Category: rules.Ones}
	with := func(moves ...rules.Move) rules.Sheet { return append(rules.Sheet{zero}, moves...) }
	change := func(l *Lobby, f func(*Lobby)) *Lobby { f(l); return l }
	for name, c := range map[string]struct {
		game *Lobby
		want int
	}{
		"nothing":            {played(1, with(), chance(9)), 0},
		"no zeros":           {played(1, chance(5), chance(9)), Crystal},
		"a yahtzee":          {played(1, with(yahtzee), chance(9)), Lava},
		"two yahtzees":       {played(1, with(yahtzee, rules.Move{Category: rules.Sixes, Value: 30, ExtraYahtzee: 6}), chance(9)), Lava | Electric},
		"two, one elsewhere": {change(played(1, with(yahtzee), chance(9)), func(l *Lobby) { l.Players[0].Yahtzees = 2 }), Lava | Electric},
		"300 points":         {played(1, with(rules.Move{Category: rules.Chance, Value: 300}), chance(9)), Galaxy},
		"299 points":         {played(1, with(rules.Move{Category: rules.Chance, Value: 299}), chance(9)), 0},
		"with real dice":     {change(played(1, chance(300), chance(9)), func(l *Lobby) { l.Digital = false }), 0},
		"not over":           {change(played(1, chance(300), chance(9)), func(l *Lobby) { l.Phase = Finished }), 0},
		"against a guest":    {change(played(1, chance(300), chance(9)), func(l *Lobby) { l.Players[1].User = "" }), 0},
		"against oneself":    {change(played(1, chance(300), chance(9)), func(l *Lobby) { l.Players[1].User = "u1" }), 0},
		"left alone":         {change(played(1, chance(300), chance(9)), func(l *Lobby) { l.Players[1].Removed = true }), 0},
	} {
		if got := Prizes([]*Lobby{c.game}, "u1"); got != c.want {
			t.Errorf("%s: %b instead of %b", name, got, c.want)
		}
	}
}

func TestCarbon(t *testing.T) {
	win := func(at int) *Lobby { return played(at, with0(20), chance(10)) }
	lost := played(3, with0(5), chance(10))
	tie := played(3, with0(10), chance(10))
	real := played(3, with0(5), chance(10))
	real.Digital = false
	quit := played(3, with0(5), chance(10))
	quit.Players[0].Removed, quit.Players[0].Quit, quit.Phase = true, true, Playing
	kicked := played(3, with0(5), chance(10))
	kicked.Players[0].Removed = true
	for name, c := range map[string]struct {
		third *Lobby
		wins  bool
	}{"win": {win(3), true}, "tie": {tie, true}, "loss": {lost, false}, "real dice between": {real, false}, "quit": {quit, false}, "kicked": {kicked, false}} {
		games := []*Lobby{win(5), win(1), c.third, win(4), win(2)}
		if got := Prizes(games, "u1") == Carbon; got != c.wins {
			t.Errorf("%s: %v", name, got)
		}
		// One more win is enough when the third game only did not count.
		neutral := name == "real dice between" || name == "kicked"
		if got := Prizes(append(slices.Clone(games), win(6)), "u1") == Carbon; got != (c.wins || neutral) {
			t.Errorf("%s and one more: %v", name, got)
		}
	}
}

func with0(points int) rules.Sheet {
	return rules.Sheet{{Category: rules.Ones}, {Category: rules.Chance, Value: points}}
}

func TestWonLooks(t *testing.T) {
	l := digital(t)
	look := func() TableView { return *l.View("bruno", everyone).Table }
	do(t, l, "anna", Action{Type: "dice.found", Dice: "Lava"})
	if v := look(); v.Look != "Classic" || v.Skin != "Classic" {
		t.Errorf("a look nobody has won: %+v", v)
	}
	l.SetPrizes("anna", Lava)
	do(t, l, "anna", Action{Type: "dice.found", Dice: "Lava"})
	if v := look(); v.Look != "Classic" || v.Skin != "Lava" {
		t.Errorf("older apps need a look they know: %+v", v)
	}
	do(t, l, "anna", Action{Type: "dice.found", Dice: "Gold"})
	if v := look(); v.Look != "Gold" || v.Skin != "Gold" {
		t.Errorf("gold: %+v", v)
	}
}

func TestWonAvatars(t *testing.T) {
	if MayWear(-1, ^0) || !MayWear(GoldenAvatar, 0) || MayWear(11, ^Carbon) || !MayWear(11, Carbon) || !MayWear(15, Galaxy) || MayWear(16, ^0) {
		t.Error("wrong avatars")
	}
	l := New("ABC234", "anna", rules.Options{}, time.Now())
	_ = l.Join("anna", "Anna", 14, false)
	_ = l.Join("bruno", "Bruno", 14, false)
	if l.Players[0].Avatar != 14 || l.Players[1].Avatar != 14 {
		t.Errorf("two people may have won the same: %+v", l.Players)
	}
	do(t, l, "anna", Action{Type: "player.add", Name: "Carla", Avatar: 14})
	l.SetPrizes("anna", Lava)
	do(t, l, "anna", Action{Type: "player.add", Name: "Dora", Avatar: 14})
	if l.Players[2].Avatar >= Avatars || l.Players[3].Avatar != 14 {
		t.Errorf("friends on the same device: %+v", l.Players)
	}
}

func TestQuitIsRemembered(t *testing.T) {
	l := digital(t)
	l.Players[0].User = "u1"
	do(t, l, "anna", Action{Type: "leave"})
	if !l.Players[0].Quit || l.Players[1].Quit {
		t.Errorf("players: %+v", l.Players)
	}
}
