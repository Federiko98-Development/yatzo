// Package rules implements Yahtzee scoring. The Kotlin client has the same
// logic: both must pass rules-tests/cases.json.
package rules

import (
	"errors"
	"slices"
)

type Category string

const (
	Ones          Category = "ones"
	Twos          Category = "twos"
	Threes        Category = "threes"
	Fours         Category = "fours"
	Fives         Category = "fives"
	Sixes         Category = "sixes"
	ThreeOfAKind  Category = "threeOfAKind"
	FourOfAKind   Category = "fourOfAKind"
	FullHouse     Category = "fullHouse"
	SmallStraight Category = "smallStraight"
	LargeStraight Category = "largeStraight"
	Yahtzee       Category = "yahtzee"
	Chance        Category = "chance"
)

var (
	upper = []Category{Ones, Twos, Threes, Fours, Fives, Sixes}
	lower = []Category{ThreeOfAKind, FourOfAKind, FullHouse, SmallStraight, LargeStraight, Yahtzee, Chance}
)

const (
	upperBonusThreshold = 63
	upperBonusValue     = 35
	yahtzeeValue        = 50
	yahtzeeBonusValue   = 100
)

var ErrNotAllowed = errors.New("this score is not allowed in this box")

type Options struct {
	YahtzeeBonus bool `json:"yahtzeeBonus"`
	Joker        bool `json:"joker"`
	// The Yahtzee box takes a zero only when it is the last one left. Games
	// from before this rule do not have it.
	ZeroYahtzeeLast bool `json:"zeroYahtzeeLast"`
	// Not a rule: the app may tell the players where to score their dice.
	DiceHelp bool `json:"diceHelp"`
	// Not a rule: how many moves each player may contest in a game. Nil, as
	// before the limit existed, is without limit; with 0 nobody can.
	MaxContests *int `json:"maxContests,omitempty"`
}

// Move is a scored box. ExtraYahtzee is the die face (1-6) when the roll was a
// Yahtzee and the Yahtzee box was already used, otherwise 0.
type Move struct {
	Category     Category `json:"category"`
	Value        int      `json:"value"`
	ExtraYahtzee int      `json:"extraYahtzee,omitempty"`
}

// Sheet lists the moves of one player in the order they were made.
type Sheet []Move

type Score struct {
	Upper, UpperBonus, Lower, YahtzeeBonus, Total int
	Complete                                      bool
}

func (s Sheet) find(c Category) (Move, bool) {
	i := slices.IndexFunc(s, func(m Move) bool { return m.Category == c })
	if i < 0 {
		return Move{}, false
	}
	return s[i], true
}

func (s Sheet) used(c Category) bool {
	_, ok := s.find(c)
	return ok
}

// Allowed returns the values that can go in a box. face is 0, or the die face
// when the player declares an extra Yahtzee.
func (s Sheet) Allowed(o Options, c Category, face int) []int {
	if s.used(c) {
		return nil
	}
	if face != 0 {
		return s.allowedForYahtzee(o, c, face)
	}
	values := baseValues(c)
	if c == Yahtzee && o.ZeroYahtzeeLast && len(s) < len(upper)+len(lower)-1 {
		return []int{yahtzeeValue}
	}
	if !s.used(Yahtzee) {
		return values
	}
	return slices.DeleteFunc(values, func(v int) bool {
		implied := impliedFace(c, v)
		return implied != 0 && !slices.Contains(s.allowedForYahtzee(o, c, implied), v)
	})
}

func (s Sheet) allowedForYahtzee(o Options, c Category, face int) []int {
	if face < 1 || face > 6 || !s.used(Yahtzee) || c == Yahtzee {
		return nil
	}
	isUpper := slices.Contains(upper, c)
	sum := 5 * face
	if !o.Joker {
		switch {
		case isUpper && c != upper[face-1], c == FullHouse, c == SmallStraight, c == LargeStraight:
			return []int{0}
		}
		return []int{sum}
	}

	if match := upper[face-1]; !s.used(match) {
		if c == match {
			return []int{sum}
		}
		return nil
	}
	lowerOpen := slices.ContainsFunc(lower, func(l Category) bool { return !s.used(l) })
	if isUpper {
		if lowerOpen {
			return nil
		}
		return []int{0}
	}
	switch c {
	case FullHouse:
		return []int{25}
	case SmallStraight:
		return []int{30}
	case LargeStraight:
		return []int{40}
	}
	return []int{sum}
}

// Play adds a move after checking it. Values that only five equal dice can
// give are recorded as an extra Yahtzee even when the player did not say so.
func (s Sheet) Play(o Options, m Move) (Sheet, error) {
	if m.ExtraYahtzee == 0 && s.used(Yahtzee) {
		m.ExtraYahtzee = impliedFace(m.Category, m.Value)
	}
	if !slices.Contains(s.Allowed(o, m.Category, m.ExtraYahtzee), m.Value) {
		return s, ErrNotAllowed
	}
	return append(slices.Clone(s), m), nil
}

