CREATE TABLE IF NOT EXISTS payment_events (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 payment_id uuid NOT NULL REFERENCES payments(id) ON DELETE CASCADE,
 actor_id uuid NOT NULL REFERENCES app_users(id) ON DELETE RESTRICT,
 action text NOT NULL CHECK (action IN ('created','paid','cancelled')),
 occurred_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_payment_events_recent ON payment_events(occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_payment_events_payment ON payment_events(payment_id);
