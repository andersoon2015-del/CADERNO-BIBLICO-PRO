ALTER TABLE contents ADD COLUMN IF NOT EXISTS group_name text NOT NULL DEFAULT '';
ALTER TABLE contents ADD COLUMN IF NOT EXISTS tvg_id text NOT NULL DEFAULT '';
ALTER TABLE contents ADD COLUMN IF NOT EXISTS logo_url text;
CREATE UNIQUE INDEX IF NOT EXISTS uq_contents_stream_sha256
 ON contents (digest(stream_url,'sha256')) WHERE stream_url IS NOT NULL;
