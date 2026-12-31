package game

import (
	"encoding/json"
	"errors"
	"math/rand/v2"
	"slices"
	"strings"
	"testing"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

var (
	options  = rules.Options{YahtzeeBonus: true, Joker: true}
	everyone = func(string) bool { return true }
	boxes    = []rules.Category{rules.Ones, rules.Twos, rules.Threes, rules.Fours, rules.Fives, rules.Sixes,
		rules.ThreeOfAKind, rules.FourOfAKind, rules.FullHouse, rules.SmallStraight, rules.LargeStraight, rules.Yahtzee, rules.Chance}
)

func without(absent string) func(string) bool { return func(id string) bool { return id != absent } }

func do(t *testing.T, l *Lobby, by string, a Action) {
	t.Helper()
	if err := l.Apply(by, a, everyone); err != nil {
		t.Fatalf("%s by %s: %v", a.Type, by, err)
	}
}

func refused(t *testing.T, l *Lobby, by string, a Action, online func(string) bool, want Error) {
	t.Helper()
	if err := l.Apply(by, a, online); !errors.Is(err, want) {
		t.Errorf("%s by %s: got %v, want %v", a.Type, by, err, want)
	}
}

// started is a game of anna (host), bruno and carla, watched by dario.
func started(t *testing.T) *Lobby {
	t.Helper()
	l := New("ABC234", "anna", options, time.Now())
	for _, id := range []string{"anna", "bruno", "carla", "dario"} {
		if err := l.Join(id, id, 0, id == "dario"); err != nil {
			t.Fatal(err)
		}
	}
	do(t, l, "anna", Action{Type: "start"})
	return l
}

func score(l *Lobby, c rules.Category, value int) Action {
	return Action{Type: "move", Turn: l.Turn, Move: rules.Move{Category: c, Value: value}}
}

func owner(l *Lobby) string { return l.player(l.Current).Owner }

// playOut makes legal moves until the end, checking after each step.
func playOut(t *testing.T, l *Lobby, check func()) {
	t.Helper()
	for l.Phase == Playing {
		p := l.player(l.Current)
		var legal []rules.Move
		for _, c := range boxes {
			for _, v := range p.Sheet.Allowed(l.Options, c, 0) {
				legal = append(legal, rules.Move{Category: c, Value: v})
			}
		}
		do(t, l, p.Owner, Action{Type: "move", Turn: l.Turn, Move: legal[rand.IntN(len(legal))]})
		check()
	}
}

func TestGoldenAvatarIsUnique(t *testing.T) {
	l := New("ABC234", "anna", options, time.Now())
	_ = l.Join("anna", "Anna", GoldenAvatar, false)
	_ = l.Join("bruno", "Bruno", GoldenAvatar, false)
	if a, b := l.Players[0].Avatar, l.Players[1].Avatar; a != GoldenAvatar || b < 0 || b >= Avatars {
		t.Errorf("avatars: %d, %d", a, b)
	}
}

func TestJoin(t *testing.T) {
	l := New("ABC234", "anna", options, time.Now())
	for _, name := range []string{"", "   ", "\u200b", "123456789012345678901"} {
		if err := l.Join("x", name, 0, false); !errors.Is(err, ErrName) {
			t.Errorf("%q: got %v", name, err)
		}
	}
	_ = l.Join("anna", " Anna\n Maria ", 3, false)
	_ = l.Join("anna", "again", 3, false)
	_ = l.Join("bruno", "anna maria", 3, false)
	if len(l.Players) != 2 || l.Players[0].Name != "Anna Maria" || l.Players[1].Name != "anna maria 2" {
		t.Errorf("players: %+v", l.Players)
	}
	if l.Players[0].Avatar == l.Players[1].Avatar {
		t.Error("avatars must differ")
	}
	refused(t, l, "bruno", Action{Type: "start"}, everyone, ErrNotHost)
	refused(t, l, "stranger", Action{Type: "start"}, everyone, ErrNotMember)
	do(t, l, "bruno", Action{Type: "player.remove", Player: l.Players[1].ID})
	refused(t, l, "anna", Action{Type: "start"}, everyone, ErrNeedPlayers)
	for range 9 {
		do(t, l, "anna", Action{Type: "player.add", Name: "Ospite"})
	}
	if err := l.Join("late", "late", 0, false); !errors.Is(err, ErrFull) {
		t.Errorf("full lobby: got %v", err)
	}
	do(t, l, "anna", Action{Type: "start"})
	if err := l.Join("late", "late", 0, false); !errors.Is(err, ErrAlreadyStarted) {
		t.Errorf("started game: got %v", err)
	}
	if err := l.Join("late", "late", 0, true); err != nil {
		t.Errorf("spectator: got %v", err)
	}
}

func TestTurns(t *testing.T) {
	l := started(t)
	refused(t, l, "bruno", score(l, rules.Chance, 20), everyone, ErrNotAllowed)
	refused(t, l, "anna", score(l, rules.Fours, 13), everyone, ErrScore)
	first := score(l, rules.Chance, 20)
	do(t, l, "anna", first)
	refused(t, l, "anna", first, everyone, ErrStale) // sent twice
	do(t, l, "anna", Action{Type: "skip", Turn: l.Turn})
	if owner(l) != "carla" {
		t.Fatalf("after the skip: %s", owner(l))
	}
	playOut(t, l, func() {})
	for _, p := range l.Players {
		if !p.Sheet.Complete() {
			t.Errorf("%s did not catch up", p.Name)
		}
	}
	if l.Phase != Finished {
		t.Errorf("phase %s", l.Phase)
	}
	refused(t, l, "bruno", Action{Type: "reveal"}, everyone, ErrNotHost)
	do(t, l, "anna", Action{Type: "reveal"})
}

func TestContest(t *testing.T) {
	l := started(t)
	do(t, l, "anna", score(l, rules.Sixes, 30))
	version := l.Last.Version
	refused(t, l, "anna", Action{Type: "contest", Version: version}, everyone, ErrNotAllowed)
	do(t, l, "carla", Action{Type: "contest", Version: version})
	refused(t, l, "bruno", score(l, rules.Chance, 20), everyone, ErrContestOpen)
	refused(t, l, "bruno", Action{Type: "contest.confirm"}, everyone, ErrNotAllowed)
	do(t, l, "anna", Action{Type: "contest.confirm"})
	refused(t, l, "carla", Action{Type: "contest", Version: version}, everyone, ErrNotAllowed)
	do(t, l, "dario", Action{Type: "contest", Version: version})
	do(t, l, "anna", Action{Type: "correct", Version: version, Move: rules.Move{Category: rules.Sixes, Value: 24}})
	if got := l.Players[0].Sheet; len(got) != 1 || got[0].Value != 24 || owner(l) != "bruno" {
		t.Errorf("after the correction: %+v, turn of %s", got, owner(l))
	}
	refused(t, l, "carla", Action{Type: "contest", Version: version}, everyone, ErrStale)
	do(t, l, "carla", Action{Type: "contest", Version: l.Last.Version}) // a new version can be contested again
	do(t, l, "anna", Action{Type: "contest.confirm"})
	do(t, l, "bruno", score(l, rules.Chance, 20))
	refused(t, l, "anna", Action{Type: "correct", Version: l.Last.Version}, everyone, ErrStale)
	if len(l.Contests) != 3 {
		t.Errorf("contests: %+v", l.Contests)
	}
}

func TestFixOlderMove(t *testing.T) {
	l := started(t)
	anna := l.Players[0].ID
	do(t, l, "anna", score(l, rules.Sixes, 30))
	do(t, l, "bruno", score(l, rules.Chance, 20))
	fix := func(value int) Action {
		return Action{Type: "fix", Player: anna, Box: rules.Sixes, Move: rules.Move{Category: rules.Sixes, Value: value}}
	}
	turn := l.Turn
	refused(t, l, "bruno", fix(24), everyone, ErrNotAllowed)
	refused(t, l, "anna", fix(25), everyone, ErrScore)
	do(t, l, "anna", fix(24))
	if l.Turn != turn || l.Players[0].Sheet[0].Value != 24 || l.Last.Player != anna || l.Last.Before.Value != 30 {
		t.Errorf("after the fix: turn %d, %+v, last %+v", l.Turn, l.Players[0].Sheet, l.Last)
	}
	do(t, l, "bruno", Action{Type: "contest", Version: l.Last.Version})
	refused(t, l, "anna", fix(18), everyone, ErrContestOpen)
	do(t, l, "anna", Action{Type: "correct", Version: l.Last.Version, Move: rules.Move{Category: rules.Sixes, Value: 18}})
	if l.Players[0].Sheet[0].Value != 18 || l.Contest != nil {
		t.Errorf("after the correction: %+v, contest %+v", l.Players[0].Sheet, l.Contest)
	}
}

func TestAbsentPlayer(t *testing.T) {
	l := started(t)
	do(t, l, "anna", score(l, rules.Chance, 20))
	refused(t, l, "anna", score(l, rules.Chance, 21), everyone, ErrNotAllowed)
	refused(t, l, "carla", score(l, rules.Chance, 21), without("bruno"), ErrNotAllowed)
	if l.View("anna", everyone).StandInUsed != nil || l.View("carla", without("bruno")).StandInUsed != nil {
		t.Error("only the host, and only for an absent player")
	}
	if l.View("anna", without("bruno")).StandInUsed == nil {
		t.Error("the host must see the open boxes")
	}
	if err := l.Apply("anna", score(l, rules.Chance, 21), without("bruno")); err != nil {
		t.Fatal(err)
	}
	if v := l.View("anna", everyone).Last; !v.StandIn || !v.CanCorrect || v.Used == nil {
		t.Errorf("stand-in move: %+v", v)
	}
	do(t, l, "anna", Action{Type: "player.remove", Player: l.Players[2].ID})
	if owner(l) != "anna" {
		t.Errorf("turn of %s", owner(l))
	}
	do(t, l, "bruno", Action{Type: "leave"})
	refused(t, l, "anna", Action{Type: "player.remove", Player: l.Players[0].ID}, everyone, ErrNotAllowed)
	refused(t, l, "anna", Action{Type: "skip", Turn: l.Turn}, everyone, ErrNotAllowed)
}

// Plays whole games and checks that nobody receives the scores of the others.
func TestSecrecy(t *testing.T) {
	for range 30 {
		l := started(t)
		check := func() {
			for _, viewer := range []string{"anna", "bruno", "carla", "dario"} {
				for _, absent := range []string{"", "anna", "bruno", "carla"} {
					checkView(t, l, viewer, without(absent))
				}
			}
		}
		check()
		playOut(t, l, check)
		do(t, l, "anna", Action{Type: "reveal"})
		for _, p := range l.View("dario", everyone).Players {
			if p.Sheet == nil || len(*p.Sheet) != len(boxes) {
				t.Fatal("after the reveal everyone sees every sheet")
			}
		}
	}
}

func checkView(t *testing.T, l *Lobby, viewer string, online func(string) bool) {
	t.Helper()
	data, err := json.Marshal(l.View(viewer, online))
	if err != nil {
		t.Fatal(err)
	}
	var v map[string]any
	_ = json.Unmarshal(data, &v)
	allowed := []string{"type", "code", "phase", "options", "host", "players", "spectators", "current", "turn", "round", "last", "contest", "standInUsed"}
	for key := range v {
		if !slices.Contains(allowed, key) {
			t.Fatalf("unexpected field %q before the reveal", key)
		}
	}
	for i, raw := range v["players"].([]any) {
		p := raw.(map[string]any)
		_, shown := p["sheet"]
		if mine := l.Players[i].Owner == viewer; shown != mine {
			t.Fatalf("%s sees the sheet of %v: %v", viewer, p["name"], shown)
		}
		for key := range p {
			if !slices.Contains([]string{"id", "name", "avatar", "mine", "host", "online", "removed", "crown", "sheet"}, key) {
				t.Fatalf("unexpected player field %q", key)
			}
		}
	}
	if used, ok := v["standInUsed"]; ok && slices.ContainsFunc(used.([]any), func(u any) bool { _, name := u.(string); return !name }) {
		t.Fatal("standInUsed must only hold box names")
	}
}

func TestClaimForgetFollow(t *testing.T) {
	l := started(t)
	if !l.Claim("u1", "anna", true) || l.Claim("u1", "bruno", true) || l.Claim("u2", "anna", true) {
		t.Error("one account for a device, one player for an account")
	}
	if p := l.PlayerOf("u1", ""); p == nil || p.Name != "anna" || !p.Crown {
		t.Errorf("player of the account: %+v", p)
	}
	next := New("NEXT22", "anna", l.Options, time.Now())
	if err := next.Follow(l, "anna"); err != nil || next.PlayerOf("u1", "") == nil || !next.PlayerOf("u1", "").Crown || !next.IsMember("anna") {
		t.Errorf("follow: %v %+v", err, next)
	}
	if err := next.Follow(l, "nobody"); !errors.Is(err, ErrNotMember) {
		t.Errorf("a stranger followed: %v", err)
	}
	l.Forget("u1")
	data, _ := json.Marshal(l)
	if l.PlayerOf("", "anna") == nil || l.PlayerOf("", "anna").Name != "" || strings.Contains(string(data), "u1") || strings.Contains(string(data), "crown") {
		t.Errorf("still there: %s", data)
	}
}

func TestContestLimit(t *testing.T) {
	limit := func(n int) *Lobby {
		l := New("ABC234", "anna", options, time.Now())
		l.Options.MaxContests = &n
		_ = l.Join("anna", "Anna", 0, false)
		_ = l.Join("bruno", "Bruno", 0, false)
		do(t, l, "bruno", Action{Type: "player.add", Name: "Carla"}) // two players on one phone
		_ = l.Join("dario", "Dario", 0, true)
		do(t, l, "anna", Action{Type: "start"})
		do(t, l, "anna", score(l, rules.Sixes, 30))
		return l
	}
	contest := func(l *Lobby, by string) {
		t.Helper()
		do(t, l, by, Action{Type: "contest", Version: l.Last.Version})
		do(t, l, "anna", Action{Type: "contest.confirm"})
	}
	// A correction makes a version that could be contested again.
	again := func(l *Lobby, value int) {
		t.Helper()
		do(t, l, "anna", Action{Type: "correct", Version: l.Last.Version, Move: rules.Move{Category: rules.Sixes, Value: value}})
	}

	none := limit(0)
	refused(t, none, "bruno", Action{Type: "contest", Version: none.Last.Version}, everyone, ErrNotAllowed)
	if last := none.View("bruno", everyone).Last; last == nil || last.CanContest {
		t.Errorf("the move must be shown without a contest: %+v", last)
	}

	one := limit(1)
	contest(one, "dario")
	contest(one, "bruno")
	again(one, 24)
	refused(t, one, "dario", Action{Type: "contest", Version: one.Last.Version}, everyone, ErrNotAllowed)
	do(t, one, "dario", Action{Type: "leave"})
	_ = one.Join("dario", "Dario", 0, true)
	refused(t, one, "dario", Action{Type: "contest", Version: one.Last.Version}, everyone, ErrNotAllowed)
	if left := one.View("bruno", everyone).Last.ContestsLeft; left == nil || *left != 1 {
		t.Errorf("two players on a phone have two contests: %v", left)
	}
	contest(one, "bruno")
	again(one, 18)
	refused(t, one, "bruno", Action{Type: "contest", Version: one.Last.Version}, everyone, ErrNotAllowed)
}

func TestCreatorOfOlderLobbies(t *testing.T) {
	l := &Lobby{Host: "anna"} // saved before the creator was
	l.Promote("bruno")
	l.Promote("carla")
	if l.Creator != "anna" || l.Host != "carla" {
		t.Errorf("creator %q, host %q", l.Creator, l.Host)
	}
}

func TestStreak(t *testing.T) {
	day := 0
	// Totals of u1 and of the others, a negative one for who has left.
	played := func(totals ...int) *Lobby {
		day++
		l := &Lobby{Phase: Revealed, Ended: time.Unix(int64(day)*86400, 0)}
		for i, total := range totals {
			p := Player{ID: string(rune('a' + i)), Removed: total < 0, Sheet: rules.Sheet{{Category: rules.Chance, Value: max(total, 0)}}}
			if i == 0 {
				p.User = "u1"
			}
			l.Players = append(l.Players, p)
		}
		return l
	}
	lost, won, tied, alone := played(10, 20), played(20, 10), played(15, 15), played(9, -1)
	for _, c := range []struct {
		games []*Lobby
		want  int
	}{
		{nil, 0},
		{[]*Lobby{lost, won}, 1},
		{[]*Lobby{alone, tied, lost, won}, 2}, // in any order, without the game nobody else finished
		{[]*Lobby{won, tied, played(5, 6)}, 0},
	} {
		if got := Streak(c.games, "u1", time.Time{}); got != c.want {
			t.Errorf("streak %d, want %d", got, c.want)
		}
	}

	if got := Streak([]*Lobby{won, tied}, "u1", won.Ended); got != 1 {
		t.Errorf("only what was won after abandoning a game counts, not %d", got)
	}

	l := played(20, 10)
	l.Phase, l.Host, l.Players[1].User, l.Members = Finished, "anna", "u2", []Member{{ID: "anna"}}
	if !l.SetStreak("u1", 2) || l.SetStreak("u1", 2) || !l.SetStreak("u2", 4) || l.SetStreak("", 3) {
		t.Error("the streak must change once, and never for a guest")
	}
	if err := l.Apply("anna", Action{Type: "reveal"}, func(string) bool { return true }); err != nil {
		t.Fatal(err)
	}
	if l.Players[0].Streak != 3 || l.Players[1].Streak != 0 || l.SetStreak("u1", 1) {
		t.Errorf("after the reveal: %+v", l.Players)
	}
}

func TestQuits(t *testing.T) {
	l := &Lobby{Phase: Playing, Players: []Player{{Owner: "anna", User: "u1"}, {Owner: "anna"}, {Owner: "bruno"}}}
	for _, c := range []struct {
		phase   Phase
		member  string
		removed bool // the other player has already left
		want    string
	}{
		{Waiting, "anna", false, ""},
		{Playing, "anna", false, "u1"},
		{Finished, "anna", false, "u1"},
		{Revealed, "anna", false, ""},
		{Playing, "bruno", false, ""}, // a guest
		{Playing, "anna", true, ""},
	} {
		l.Phase, l.Players[2].Removed = c.phase, c.removed
		if got := l.Quits(c.member); got != c.want {
			t.Errorf("%+v: %q", c, got)
		}
	}
}

func TestWhoAbandonsStaysInTheRanking(t *testing.T) {
	l := started(t)
	do(t, l, "anna", score(l, rules.Chance, 20))
	do(t, l, "bruno", Action{Type: "leave"}) // a guest
	do(t, l, "anna", Action{Type: "player.remove", Player: l.Players[2].ID})
	if p := l.View("anna", everyone).Players[1]; !p.Removed || !p.Quit || p.Sheet != nil {
		t.Errorf("before the reveal: %+v", p)
	}
	playOut(t, l, func() {})
	do(t, l, "anna", Action{Type: "reveal"})
	quitter, removed := l.View("anna", everyone).Players[1], l.View("anna", everyone).Players[2]
	if quitter.Sheet == nil || removed.Quit {
		t.Errorf("after the reveal: %+v, %+v", quitter, removed)
	}
}
