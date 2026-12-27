-- name: CreateUser :exec
INSERT INTO users (id, email, language, created_at) VALUES ($1, $2, $3, $4)
ON CONFLICT (email) DO NOTHING;

-- name: UserByEmail :one
SELECT * FROM users WHERE email = $1;

-- name: User :one
SELECT * FROM users WHERE id = $1;

-- name: SaveUser :exec
UPDATE users SET name = $2, avatar = $3, language = $4, dice = $5, golden = $6, premium = $7 WHERE id = $1;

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
