CREATE TABLE IF NOT EXISTS playback_sessions (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 user_id uuid NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
 content_id uuid NOT NULL REFERENCES contents(id) ON DELETE CASCADE,
 device_id text NOT NULL CHECK (length(device_id) BETWEEN 1 AND 128),
 started_at timestamptz NOT NULL DEFAULT now(),
 last_heartbeat_at timestamptz NOT NULL DEFAULT now(),
 stopped_at timestamptz
);
CREATE INDEX IF NOT EXISTS idx_playback_user_active
 ON playback_sessions(user_id,last_heartbeat_at DESC) WHERE stopped_at IS NULL;
