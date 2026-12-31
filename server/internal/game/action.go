package game

import (
	"math/rand/v2"
	"slices"
	"strconv"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// Action is a request of a member. Each type uses only some of the fields.
type Action struct {
	Type    string         `json:"type"`
	Player  string         `json:"player"`
	Players []string       `json:"players"`
	Name    string         `json:"name"`
	Avatar  int            `json:"avatar"`
	Options *rules.Options `json:"options"`
	Turn    int            `json:"turn"`
	Version int            `json:"version"`
	Box     rules.Category `json:"box"` // the one to fix
	Move    rules.Move     `json:"move"`
	Held    []int          `json:"held"` // positions of the dice to keep
	Dice    string         `json:"dice"` // their look
}

// Apply checks an action and changes the lobby. After an error the lobby may
// be half changed: apply actions to a copy. online tells who is connected.
func (l *Lobby) Apply(by string, a Action, online func(member string) bool) error {
	if l.member(by) == nil {
		return ErrNotMember
	}
	host := by == l.Host
	switch a.Type {
	case "player.add":
		if l.Phase != Waiting {
			return ErrAlreadyStarted
		}
		name, err := CleanName(a.Name)
		if err != nil {
			return err
		}
		if !MayWear(a.Avatar, l.member(by).Prizes|FoundInApp) {
			a.Avatar = 0
		}
		return l.addPlayer(by, name, a.Avatar)
	case "player.remove":
		p := l.player(a.Player)
		if p == nil || p.Removed {
			return ErrStale
		}
		if !host && p.Owner != by {
			return ErrNotAllowed
		}
		return l.removePlayer(p.ID)
	case "leave":
		return l.leave(by)
	case "dice.found":
		return l.diceFound(by, a.Dice)
	case "digital.propose":
		return l.propose(by)
	case "digital.accept":
		return l.accept(by)
	case "digital.refuse":
		return l.refuse(by)
	case "hold":
		return l.hold(by, a)
	case "roll":
		return l.roll(by, a)
	case "move":
		if l.Digital {
			return l.scoreRoll(by, a)
		}
		return l.move(by, a, online)
	case "correct":
		return l.correct(by, a)
	case "fix":
		return l.fix(by, a)
	case "contest":
		return l.contest(by, a)
	case "contest.confirm":
		return l.confirm(by)
	}

	if !host {
		return ErrNotHost
	}
	switch a.Type {
	case "options.set":
		if l.Phase != Waiting {
			return ErrAlreadyStarted
		}
		if a.Options == nil {
			return ErrNotAllowed
		}
		l.Options = *a.Options
		return nil
	case "order.set":
		return l.reorder(a.Players)
	case "order.shuffle":
		if l.Phase != Waiting {
			return ErrAlreadyStarted
		}
		rand.Shuffle(len(l.Players), func(i, j int) { l.Players[i], l.Players[j] = l.Players[j], l.Players[i] })
		return nil
	case "start":
		if l.Phase != Waiting {
			return ErrAlreadyStarted
		}
		return l.start()
	case "skip":
		return l.skip(a.Turn)
	case "reveal":
		if l.Phase != Finished {
			return ErrStale
		}
		if l.Contest != nil {
			return ErrContestOpen
		}
		l.Phase = Revealed
		l.Ended = time.Now()
		l.Last = nil
		l.countStreaks()
		return nil
	}
	return ErrUnknownAction
}

func (l *Lobby) start() error {
	if len(l.Players) < MinPlayers {
		return ErrNeedPlayers
	}
	l.Phase = Playing
	l.Turn = 1
	l.Current = l.Players[0].ID
	l.Proposal = nil
	return nil
}

func (l *Lobby) move(by string, a Action, online func(string) bool) error {
	if l.Phase != Playing || a.Turn != l.Turn {
		return ErrStale
	}
	if l.Contest != nil {
		return ErrContestOpen
	}
	i := l.index(l.Current)
	p := &l.Players[i]
	if by != p.Owner && (by != l.Host || online(p.Owner)) {
		return ErrNotAllowed
	}
	sheet, err := p.Sheet.Play(l.Options, a.Move)
	if err != nil {
		return ErrScore
	}
	p.Sheet = sheet
	l.announce(by, p.ID, sheet[len(sheet)-1], nil)
	l.advance(i)
	return nil
}

// correct replaces the last move. It also closes an open contest.
func (l *Lobby) correct(by string, a Action) error {
	if !l.canCorrect(by) || a.Version != l.Last.Version {
		return ErrStale
	}
	before := l.Last.Before
	after, err := l.replace(l.player(l.Last.Player), l.Last.Move.Category, a.Move)
	if err != nil {
		return err
	}
	if after == l.Last.Move {
		if l.Contest == nil {
			return nil
		}
		return l.confirm(by)
	}
	if l.Contest != nil {
		l.closeContest(&after)
	}
	l.announce(by, l.Last.Player, after, before)
	return nil
}

// fix corrects any box of an own player. The others see it like a new move,
// so they can contest it.
func (l *Lobby) fix(by string, a Action) error {
	if l.Digital || l.Phase != Playing && l.Phase != Finished {
		return ErrStale
	}
	if l.Contest != nil {
		return ErrContestOpen
	}
	p := l.player(a.Player)
	if p == nil || p.Removed || p.Owner != by {
		return ErrNotAllowed
	}
	i := slices.IndexFunc(p.Sheet, func(m rules.Move) bool { return m.Category == a.Box })
	if i < 0 {
		return ErrStale
	}
	before := p.Sheet[i]
	after, err := l.replace(p, a.Box, a.Move)
	if err != nil || after == before {
		return err
	}
	l.announce(by, p.ID, after, &before)
	return nil
}

func (l *Lobby) replace(p *Player, box rules.Category, m rules.Move) (rules.Move, error) {
	sheet, err := p.Sheet.Replace(l.Options, box, m)
	if err != nil {
		return rules.Move{}, ErrScore
	}
	p.Sheet = sheet
	i := slices.IndexFunc(sheet, func(other rules.Move) bool { return other.Category == m.Category })
	return sheet[i], nil
}

func (l *Lobby) announce(by, player string, move rules.Move, before *rules.Move) {
	l.Version++
	l.Last = &LastMove{Player: player, By: by, Move: move, Version: l.Version, Before: before}
}

func (l *Lobby) contest(by string, a Action) error {
	if l.Last == nil || a.Version != l.Last.Version {
		return ErrStale
	}
	if l.Contest != nil {
		return ErrContestOpen
	}
	if !l.canContest(by) {
		return ErrNotAllowed
	}
	l.Last.ContestedBy = append(l.Last.ContestedBy, by)
	l.Contest = &Contest{By: by}
	if l.ContestsBy == nil {
		l.ContestsBy = map[string]int{}
	}
	l.ContestsBy[by]++
	return nil
}

func (l *Lobby) confirm(by string) error {
	if l.Contest == nil {
		return ErrStale
	}
	if !l.canAnswer(by) {
		return ErrNotAllowed
	}
	l.closeContest(nil)
	return nil
}

func (l *Lobby) closeContest(after *rules.Move) {
	l.Contests = append(l.Contests, ContestRecord{
		By: l.memberName(l.Contest.By), Player: l.Last.Player, Before: l.Last.Move, After: after,
	})
	l.Contest = nil
}

func (l *Lobby) canCorrect(by string) bool {
	return l.Last != nil && !l.Digital && (l.Phase == Playing || l.Phase == Finished) &&
		(by == l.Last.By || by == l.player(l.Last.Player).Owner)
}

// canAnswer includes the host, in case the scorer is away.
func (l *Lobby) canAnswer(by string) bool { return l.canCorrect(by) || by == l.Host }

func (l *Lobby) canContest(by string) bool {
	if left := l.contestsLeft(by); left != nil && *left == 0 {
		return false
	}
	return l.Last != nil && !l.Digital && l.Contest == nil && !l.canCorrect(by) && !slices.Contains(l.Last.ContestedBy, by)
}

// contestsLeft is nil without a limit. A device has the contests of all its
// players; who only watches counts as one.
func (l *Lobby) contestsLeft(by string) *int {
	if l.Options.MaxContests == nil {
		return nil
	}
	players := 0
	for _, p := range l.Players {
		if p.Owner == by {
			players++
		}
	}
	left := max(0, *l.Options.MaxContests*max(1, players)-l.ContestsBy[by])
	return &left
}

func (l *Lobby) skip(turn int) error {
	if l.Phase != Playing || turn != l.Turn {
		return ErrStale
	}
	if l.Contest != nil {
		return ErrContestOpen
	}
	current := l.Current
	l.advance(l.index(current))
	if l.Current == current {
		return ErrNotAllowed // nobody else has boxes to fill
	}
	return nil
}

func (l *Lobby) reorder(ids []string) error {
	if l.Phase != Waiting {
		return ErrAlreadyStarted
	}
	if len(ids) != len(l.Players) {
		return ErrStale
	}
	ordered := make([]Player, 0, len(ids))
	for _, id := range ids {
		p := l.player(id)
		if p == nil || slices.ContainsFunc(ordered, func(o Player) bool { return o.ID == id }) {
			return ErrStale
		}
		ordered = append(ordered, *p)
	}
	l.Players = ordered
	return nil
}

func (l *Lobby) removePlayer(id string) error {
	i := l.index(id)
	switch l.Phase {
	case Waiting:
		l.Players = slices.Delete(l.Players, i, i+1)
		l.Proposal = nil
		return nil
	case Revealed:
		return ErrNotAllowed
	}
	if l.active() == 1 {
		return ErrNotAllowed
	}
	l.Players[i].Removed = true
	if l.Last != nil && l.Last.Player == id {
		l.Last, l.Contest = nil, nil
	}
	if l.Current == id {
		l.advance(i)
	}
	return nil
}

// leave takes a member out with all its players. In a finished game the
// players stay, so the ranking does not change.
func (l *Lobby) leave(id string) error {
	if l.abandons(id) {
		for i := range l.Players {
			if p := &l.Players[i]; p.Owner == id && !p.Removed {
				p.Quit = true
			}
		}
	}
	if l.Phase != Revealed {
		for _, p := range slices.Clone(l.Players) {
			if p.Owner == id && !p.Removed {
				if err := l.removePlayer(p.ID); err != nil {
					return err
				}
			}
		}
	}
	if l.Contest != nil && l.Contest.By == id {
		l.closeContest(nil)
	}
	l.Members = slices.DeleteFunc(l.Members, func(m Member) bool { return m.ID == id })
	return nil
}

func (l *Lobby) memberName(id string) string {
	for _, p := range l.Players {
		if p.Owner == id {
			return p.Name
		}
	}
	if m := l.member(id); m != nil {
		return m.Name
	}
	return ""
}

func itoa(n int) string { return strconv.Itoa(n) }
