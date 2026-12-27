-- Last day the person opened the app, for the admin page. Only the day.
ALTER TABLE users ADD COLUMN last_seen date;
