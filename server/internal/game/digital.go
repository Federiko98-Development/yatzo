package game

import (
	"crypto/rand"
	"math/big"
	"slices"
)

const (
	dice  = 5
	rolls = 3
)

// looks of the dice, as the app calls them. Older apps know only these.
var looks = []string{"Classic", "Rainbow", "TwoTone", "Night", "Gold"}

// wonLooks need a prize, which only the server gives.
var wonLooks = map[string]int{"Carbon": Carbon, "Crystal": Crystal, "Electric": Electric, "Lava": Lava, "Galaxy": Galaxy}

// Roll is the state of the dice during a turn.
type Roll struct {
	Number int   `json:"number"` // from 1 to 3
	Dice   []int `json:"dice"`
	Held   []int `json:"held"` // positions of the dice to keep
}

// Proposal of a digital game: it starts when every device with a player accepts.
type Proposal struct {
	By       string   `json:"by"`
	Accepted []string `json:"accepted"`
}

// owners are the devices with a player.
func (l *Lobby) owners() []string {
	var ids []string
	for _, p := range l.Players {
		if !p.Removed && !slices.Contains(ids, p.Owner) {
			ids = append(ids, p.Owner)
		}
	}
	return ids
}

// digitalReady tells whether everyone has found the dice. Who has not must
// never hear about them, so nobody is told who is missing.
func (l *Lobby) digitalReady() bool {
	return l.Phase == Waiting && len(l.Players) >= MinPlayers &&
		!slices.ContainsFunc(l.owners(), func(id string) bool { return l.member(id).Dice == "" })
}

func (l *Lobby) diceFound(by, look string) error {
	m := l.member(by)
	if prize, won := wonLooks[look]; won && m.Prizes&prize == 0 {
		look = looks[0] // the dice have been found anyway
	} else if !won && !slices.Contains(looks, look) {
		return ErrNotAllowed
	}
	m.Dice = look
	return nil
}

func (l *Lobby) propose(by string) error {
	if l.Phase != Waiting {
		return ErrAlreadyStarted
	}
	if l.Proposal != nil {
		return ErrStale
	}
	if !l.owns(by) || !l.digitalReady() {
		return ErrNotAllowed
	}
	l.Proposal = &Proposal{By: by}
	return l.accept(by)
}

func (l *Lobby) accept(by string) error {
	if l.Phase != Waiting || l.Proposal == nil {
		return ErrStale
	}
	if !l.owns(by) {
		return ErrNotAllowed
	}
	if !slices.Contains(l.Proposal.Accepted, by) {
		l.Proposal.Accepted = append(l.Proposal.Accepted, by)
	}
	if len(l.undecided()) > 0 {
		return nil
	}
	l.Digital = true
	return l.start()
}

// refuse is also how who has proposed changes their mind.
func (l *Lobby) refuse(by string) error {
	if l.Phase != Waiting || l.Proposal == nil {
		return ErrStale
	}
	if !l.owns(by) {
		return ErrNotAllowed
	}
	l.Proposal = nil
	return nil
}

func (l *Lobby) undecided() []string {
	return slices.DeleteFunc(l.owners(), func(id string) bool { return slices.Contains(l.Proposal.Accepted, id) })
}

// rolling is the player whose dice a member may touch now.
func (l *Lobby) rolling(by string, turn int) (*Player, error) {
	if !l.Digital || l.Phase != Playing || turn != l.Turn {
		return nil, ErrStale
	}
	p := l.player(l.Current)
	if p.Owner != by { // not even the host: nobody rolls for someone else
		return nil, ErrNotAllowed
	}
	return p, nil
}

func (l *Lobby) hold(by string, a Action) error {
	p, err := l.rolling(by, a.Turn)
	if err != nil {
		return err
	}
	if p.Roll == nil || p.Roll.Number == rolls {
		return ErrStale
	}
	return p.Roll.hold(a.Held)
}

