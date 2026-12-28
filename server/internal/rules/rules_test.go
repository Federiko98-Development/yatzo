package rules

import (
	"encoding/json"
	"maps"
	"os"
	"slices"
	"testing"
)

// jsonMove is [category, value] or [category, value, extra Yahtzee face].
type jsonMove Move

func (m *jsonMove) UnmarshalJSON(data []byte) error {
	parts := []any{&m.Category, &m.Value, &m.ExtraYahtzee}
	return json.Unmarshal(data, &parts)
}

type jsonOptions Options

func (o *jsonOptions) get() Options {
	if o == nil {
		return Options{YahtzeeBonus: true, Joker: true}
	}
	return Options(*o)
}

func (o *jsonOptions) UnmarshalJSON(data []byte) error {
	v := Options{YahtzeeBonus: true, Joker: true}
	err := json.Unmarshal(data, &v)
	*o = jsonOptions(v)
	return err
}

func play(t *testing.T, o Options, moves []jsonMove) Sheet {
	t.Helper()
	var s Sheet
	for _, m := range moves {
		next, err := s.Play(o, Move(m))
		if err != nil {
			t.Fatalf("%v: %v", m, err)
		}
		s = next
	}
	return s
}

func TestSharedCases(t *testing.T) {
	data, err := os.ReadFile("../../../rules-tests/cases.json")
	if err != nil {
		t.Fatal(err)
	}
	var cases struct {
		Allowed []struct {
			Name     string
			Options  *jsonOptions
			Sheet    []jsonMove
			Category Category
			Face     int
			Expect   []int
		}
		Games []struct {
			Name    string
			Options *jsonOptions
			Moves   []jsonMove
			Expect  Score
		}
		Rejected []struct {
			Name    string
			Options *jsonOptions
			Moves   []jsonMove
		}
		Dice []struct {
			Name    string
			Options *jsonOptions
			Sheet   []jsonMove
			Dice    []int
			Expect  map[Category]int // the boxes left out are not allowed
		}
	}
	if err := json.Unmarshal(data, &cases); err != nil {
		t.Fatal(err)
	}
	if len(cases.Allowed) == 0 || len(cases.Games) == 0 || len(cases.Rejected) == 0 || len(cases.Dice) == 0 {
		t.Fatal("missing cases")
	}
	for _, c := range cases.Allowed {
		t.Run("allowed/"+c.Name, func(t *testing.T) {
			o := c.Options.get()
			if got := play(t, o, c.Sheet).Allowed(o, c.Category, c.Face); !slices.Equal(got, c.Expect) {
				t.Errorf("got %v, want %v", got, c.Expect)
			}
		})
	}
	for _, c := range cases.Games {
		t.Run("games/"+c.Name, func(t *testing.T) {
			o := c.Options.get()
			if got := play(t, o, c.Moves).Score(o); got != c.Expect {
				t.Errorf("got %+v, want %+v", got, c.Expect)
			}
		})
	}
	for _, c := range cases.Rejected {
		t.Run("rejected/"+c.Name, func(t *testing.T) {
			o := c.Options.get()
			last := len(c.Moves) - 1
			if _, err := play(t, o, c.Moves[:last]).Play(o, Move(c.Moves[last])); err == nil {
				t.Error("the move must be refused")
			}
		})
	}
	for _, c := range cases.Dice {
		t.Run("dice/"+c.Name, func(t *testing.T) {
			o := c.Options.get()
			got := map[Category]int{}
			for _, box := range slices.Concat(upper, lower) {
				if m, ok := play(t, o, c.Sheet).MoveFor(o, box, c.Dice); ok {
					got[box] = m.Value
				}
			}
			if !maps.Equal(got, c.Expect) {
				t.Errorf("got %v, want %v", got, c.Expect)
			}
		})
	}
}

// Whatever a player does, a game must always reach the end.
func TestEveryStateHasAMove(t *testing.T) {
	all := slices.Concat(upper, lower)
	for _, o := range []Options{{YahtzeeBonus: true, Joker: true}, {YahtzeeBonus: true}, {YahtzeeBonus: true, Joker: true, ZeroYahtzeeLast: true}} {
		for face := 1; face <= 6; face++ {
			for mask := range 1 << len(all) {
				var s Sheet
				for i, c := range all {
					if mask&(1<<i) != 0 {
						s = append(s, Move{Category: c})
					}
				}
				if len(s) == len(all) || !s.used(Yahtzee) {
					continue
				}
				if !slices.ContainsFunc(all, func(c Category) bool { return len(s.Allowed(o, c, face)) > 0 }) {
					t.Fatalf("no move for face %d with %v", face, s)
				}
			}
		}
	}
}

func TestReplace(t *testing.T) {
	o := Options{YahtzeeBonus: true, Joker: true}
	s := Sheet{{Category: Chance, Value: 20}, {Category: Yahtzee, Value: 50}, {Category: Sixes, Value: 30, ExtraYahtzee: 6}}
	fixed, err := s.Replace(o, Chance, Move{Category: Chance, Value: 21})
	if err != nil || fixed[0].Value != 21 || len(fixed) != 3 || s[0].Value != 20 {
		t.Errorf("got %+v, %v; original %+v", fixed, err, s)
	}
	if _, err := s.Replace(o, Yahtzee, Move{Category: FullHouse, Value: 25}); err == nil {
		t.Error("the extra Yahtzee needs the Yahtzee box")
	}
	if _, err := s.Replace(o, Chance, Move{Category: Sixes, Value: 24}); err == nil {
		t.Error("the new box must be free")
	}
}
