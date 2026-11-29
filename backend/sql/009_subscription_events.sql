CREATE TABLE IF NOT EXISTS subscription_events (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 client_id uuid NOT NULL REFERENCES app_users(id) ON DELETE RESTRICT,
 actor_id uuid NOT NULL REFERENCES app_users(id) ON DELETE RESTRICT,
 days integer NOT NULL CHECK (days BETWEEN 1 AND 365),
 expires_at timestamptz NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS subscription_events_latest ON subscription_events(created_at DESC);
CREATE INDEX IF NOT EXISTS subscription_events_client ON subscription_events(client_id,created_at DESC);
