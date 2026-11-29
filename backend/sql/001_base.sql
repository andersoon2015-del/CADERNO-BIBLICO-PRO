CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE TABLE IF NOT EXISTS app_users (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 username text UNIQUE NOT NULL,
 password_hash text NOT NULL,
 role text NOT NULL DEFAULT 'client' CHECK (role IN ('admin','client')),
 status text NOT NULL DEFAULT 'active' CHECK (status IN ('active','blocked')),
 expires_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS contents (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 title text NOT NULL,
 kind text NOT NULL CHECK (kind IN ('live','movie','series','anime')),
 synopsis text NOT NULL DEFAULT '',
 stream_url text,
 published boolean NOT NULL DEFAULT false,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_contents_published_kind ON contents(published,kind);