// MoveFor is the move that five real dice make in a box, or false when the
// rules do not allow it. Unlike Allowed, here the dice tell everything.
func (s Sheet) MoveFor(o Options, c Category, dice []int) (Move, bool) {
	face := 0
	if s.used(Yahtzee) && !slices.ContainsFunc(dice, func(d int) bool { return d != dice[0] }) {
		face = dice[0]
	}
	allowed := s.Allowed(o, c, face)
	if face != 0 {
		if len(allowed) != 1 {
			return Move{}, false
		}
		return Move{Category: c, Value: allowed[0], ExtraYahtzee: face}, true
	}
	value := worth(c, dice)
	return Move{Category: c, Value: value}, slices.Contains(allowed, value)
}

// worth is the value of the dice in a box, without the joker.
func worth(c Category, dice []int) int {
	counts, sum := [7]int{}, 0
	for _, d := range dice {
		counts[d]++
		sum += d
	}
	if i := slices.Index(upper, c); i >= 0 {
		return counts[i+1] * (i + 1)
	}
	run, longest := 0, 0
	for _, n := range counts[1:] {
		if run++; n == 0 {
			run = 0
		}
		longest = max(longest, run)
	}
	most := slices.Max(counts[:])
	points := func(ok bool, value int) int {
		if ok {
			return value
		}
		return 0
	}
	switch c {
	case ThreeOfAKind:
		return points(most >= 3, sum)
	case FourOfAKind:
		return points(most >= 4, sum)
	case FullHouse:
		return points(slices.Contains(counts[:], 3) && slices.Contains(counts[:], 2), 25)
	case SmallStraight:
		return points(longest >= 4, 30)
	case LargeStraight:
		return points(longest >= 5, 40)
	case Yahtzee:
		return points(most == 5, yahtzeeValue)
	}
	return sum
}

// Replace corrects the move of box c, wherever it is. The later moves are
// checked again, because the extra Yahtzees depend on what came before them.
func (s Sheet) Replace(o Options, c Category, m Move) (Sheet, error) {
	i := slices.IndexFunc(s, func(m Move) bool { return m.Category == c })
	if i < 0 {
		return s, ErrNotAllowed
	}
	fixed, err := s[:i].Play(o, m)
	for _, later := range s[i+1:] {
		if err != nil {
			return s, err
		}
		fixed, err = fixed.Play(o, later)
	}
	if err != nil {
		return s, err
	}
	return fixed, nil
}

// Complete tells whether every box is used.
func (s Sheet) Complete() bool { return len(s) == len(upper)+len(lower) }

// Used lists the filled boxes, without their values.
func (s Sheet) Used() []Category {
	used := make([]Category, len(s))
	for i, m := range s {
		used[i] = m.Category
	}
	return used
}

func (s Sheet) Score(o Options) Score {
	var r Score
	extra := 0
	for _, m := range s {
		if slices.Contains(upper, m.Category) {
			r.Upper += m.Value
		} else {
			r.Lower += m.Value
		}
		if m.ExtraYahtzee != 0 {
			extra++
		}
	}
	if r.Upper >= upperBonusThreshold {
		r.UpperBonus = upperBonusValue
	}
	if first, _ := s.find(Yahtzee); o.YahtzeeBonus && first.Value == yahtzeeValue {
		r.YahtzeeBonus = extra * yahtzeeBonusValue
	}
	r.Total = r.Upper + r.UpperBonus + r.Lower + r.YahtzeeBonus
	r.Complete = s.Complete()
	return r
}

// impliedFace returns the face when only five equal dice give that value.
func impliedFace(c Category, value int) int {
	if i := slices.Index(upper, c); i >= 0 {
		if value == 5*(i+1) {
			return i + 1
		}
		return 0
	}
	if c == ThreeOfAKind || c == FourOfAKind || c == Chance {
		switch value {
		case 5:
			return 1
		case 30:
			return 6
		}
	}
	return 0
}

func baseValues(c Category) []int {
	if i := slices.Index(upper, c); i >= 0 {
		values := make([]int, 6)
		for n := range values {
			values[n] = n * (i + 1)
		}
		return values
	}
	switch c {
	case FullHouse:
		return []int{0, 25}
	case SmallStraight:
		return []int{0, 30}
	case LargeStraight:
		return []int{0, 40}
	case Yahtzee:
		return []int{0, yahtzeeValue}
	case ThreeOfAKind, FourOfAKind, Chance:
		var values []int
		if c != Chance {
			values = append(values, 0)
		}
		for v := 5; v <= 30; v++ {
			values = append(values, v)
		}
		return values
	}
	return nil
}
