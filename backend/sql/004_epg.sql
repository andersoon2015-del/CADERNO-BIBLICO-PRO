CREATE TABLE IF NOT EXISTS epg_programmes (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 channel_id text NOT NULL,
 start_at timestamptz NOT NULL,
 end_at timestamptz NOT NULL,
 title text NOT NULL,
 description text NOT NULL DEFAULT '',
 CONSTRAINT epg_end_after_start CHECK(end_at>start_at),
 UNIQUE(channel_id,start_at)
);
CREATE INDEX IF NOT EXISTS idx_epg_channel_start ON epg_programmes(channel_id,start_at);
