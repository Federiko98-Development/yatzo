// Package group holds the people who often play together and what they have
// done against each other. Games belong to nobody: a group counts those that
// at least two of its members have played, also from before it existed.
package group

import (
	"context"
	"crypto/rand"
	"errors"
	"slices"
	"time"

	"github.com/google/uuid"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
)

const (
	maxName    = 30
	maxMembers = 40
	maxGroups  = 20 // of one person
)

var ErrNotFound = errors.New("group not found")

// Refusal is an error for the person, by its code.
type Refusal string

func (r Refusal) Error() string { return string(r) }

const (
	errFull       Refusal = "group_full"
	errTooMany    Refusal = "too_many_groups"
	errNotAllowed Refusal = "not_allowed"
)

// Group follows the columns of its table: package store converts it.
type Group struct {
	ID        string
	Name      string
	Invite    string
	CreatedAt time.Time
}

// Store keeps the groups. What is missing gives ErrNotFound.
type Store interface {
	CreateGroup(ctx context.Context, g Group, user string) error
	Group(ctx context.Context, id string) (Group, error)
	GroupByInvite(ctx context.Context, invite string) (Group, error)
	GroupsOf(ctx context.Context, user string) ([]Group, error)
	SaveGroup(ctx context.Context, g Group) error
	AddMember(ctx context.Context, id, user string) error
	RemoveMember(ctx context.Context, id, user string) error
	// Members starts from the oldest, who looks after the group.
	Members(ctx context.Context, id string) ([]account.User, error)
	// GamesTogether lists the finished games with at least two of the users.
	GamesTogether(ctx context.Context, users []string) ([]*game.Lobby, error)
	// WaitingLobbies lists the lobbies opened for a group, the newest first.
	WaitingLobbies(ctx context.Context, id string) ([]*game.Lobby, error)
}

type Service struct {
	store     Store // nil without a database
	accounts  *account.Service
	lobbies   *lobby.Hub
	publicURL string
}

func New(store Store, accounts *account.Service, lobbies *lobby.Hub, publicURL string) *Service {
	s := &Service{store, accounts, lobbies, publicURL}
	if store != nil {
		lobbies.InGroup = s.isMember
	}
	return s
}

func newInvite() string { return rand.Text()[:12] }

func (s *Service) isMember(ctx context.Context, user, id string) (bool, error) {
	members, err := s.store.Members(ctx, id)
	return indexOf(members, user) >= 0, err
}

func indexOf(members []account.User, user string) int {
	return slices.IndexFunc(members, func(u account.User) bool { return u.ID == user })
}

func (s *Service) create(ctx context.Context, user, name string) (string, error) {
	name, err := game.Tidy(name, maxName)
	if err != nil {
		return "", err
	}
	if err := s.canEnterAnother(ctx, user); err != nil {
		return "", err
	}
	g := Group{ID: uuid.NewString(), Name: name, Invite: newInvite(), CreatedAt: time.Now()}
	return g.ID, s.store.CreateGroup(ctx, g, user)
}

func (s *Service) canEnterAnother(ctx context.Context, user string) error {
	groups, err := s.store.GroupsOf(ctx, user)
	if err == nil && len(groups) >= maxGroups {
		return errTooMany
	}
	return err
}

func (s *Service) join(ctx context.Context, user, invite string) (string, error) {
	g, err := s.store.GroupByInvite(ctx, invite)
	if err != nil {
		return "", err
	}
	members, err := s.store.Members(ctx, g.ID)
	if err != nil || indexOf(members, user) >= 0 {
		return g.ID, err
	}
	if len(members) >= maxMembers {
		return "", errFull
	}
	if err := s.canEnterAnother(ctx, user); err != nil {
		return "", err
	}
	return g.ID, s.store.AddMember(ctx, g.ID, user)
}

// open gives a group and its members, only to one of them.
func (s *Service) open(ctx context.Context, user, id string) (Group, []account.User, error) {
	g, err := s.store.Group(ctx, id)
	if err != nil {
		return Group{}, nil, err
	}
	members, err := s.store.Members(ctx, id)
	if err == nil && indexOf(members, user) < 0 {
		err = ErrNotFound
	}
	return g, members, err
}

func (s *Service) rename(ctx context.Context, user, id, name string) error {
	g, members, err := s.open(ctx, user, id)
	if err != nil {
		return err
	}
	if members[0].ID != user {
		return errNotAllowed
	}
	if g.Name, err = game.Tidy(name, maxName); err != nil {
		return err
	}
	return s.store.SaveGroup(ctx, g)
}

// remove takes out a member: oneself, or anyone for who looks after the group.
func (s *Service) remove(ctx context.Context, user, id, gone string) error {
	g, members, err := s.open(ctx, user, id)
	if err != nil {
		return err
	}
	if gone != user && members[0].ID != user {
		return errNotAllowed
	}
	if gone != user {
		g.Invite = newInvite() // the old link would let them in again
		if err := s.store.SaveGroup(ctx, g); err != nil {
			return err
		}
	}
	return s.store.RemoveMember(ctx, id, gone)
}
