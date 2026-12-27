-- Looks won for the dice of the app: one bit each.
ALTER TABLE users ADD COLUMN dice_sets integer NOT NULL DEFAULT 0;
