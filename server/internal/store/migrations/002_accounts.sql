CREATE TABLE users (
    id         text PRIMARY KEY,
    email      text NOT NULL UNIQUE,
    name       text NOT NULL DEFAULT '',
    avatar     integer NOT NULL DEFAULT 0,
    language   text NOT NULL DEFAULT 'it',
    dice       boolean NOT NULL DEFAULT false, -- secrets of the die on the home screen
    golden     boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sessions (
    token_hash text PRIMARY KEY,
    user_id    text NOT NULL REFERENCES users ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX sessions_user ON sessions (user_id);

CREATE TABLE passkeys (
    id         text PRIMARY KEY,
    user_id    text NOT NULL REFERENCES users ON DELETE CASCADE,
    credential jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX passkeys_user ON passkeys (user_id);

-- Games played alone, uploaded by the app. The time they ended tells them apart.
CREATE TABLE solo_games (
    user_id     text NOT NULL REFERENCES users ON DELETE CASCADE,
    finished_at bigint NOT NULL, -- Unix milliseconds
    sheet       jsonb NOT NULL,
    PRIMARY KEY (user_id, finished_at)
);

-- Finds the games of an account or of a device.
CREATE INDEX lobbies_players ON lobbies USING gin ((state -> 'players') jsonb_path_ops);
