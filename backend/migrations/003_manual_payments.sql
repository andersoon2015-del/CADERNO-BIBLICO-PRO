-- Registro financeiro manual; não processa cobranças.
CREATE TABLE IF NOT EXISTS payments (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  plan_id UUID REFERENCES plans(id) ON DELETE SET NULL,
  amount_cents INTEGER NOT NULL CHECK (amount_cents > 0 AND amount_cents <= 100000000),
  method TEXT NOT NULL CHECK (method IN ('pix','cash','transfer','card','other')),
  status TEXT NOT NULL CHECK (status IN ('pending','paid')),
  reference TEXT NOT NULL UNIQUE CHECK (char_length(reference) BETWEEN 6 AND 120),
  note TEXT NOT NULL DEFAULT '' CHECK (char_length(note) <= 500),
  recorded_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  paid_at TIMESTAMPTZ,
  CHECK ((status='paid' AND paid_at IS NOT NULL) OR (status='pending' AND paid_at IS NULL))
);
CREATE INDEX IF NOT EXISTS payments_user_created_idx ON payments(user_id,created_at DESC);
