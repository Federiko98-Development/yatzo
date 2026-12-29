// Package game holds the state of a lobby and the rules to change it. It knows
// nothing about the network or the database.
package game

import (
	"slices"
	"strings"
	"time"
	"unicode"

	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

const (
	MaxPlayers = 10
	MinPlayers = 2
	Avatars    = 10

	// GoldenAvatar is a secret of the app: given only to who asks for it.
	GoldenAvatar = 10
	maxMembers   = 40
	maxName      = 20
)

// Error is a refusal with a stable code: the app turns it into a message.
type Error string

func (e Error) Error() string { return string(e) }

const (
	ErrNotMember      Error = "not_member"
	ErrNotHost        Error = "not_host"
	ErrNotAllowed     Error = "not_allowed"
	ErrName           Error = "invalid_name"
	ErrFull           Error = "full"
	ErrAlreadyStarted Error = "already_started"
	ErrNeedPlayers    Error = "need_players"
	ErrStale          Error = "stale" // the game has moved on since the player tapped
	ErrContestOpen    Error = "contest_open"
	ErrScore          Error = "invalid_score"
	ErrUnknownAction  Error = "unknown_action"
)

type Phase string

const (
	Waiting  Phase = "waiting"
	Playing  Phase = "playing"
	Finished Phase = "finished" // every box is used, the ranking is still secret
	Revealed Phase = "revealed"
)

// Member is a device in the lobby. ID comes from its secret token and never
// leaves the server. A member without players is a spectator.
type Member struct {
	ID   string `json:"id"`
	Name string `json:"name"`
	// The look of the dice of the app, empty until they are found on this device.
	Dice string `json:"dice,omitempty"`
	// What the account of this device has won, never sent to the others.
	Prizes int `json:"prizes,omitempty"`
}

type Player struct {
	ID      string      `json:"id"`
	Owner   string      `json:"owner"`          // the member who scores for this player
	User    string      `json:"user,omitempty"` // account of the person, never sent to the others
	Name    string      `json:"name"`
	Avatar  int         `json:"avatar"`
	Crown   bool        `json:"crown,omitempty"`  // the account is of an admin
	Streak  int         `json:"streak,omitempty"` // games won in a row by the account, guests have none
	Removed bool        `json:"removed,omitempty"`
	Sheet   rules.Sheet `json:"sheet"`
	// Dice of the open turn in a digital game. They stay with the player when
	// the turn is skipped, or skipping would be a way to roll again.
	Roll *Roll `json:"roll,omitempty"`
	// Five equal dice rolled in a digital game, wherever they were scored.
	Yahtzees int  `json:"yahtzees,omitempty"`
	Quit     bool `json:"quit,omitempty"` // left while the others were still playing
}

// LastMove can be corrected or contested until the next one is made.
type LastMove struct {
	Player      string     `json:"player"`
	By          string     `json:"by"` // the member who entered it: the owner, or the host for an absent player
	Move        rules.Move `json:"move"`
	Version     int        `json:"version"` // grows with every move and correction
	ContestedBy []string   `json:"contestedBy,omitempty"`

	// Before is set when an older move has been corrected.
	Before *rules.Move `json:"before,omitempty"`
}

type Contest struct {
	By string `json:"by"`
}

// ContestRecord is shown after the reveal.
type ContestRecord struct {
	By     string      `json:"by"`
	Player string      `json:"player"`
	Before rules.Move  `json:"before"`
	After  *rules.Move `json:"after,omitempty"` // nil: confirmed as it was
}

type Lobby struct {
	Code     string          `json:"code"`
	Phase    Phase           `json:"phase"`
	Options  rules.Options   `json:"options"`
	Host     string          `json:"host"`
	Creator  string          `json:"creator,omitempty"` // the first host, who takes the role back when connected
	Members  []Member        `json:"members"`
	Players  []Player        `json:"players"` // in turn order
	NextID   int             `json:"nextId"`
	Current  string          `json:"current,omitempty"`
	Turn     int             `json:"turn"`
	Version  int             `json:"version"`
	Last     *LastMove       `json:"last,omitempty"`
	Contest  *Contest        `json:"contest,omitempty"`
	Contests []ContestRecord `json:"contests,omitempty"`
	// The server rolls the dice of a digital game: nothing to contest or correct.
	Digital  bool      `json:"digital,omitempty"`
	Proposal *Proposal `json:"proposal,omitempty"`
	// Contests opened by each member. It outlives the member: leaving does not reset it.
	ContestsBy map[string]int `json:"contestsBy,omitempty"`
	Next       string         `json:"next,omitempty"`  // code of the rematch
	Group      string         `json:"group,omitempty"` // whose members can see it and enter
	CreatedAt  time.Time      `json:"createdAt"`
	Medals     []NewMedal     `json:"medals,omitempty"` // won with this game
	Ended      time.Time      `json:"ended,omitzero"`   // when the ranking was revealed
}

func New(code, host string, options rules.Options, now time.Time) *Lobby {
	return &Lobby{Code: code, Phase: Waiting, Options: options, Host: host, Creator: host, CreatedAt: now}
}

// Join adds a device, with a player unless it only wants to watch. Joining
// twice is fine: the second time nothing changes.
func (l *Lobby) Join(id, name string, avatar int, spectator bool) error {
	name, err := CleanName(name)
	if err != nil {
		return err
	}
	member := l.member(id)
	if member != nil && (spectator || l.owns(id)) {
		return nil
	}
	if !spectator && l.Phase != Waiting {
		return ErrAlreadyStarted
	}
	if member == nil {
		if len(l.Members) >= maxMembers {
			return ErrFull
		}
		if !spectator && len(l.Players) >= MaxPlayers {
			return ErrFull
		}
		l.Members = append(l.Members, Member{ID: id, Name: name})
	}
	if spectator {
		return nil
	}
	return l.addPlayer(id, name, avatar)
}

func (l *Lobby) addPlayer(owner, name string, avatar int) error {
	if len(l.Players) >= MaxPlayers {
		return ErrFull
	}
	l.NextID++
	l.Proposal = nil // the others agreed to play without the new one
	l.Players = append(l.Players, Player{
		ID: "p" + itoa(l.NextID), Owner: owner, Name: l.freeName(name), Avatar: l.freeAvatar(avatar),
	})
	return nil
}

// Promote gives the host role to another member.
func (l *Lobby) Promote(id string) {
	if l.Creator == "" { // a lobby from before the creator was saved
		l.Creator = l.Host
	}
	l.Host = id
}

func (l *Lobby) IsMember(id string) bool { return l.member(id) != nil }

// Owns tells whether the member scores for at least one player.
func (l *Lobby) Owns(id string) bool { return l.owns(id) }

func (l *Lobby) member(id string) *Member {
	if i := slices.IndexFunc(l.Members, func(m Member) bool { return m.ID == id }); i >= 0 {
		return &l.Members[i]
	}
	return nil
}

func (l *Lobby) player(id string) *Player {
	if i := l.index(id); i >= 0 {
		return &l.Players[i]
	}
	return nil
}

func (l *Lobby) index(id string) int {
	return slices.IndexFunc(l.Players, func(p Player) bool { return p.ID == id })
}

func (l *Lobby) owns(id string) bool {
	return slices.ContainsFunc(l.Players, func(p Player) bool { return p.Owner == id && !p.Removed })
}

func (l *Lobby) active() int {
	n := 0
	for _, p := range l.Players {
		if !p.Removed {
			n++
		}
	}
	return n
}

// advance passes the turn to the next player with an open box. Players who
// skipped a turn have more open boxes, so they catch up at the end.
func (l *Lobby) advance(from int) {
	l.Turn++
	for i := 1; i <= len(l.Players); i++ {
		p := l.Players[(from+i)%len(l.Players)]
		if !p.Removed && !p.Sheet.Complete() {
			l.Current = p.ID
			return
		}
	}
	l.Current = ""
	l.Phase = Finished
}

func (l *Lobby) freeName(name string) string {
	taken := func(n string) bool {
		return slices.ContainsFunc(l.Players, func(p Player) bool { return strings.EqualFold(p.Name, n) })
	}
	free := name
	for i := 2; taken(free); i++ {
		free = name + " " + itoa(i)
	}
	return free
}

func (l *Lobby) freeAvatar(wanted int) int {
	free := func(avatar int) bool {
		return !slices.ContainsFunc(l.Players, func(p Player) bool { return p.Avatar == avatar })
	}
	if wanted == GoldenAvatar && free(wanted) {
		return wanted
	}
	// Who has won the same prize wears it too: the letter tells them apart.
	if wanted > GoldenAvatar && wanted <= GoldenAvatar+len(avatarPrizes) {
		return wanted
	}
	wanted = ((wanted % Avatars) + Avatars) % Avatars
	for i := range Avatars {
		if avatar := (wanted + i) % Avatars; free(avatar) {
			return avatar
		}
	}
	return wanted
}

// CleanName tidies a name, or refuses it.
func CleanName(name string) (string, error) { return Tidy(name, maxName) }

// Tidy does the same for a name with another length.
func Tidy(name string, longest int) (string, error) {
	name = strings.Join(strings.FieldsFunc(name, func(r rune) bool {
		return unicode.IsSpace(r) || !unicode.IsPrint(r)
	}), " ")
	if n := len([]rune(name)); n == 0 || n > longest {
		return "", ErrName
	}
	return name, nil
}
