-- When each level of each medal was won, in Unix milliseconds, and the one the person shows to the others.
ALTER TABLE users ADD COLUMN medals jsonb NOT NULL DEFAULT '{}';
ALTER TABLE users ADD COLUMN medal text NOT NULL DEFAULT '';
