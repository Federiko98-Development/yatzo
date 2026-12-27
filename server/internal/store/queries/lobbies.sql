-- name: CreateLobby :exec
INSERT INTO lobbies (code, phase, state, created_at) VALUES ($1, $2, $3, $4);

-- name: SaveLobby :execrows
UPDATE lobbies SET phase = $2, state = $3, updated_at = now() WHERE code = $1;

-- name: LoadLobby :one
SELECT state FROM lobbies WHERE code = $1;

-- name: LobbiesWithPlayer :many
SELECT state FROM lobbies WHERE state -> 'players' @> @player::jsonb;

-- name: DeleteStaleLobbies :execrows
DELETE FROM lobbies
WHERE (phase = 'waiting' AND updated_at < now() - interval '24 hours')
   OR (phase IN ('playing', 'finished') AND updated_at < now() - interval '7 days');

-- name: OpenLobbies :many
SELECT state, updated_at FROM lobbies WHERE phase <> 'revealed' ORDER BY updated_at DESC;

-- name: CountRevealed :one
SELECT count(*) FROM lobbies WHERE phase = 'revealed';

-- name: DeleteOpenLobby :execrows
DELETE FROM lobbies WHERE code = $1 AND phase <> 'revealed';
