package game

import (
	"slices"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

// View is what one member may see. Sheets of the others are left out until the
// reveal: this is the only place that decides what leaves the server.
type View struct {
	Type       string        `json:"type"` // always "snapshot"
	Code       string        `json:"code"`
	Phase      Phase         `json:"phase"`
	Options    rules.Options `json:"options"`
	Host       bool          `json:"host"` // the receiver is the host
	Players    []PlayerView  `json:"players"`
	Spectators []string      `json:"spectators"`
	Current    string        `json:"current,omitempty"`
	Turn       int           `json:"turn"`
	Round      int           `json:"round"`
	Last       *LastView     `json:"last,omitempty"`
	Contest    *ContestView  `json:"contest,omitempty"`
	// Used boxes, without values, of the absent player the host may score for.
	StandInUsed *[]rules.Category `json:"standInUsed,omitempty"`
	Contests    []ContestRecord   `json:"contests,omitempty"`
	Next        string            `json:"next,omitempty"` // code of the rematch
	Digital     bool              `json:"digital,omitempty"`
	// Everyone has found the dice: only who has them too can know.
	DigitalReady bool          `json:"digitalReady,omitempty"`
	Proposal     *ProposalView `json:"proposal,omitempty"`
	Table        *TableView    `json:"table,omitempty"`
	Medals       []NewMedal    `json:"medals,omitempty"` // won with this game
}

type PlayerView struct {
	ID      string       `json:"id"`
	Name    string       `json:"name"`
	Avatar  int          `json:"avatar"`
	Mine    bool         `json:"mine"`
	Host    bool         `json:"host"`
	Online  bool         `json:"online"`
	Removed bool         `json:"removed"`
	Quit    bool         `json:"quit,omitempty"` // removed for having abandoned the game
	Crown   bool         `json:"crown,omitempty"`
	Streak  int          `json:"streak,omitempty"`
	Card    bool         `json:"card,omitempty"` // has an account, whose card can be opened
	Sheet   *rules.Sheet `json:"sheet,omitempty"`
}

type LastView struct {
	Player  string     `json:"player"`
	Move    rules.Move `json:"move"`
	Version int        `json:"version"`
	// The corrected move, when it is not a new one.
	Before     *rules.Move `json:"before,omitempty"`
	StandIn    bool        `json:"standIn"` // entered by the host for an absent player
	CanContest bool        `json:"canContest"`
	// How many more moves the receiver may contest, when there is a limit.
	ContestsLeft *int `json:"contestsLeft,omitempty"`
	CanCorrect   bool `json:"canCorrect"`
	// The other used boxes, for a host correcting an absent player.
	Used *[]rules.Category `json:"used,omitempty"`
}

type ContestView struct {
	By        string `json:"by"`
	CanAnswer bool   `json:"canAnswer"`
}

func (l *Lobby) View(to string, online func(member string) bool) View {
	v := View{
		Type: "snapshot", Code: l.Code, Phase: l.Phase, Options: l.Options, Host: to == l.Host,
		Players: []PlayerView{}, Spectators: []string{}, Current: l.Current, Turn: l.Turn,
	}
	for _, p := range l.Players {
		pv := PlayerView{
			ID: p.ID, Name: p.Name, Avatar: p.Avatar, Mine: p.Owner == to,
			Host: p.Owner == l.Host, Online: online(p.Owner), Removed: p.Removed, Quit: p.Quit, Crown: p.Crown, Streak: p.Streak, Card: p.User != "",
		}
		if (pv.Mine && !p.Removed) || l.Phase == Revealed {
			sheet := append(rules.Sheet{}, p.Sheet...)
			pv.Sheet = &sheet
		}
		v.Players = append(v.Players, pv)
	}
	for _, m := range l.Members {
		if !l.owns(m.ID) && online(m.ID) {
			v.Spectators = append(v.Spectators, m.Name)
		}
	}
	if current := l.player(l.Current); current != nil {
		v.Round = len(current.Sheet) + 1
		if v.Host && !l.Digital && current.Owner != to && !online(current.Owner) {
			used := current.Sheet.Used()
			v.StandInUsed = &used
		}
	}
	if l.Last != nil {
		scorer := l.player(l.Last.Player)
		v.Last = &LastView{
			Player: l.Last.Player, Move: l.Last.Move, Version: l.Last.Version, Before: l.Last.Before, StandIn: l.Last.By != scorer.Owner,
			CanContest: l.canContest(to), ContestsLeft: l.contestsLeft(to), CanCorrect: l.canCorrect(to),
		}
		if v.Last.CanCorrect && scorer.Owner != to {
			used := slices.DeleteFunc(scorer.Sheet.Used(), func(c rules.Category) bool { return c == l.Last.Move.Category })
			v.Last.Used = &used
		}
	}
	if l.Contest != nil {
		v.Contest = &ContestView{By: l.memberName(l.Contest.By), CanAnswer: l.canAnswer(to)}
	}
	if l.Phase == Revealed {
		v.Contests, v.Next, v.Medals = l.Contests, l.Next, l.Medals
	}
	l.viewDigital(&v, to)
	return v
}

// Preview is public: anyone with the code sees it before joining.
type Preview struct {
	Code    string   `json:"code"`
	Phase   Phase    `json:"phase"`
	Players []string `json:"players"`
	Full    bool     `json:"full"`
	Member  bool     `json:"member"` // the caller is already in
}

func (l *Lobby) Preview(id string) Preview {
	p := Preview{Code: l.Code, Phase: l.Phase, Players: []string{}, Member: l.member(id) != nil, Full: len(l.Players) >= MaxPlayers}
	for _, player := range l.Players {
		if !player.Removed {
			p.Players = append(p.Players, player.Name)
		}
	}
	return p
}
