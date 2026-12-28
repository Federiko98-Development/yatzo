-- name: CreateGroup :exec
INSERT INTO groups (id, name, invite, created_at) VALUES ($1, $2, $3, $4);

-- name: Group :one
SELECT * FROM groups WHERE id = $1;

-- name: GroupByInvite :one
SELECT * FROM groups WHERE invite = $1;

-- name: GroupsOf :many
SELECT groups.* FROM groups JOIN group_members ON group_id = groups.id WHERE user_id = $1 ORDER BY joined_at;

-- name: SaveGroup :exec
UPDATE groups SET name = $2, invite = $3 WHERE id = $1;

-- name: AddGroupMember :exec
INSERT INTO group_members (group_id, user_id) VALUES ($1, $2) ON CONFLICT DO NOTHING;

-- name: RemoveGroupMember :exec
DELETE FROM group_members WHERE group_id = $1 AND user_id = $2;

-- name: DeleteEmptyGroups :exec
DELETE FROM groups WHERE NOT EXISTS (SELECT 1 FROM group_members WHERE group_id = groups.id);

-- name: GroupMembers :many
SELECT sqlc.embed(users) FROM users JOIN group_members ON user_id = users.id
WHERE group_id = $1 ORDER BY joined_at, user_id;

-- name: GamesTogether :many
SELECT state FROM lobbies
WHERE phase = 'revealed' AND (
    SELECT count(DISTINCT u #>> '{}') FROM jsonb_path_query(state, '$.players[*] ? (!exists(@.removed)).user') AS u
    WHERE u #>> '{}' = ANY(@users::text[])
) >= 2;

-- name: WaitingLobbyOf :many
SELECT state FROM lobbies
WHERE phase = 'waiting' AND state ->> 'group' = @group_id::text AND updated_at > now() - interval '2 hours'
ORDER BY created_at DESC;
