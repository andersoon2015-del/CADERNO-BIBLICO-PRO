CREATE TABLE IF NOT EXISTS favorites (
 user_id uuid NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
 content_id uuid NOT NULL REFERENCES contents(id) ON DELETE CASCADE,
 created_at timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY (user_id, content_id)
);
CREATE INDEX IF NOT EXISTS idx_favorites_recent ON favorites(user_id, created_at DESC);
