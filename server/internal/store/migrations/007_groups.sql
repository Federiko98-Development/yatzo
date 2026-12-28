-- People who often play together. The oldest member looks after the group.
CREATE TABLE groups (
    id         text PRIMARY KEY,
    name       text NOT NULL,
    invite     text NOT NULL UNIQUE, -- secret part of the link to join
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE group_members (
    group_id  text NOT NULL REFERENCES groups ON DELETE CASCADE,
    user_id   text NOT NULL REFERENCES users ON DELETE CASCADE,
    joined_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (group_id, user_id)
);
CREATE INDEX group_members_user ON group_members (user_id);