func (r *Roll) hold(held []int) error {
	seen := [dice]bool{}
	for _, i := range held {
		if i < 0 || i >= dice || seen[i] {
			return ErrNotAllowed
		}
		seen[i] = true
	}
	r.Held = append([]int{}, held...)
	return nil
}

func (l *Lobby) roll(by string, a Action) error {
	p, err := l.rolling(by, a.Turn)
	if err != nil {
		return err
	}
	if p.Roll == nil {
		p.Roll = &Roll{Dice: make([]int, dice), Held: []int{}}
	} else if p.Roll.Number == rolls {
		return ErrStale
	} else if err := p.Roll.hold(a.Held); err != nil {
		return err
	}
	if len(p.Roll.Held) == dice {
		return ErrNotAllowed
	}
	for i := range p.Roll.Dice {
		if !slices.Contains(p.Roll.Held, i) {
			face, err := rand.Int(rand.Reader, big.NewInt(6)) // nobody can guess the next roll
			if err != nil {
				return err
			}
			p.Roll.Dice[i] = int(face.Int64()) + 1
		}
	}
	p.Roll.Number++
	if p.Roll.Number == rolls {
		p.Roll.Held = []int{}
	}
	return nil
}

// scoreRoll writes the dice in the chosen box. Only the box comes from the
// player: the points come from the dice.
func (l *Lobby) scoreRoll(by string, a Action) error {
	p, err := l.rolling(by, a.Turn)
	if err != nil {
		return err
	}
	if p.Roll == nil {
		return ErrStale
	}
	move, ok := p.Sheet.MoveFor(l.Options, a.Move.Category, p.Roll.Dice)
	if !ok {
		return ErrScore
	}
	sheet, err := p.Sheet.Play(l.Options, move)
	if err != nil {
		return ErrScore
	}
	if !slices.ContainsFunc(p.Roll.Dice, func(d int) bool { return d != p.Roll.Dice[0] }) {
		p.Yahtzees++
	}
	p.Sheet, p.Roll = sheet, nil
	l.announce(by, p.ID, sheet[len(sheet)-1], nil)
	l.advance(l.index(p.ID))
	return nil
}

// TableView is what everyone sees of the dice of the current turn.
type TableView struct {
	Number int    `json:"number"` // 0 before the first roll
	Dice   []int  `json:"dice"`
	Held   []int  `json:"held"`
	Look   string `json:"look"` // one that every app knows
	Skin   string `json:"skin"` // the real one
}

type ProposalView struct {
	By       string   `json:"by"`
	Mine     bool     `json:"mine"`
	Accepted bool     `json:"accepted"` // by the receiver
	Missing  []string `json:"missing"`  // who has still to answer
}

func (l *Lobby) viewDigital(v *View, to string) {
	v.Digital = l.Digital
	if m := l.member(to); m != nil && m.Dice != "" && l.owns(to) {
		v.DigitalReady = l.digitalReady()
		if l.Proposal != nil {
			pv := &ProposalView{
				By: l.memberName(l.Proposal.By), Mine: l.Proposal.By == to,
				Accepted: slices.Contains(l.Proposal.Accepted, to), Missing: []string{},
			}
			for _, id := range l.undecided() {
				pv.Missing = append(pv.Missing, l.memberName(id))
			}
			v.Proposal = pv
		}
	}
	if p := l.player(l.Current); l.Digital && l.Phase == Playing && p != nil {
		v.Table = &TableView{Dice: []int{}, Held: []int{}, Look: looks[0], Skin: looks[0]}
		if owner := l.member(p.Owner); owner != nil && owner.Dice != "" {
			v.Table.Skin = owner.Dice
			if slices.Contains(looks, owner.Dice) {
				v.Table.Look = owner.Dice
			}
		}
		if p.Roll != nil {
			v.Table.Number, v.Table.Dice, v.Table.Held = p.Roll.Number, p.Roll.Dice, p.Roll.Held
		}
	}
}
