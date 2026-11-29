-- Nexus Play: executar em um banco PostgreSQL dedicado.
CREATE TABLE IF NOT EXISTS plans (
  id UUID PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  price_cents INTEGER NOT NULL CHECK (price_cents >= 0 AND price_cents <= 100000000),
  duration_days INTEGER NOT NULL CHECK (duration_days BETWEEN 1 AND 3650),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY,
  username TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  token_version INTEGER NOT NULL DEFAULT 0,
  plan_id UUID REFERENCES plans(id) ON DELETE SET NULL,
  role TEXT NOT NULL DEFAULT 'viewer' CHECK(role IN ('admin','viewer')),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  expires_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS content (
  id UUID PRIMARY KEY,
  title TEXT NOT NULL,
  kind TEXT NOT NULL CHECK(kind IN ('live','movie','series','anime')),
  synopsis TEXT NOT NULL DEFAULT '',
  stream_url TEXT,
  published BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS favorites (
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  content_id UUID NOT NULL REFERENCES content(id) ON DELETE CASCADE,
  PRIMARY KEY(user_id,content_id)
);
CREATE TABLE IF NOT EXISTS playback_sessions (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  content_id UUID NOT NULL REFERENCES content(id) ON DELETE CASCADE,
  device_id TEXT NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS playback_active_user ON playback_sessions(user_id,expires_at);

-- Compatibilidade com bancos existentes: execute como migração antes da atualização da API.
ALTER TABLE users ADD COLUMN IF NOT EXISTS token_version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE users ADD COLUMN IF NOT EXISTS plan_id UUID REFERENCES plans(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS users_plan_id_idx ON users(plan_id);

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
