CREATE TABLE IF NOT EXISTS payments (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 client_id uuid NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
 amount_cents integer NOT NULL CHECK (amount_cents > 0 AND amount_cents <= 100000000),
 due_date date NOT NULL,
 status text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','paid','cancelled')),
 method text NOT NULL DEFAULT 'manual' CHECK (method IN ('manual')),
 note text NOT NULL DEFAULT '',
 paid_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(),
 CONSTRAINT payment_paid_consistency CHECK ((status='paid' AND paid_at IS NOT NULL) OR (status<>'paid' AND paid_at IS NULL))
);
CREATE INDEX IF NOT EXISTS idx_payments_status_due ON payments(status,due_date);
CREATE INDEX IF NOT EXISTS idx_payments_client ON payments(client_id,created_at DESC);
