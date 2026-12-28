-- When the person last abandoned a game: the wins in a row start again from there.
ALTER TABLE users ADD COLUMN quit_at timestamptz;
