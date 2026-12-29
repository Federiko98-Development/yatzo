-- name: CreateUser :exec
INSERT INTO users (id, email, language, created_at) VALUES ($1, $2, $3, $4)
ON CONFLICT (email) DO NOTHING;

-- name: UserByEmail :one
SELECT * FROM users WHERE email = $1;

-- name: User :one
SELECT * FROM users WHERE id = $1;

-- name: SaveUser :exec
UPDATE users SET name = $2, avatar = $3, language = $4, dice = $5, golden = $6, premium = $7, dice_sets = $8, medal = $9 WHERE id = $1;

-- name: SaveMedals :exec
UPDATE users SET medals = $2 WHERE id = $1;

-- name: DeleteUser :exec
DELETE FROM users WHERE id = $1;

-- name: CreateSession :exec
INSERT INTO sessions (token_hash, user_id, expires_at) VALUES ($1, $2, $3);

-- name: Session :one
SELECT user_id, expires_at FROM sessions WHERE token_hash = $1 AND expires_at > now();

-- name: ExtendSession :exec
UPDATE sessions SET expires_at = $2 WHERE token_hash = $1;

-- name: DeleteSession :exec
DELETE FROM sessions WHERE token_hash = $1;

-- name: DeleteExpiredSessions :exec
DELETE FROM sessions WHERE expires_at <= now();

-- name: Passkeys :many
SELECT * FROM passkeys WHERE user_id = $1 ORDER BY created_at;

-- name: SavePasskey :execrows
INSERT INTO passkeys (id, user_id, credential, created_at) VALUES ($1, $2, $3, $4)
ON CONFLICT (id) DO UPDATE SET credential = excluded.credential
WHERE passkeys.user_id = excluded.user_id; -- never takes over the passkey of someone else

-- name: DeletePasskey :exec
DELETE FROM passkeys WHERE id = $1 AND user_id = $2;

-- name: SaveSoloGame :batchexec
INSERT INTO solo_games (user_id, finished_at, sheet) VALUES ($1, $2, $3)
ON CONFLICT DO NOTHING;

-- name: SoloGames :many
SELECT * FROM solo_games WHERE user_id = $1;

-- name: MarkSeen :exec
UPDATE users SET last_seen = current_date WHERE id = $1 AND last_seen IS DISTINCT FROM current_date;

-- name: MarkQuit :exec
UPDATE users SET quit_at = now() WHERE id = $1;

-- name: Players :many
WITH played AS (
    SELECT p ->> 'user' AS user_id, count(*) AS games
    FROM lobbies, jsonb_array_elements(state -> 'players') AS p
    WHERE phase = 'revealed' AND p ->> 'user' IS NOT NULL AND p -> 'removed' IS NULL
    GROUP BY 1
)
SELECT sqlc.embed(users),
       (SELECT count(*) FROM passkeys WHERE passkeys.user_id = users.id) AS passkeys,
       (SELECT count(*) FROM solo_games WHERE solo_games.user_id = users.id) AS solo_games,
       coalesce(played.games, 0)::bigint AS lobby_games
FROM users LEFT JOIN played ON played.user_id = users.id
ORDER BY users.last_seen DESC NULLS LAST, users.created_at DESC;
