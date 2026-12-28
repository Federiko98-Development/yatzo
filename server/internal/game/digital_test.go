package game

import (
	"encoding/json"
	"errors"
	"slices"
	"strings"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// digital is a started digital game of anna and bruno.
func digital(t *testing.T) *Lobby {
	t.Helper()
	l := New("ABC234", "anna", rules.Options{YahtzeeBonus: true, Joker: true, ZeroYahtzeeLast: true}, time.Now())
	for _, id := range []string{"anna", "bruno"} {
		if err := l.Join(id, id, 0, false); err != nil {
			t.Fatal(err)
		}
		do(t, l, id, Action{Type: "dice.found", Dice: "Night"})
	}
	do(t, l, "bruno", Action{Type: "digital.propose"})
	if l.Phase != Waiting {
		t.Fatal("it must wait for the others")
	}
	do(t, l, "anna", Action{Type: "digital.accept"})
	if l.Phase != Playing || !l.Digital || l.Proposal != nil {
		t.Fatalf("not started: %+v", l)
	}
	return l
}

func TestDigitalStaysSecret(t *testing.T) {
	l := New("ABC234", "anna", rules.Options{}, time.Now())
	for _, id := range []string{"anna", "bruno"} {
		if err := l.Join(id, id, 0, false); err != nil {
			t.Fatal(err)
		}
	}
	do(t, l, "anna", Action{Type: "dice.found", Dice: "Gold"})
	if err := l.Apply("anna", Action{Type: "digital.propose"}, everyone); !errors.Is(err, ErrNotAllowed) {
		t.Errorf("proposed without bruno's dice: %v", err)
	}
	for _, id := range []string{"anna", "bruno"} {
		data, _ := json.Marshal(l.View(id, everyone))
		if s := strings.ToLower(string(data)); strings.Contains(s, "digital") || strings.Contains(s, "gold") {
			t.Errorf("%s can read about the dice: %s", id, data)
		}
	}
	do(t, l, "bruno", Action{Type: "dice.found", Dice: "Classic"})
	do(t, l, "anna", Action{Type: "digital.propose"})
	if v := l.View("bruno", everyone); v.Proposal == nil || v.Proposal.By != "anna" || v.Proposal.Accepted || !slices.Equal(v.Proposal.Missing, []string{"bruno"}) {
		t.Errorf("proposal: %+v", v.Proposal)
	}
	if err := l.Join("carla", "carla", 0, false); err != nil {
		t.Fatal(err)
	}
	if l.Proposal != nil || l.View("anna", everyone).DigitalReady {
		t.Error("nobody has asked carla")
	}
}

func TestRefusedProposal(t *testing.T) {
	l := New("ABC234", "anna", rules.Options{}, time.Now())
	for _, id := range []string{"anna", "bruno"} {
		_ = l.Join(id, id, 0, false)
		do(t, l, id, Action{Type: "dice.found", Dice: "Classic"})
	}
	do(t, l, "anna", Action{Type: "digital.propose"})
	do(t, l, "bruno", Action{Type: "digital.refuse"})
	if l.Proposal != nil || l.Phase != Waiting || l.Digital {
		t.Errorf("after the refusal: %+v", l)
	}
	do(t, l, "anna", Action{Type: "start"}) // a normal game is still possible
}

func TestDigitalTurn(t *testing.T) {
	l := digital(t)
	refuse := func(who string, a Action) {
		t.Helper()
		next := *l
		next.Players = slices.Clone(l.Players)
		if err := next.Apply(who, a, everyone); err == nil {
			t.Errorf("%s must not %+v", who, a)
		}
	}
	chance := rules.Move{Category: rules.Chance, Value: 30}
	refuse("anna", Action{Type: "move", Turn: 1, Move: chance}) // no dice yet
	refuse("anna", Action{Type: "hold", Turn: 1, Held: []int{0}})
	refuse("bruno", Action{Type: "roll", Turn: 1})
	do(t, l, "anna", Action{Type: "roll", Turn: 1, Held: []int{0}}) // nothing to keep yet
	refuse("anna", Action{Type: "roll", Turn: 1, Held: []int{0, 1, 2, 3, 4}})
	refuse("anna", Action{Type: "roll", Turn: 1, Held: []int{5}})
	refuse("anna", Action{Type: "hold", Turn: 1, Held: []int{1, 1}})

	first := slices.Clone(l.Players[0].Roll.Dice)
	do(t, l, "anna", Action{Type: "hold", Turn: 1, Held: []int{1, 3}})
	if v := l.View("bruno", everyone).Table; v == nil || v.Number != 1 || v.Look != "Night" || !slices.Equal(v.Held, []int{1, 3}) || !slices.Equal(v.Dice, first) {
		t.Errorf("bruno sees %+v", v)
	}
	do(t, l, "anna", Action{Type: "roll", Turn: 1, Held: []int{1, 3}})
	if now := l.Players[0].Roll.Dice; now[1] != first[1] || now[3] != first[3] {
		t.Errorf("the kept dice changed: %v, then %v", first, now)
	}

	// The host skips the own turn after a bad roll: the dice are still those.
	before := slices.Clone(l.Players[0].Roll.Dice)
	do(t, l, "anna", Action{Type: "skip", Turn: 1})
	do(t, l, "bruno", Action{Type: "roll", Turn: 2})
	do(t, l, "bruno", Action{Type: "move", Turn: 2, Move: chance})
	if r := l.Players[0].Roll; r == nil || r.Number != 2 || !slices.Equal(r.Dice, before) {
		t.Errorf("skipping gave new dice: %+v", r)
	}
	do(t, l, "anna", Action{Type: "roll", Turn: 3})
	refuse("anna", Action{Type: "roll", Turn: 3})

	sum := 0
	for _, d := range l.Players[0].Roll.Dice {
		sum += d
	}
	do(t, l, "anna", Action{Type: "move", Turn: 3, Move: chance})
	if got := l.Players[0].Sheet[0].Value; got != sum || l.Players[0].Roll != nil {
		t.Errorf("scored %d with dice worth %d", got, sum)
	}
	refuse("bruno", Action{Type: "contest", Version: l.Version})
	refuse("anna", Action{Type: "correct", Version: l.Version, Move: chance})
	refuse("anna", Action{Type: "fix", Player: "p1", Box: rules.Chance, Move: chance})
}

// Whatever the dice, there is always a box, and every point comes from them.
func TestDigitalGamesEnd(t *testing.T) {
	boxes := []rules.Category{
		rules.Yahtzee, rules.LargeStraight, rules.SmallStraight, rules.FullHouse, rules.FourOfAKind, rules.ThreeOfAKind,
		rules.Sixes, rules.Fives, rules.Fours, rules.Threes, rules.Twos, rules.Ones, rules.Chance,
	}
	counts := [7]int{}
	for range 300 {
		l := digital(t)
		for l.Phase == Playing {
			p := l.player(l.Current)
			do(t, l, p.Owner, Action{Type: "roll", Turn: l.Turn})
			for _, d := range p.Roll.Dice {
				counts[d]++
			}
			i := slices.IndexFunc(boxes, func(c rules.Category) bool {
				_, ok := p.Sheet.MoveFor(l.Options, c, p.Roll.Dice)
				return ok
			})
			if i < 0 {
				t.Fatalf("no box for %v with %v", p.Roll.Dice, p.Sheet)
			}
			do(t, l, p.Owner, Action{Type: "move", Turn: l.Turn, Move: rules.Move{Category: boxes[i], Value: -1}})
		}
		if l.Phase != Finished {
			t.Fatalf("phase %s", l.Phase)
		}
	}
	// 39000 dice: 6500 of each face, give or take 74. Seven times that never happens by chance.
	for face, n := range counts[1:] {
		if n < 6000 || n > 7000 {
			t.Errorf("face %d came out %d times", face+1, n)
		}
	}
}
