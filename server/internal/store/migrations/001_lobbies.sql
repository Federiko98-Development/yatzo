-- One row per lobby: the whole state is saved together after every action.
CREATE TABLE lobbies (
    code       text PRIMARY KEY,
    phase      text NOT NULL,
    state      jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX lobbies_expiry ON lobbies (phase, updated_at);
