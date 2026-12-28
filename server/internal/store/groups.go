package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/group"
	"github.com/Federiko98-Development/yatzo/server/internal/store/db"
)

func noGroup(err error) error {
	if errors.Is(err, pgx.ErrNoRows) {
		return group.ErrNotFound
	}
	return err
}

// CreateGroup saves a group with its first member.
func (s *Store) CreateGroup(ctx context.Context, g group.Group, user string) error {
	return pgx.BeginFunc(ctx, s.pool, func(tx pgx.Tx) error {
		q := s.q.WithTx(tx)
		if err := q.CreateGroup(ctx, db.CreateGroupParams(g)); err != nil {
			return err
		}
		return q.AddGroupMember(ctx, db.AddGroupMemberParams{GroupID: g.ID, UserID: user})
	})
}

func (s *Store) Group(ctx context.Context, id string) (group.Group, error) {
	g, err := s.q.Group(ctx, id)
	return group.Group(g), noGroup(err)
}

func (s *Store) GroupByInvite(ctx context.Context, invite string) (group.Group, error) {
	g, err := s.q.GroupByInvite(ctx, invite)
	return group.Group(g), noGroup(err)
}

func (s *Store) GroupsOf(ctx context.Context, user string) ([]group.Group, error) {
	rows, err := s.q.GroupsOf(ctx, user)
	list := make([]group.Group, len(rows))
	for i, row := range rows {
		list[i] = group.Group(row)
	}
	return list, err
}

func (s *Store) SaveGroup(ctx context.Context, g group.Group) error {
	return s.q.SaveGroup(ctx, db.SaveGroupParams{ID: g.ID, Name: g.Name, Invite: g.Invite})
}

func (s *Store) AddMember(ctx context.Context, id, user string) error {
	return s.q.AddGroupMember(ctx, db.AddGroupMemberParams{GroupID: id, UserID: user})
}

// RemoveMember also deletes the group when nobody is left.
func (s *Store) RemoveMember(ctx context.Context, id, user string) error {
	if err := s.q.RemoveGroupMember(ctx, db.RemoveGroupMemberParams{GroupID: id, UserID: user}); err != nil {
		return err
	}
	return s.q.DeleteEmptyGroups(ctx)
}

func (s *Store) Members(ctx context.Context, id string) ([]account.User, error) {
	rows, err := s.q.GroupMembers(ctx, id)
	list := make([]account.User, len(rows))
	for i, row := range rows {
		list[i] = account.User(row.User)
	}
	return list, err
}

func (s *Store) GamesTogether(ctx context.Context, users []string) ([]*game.Lobby, error) {
	return s.q.GamesTogether(ctx, users)
}

func (s *Store) WaitingLobbies(ctx context.Context, id string) ([]*game.Lobby, error) {
	return s.q.WaitingLobbyOf(ctx, id)
}
