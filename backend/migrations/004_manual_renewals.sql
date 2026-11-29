-- Extensão de acesso exclusivamente manual e auditável.
CREATE TABLE IF NOT EXISTS manual_renewals (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  plan_id UUID NOT NULL REFERENCES plans(id) ON DELETE RESTRICT,
  reference TEXT NOT NULL UNIQUE CHECK (char_length(reference) BETWEEN 8 AND 120),
  duration_days INTEGER NOT NULL CHECK (duration_days BETWEEN 1 AND 3650),
  previous_expiry TIMESTAMPTZ,
  new_expiry TIMESTAMPTZ NOT NULL,
  recorded_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS manual_renewals_user_idx ON manual_renewals(user_id,created_at DESC);
