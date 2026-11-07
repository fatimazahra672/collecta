CREATE TABLE media_files (
  id UUID PRIMARY KEY,
  owner_id UUID NOT NULL,
  object_key VARCHAR(500) NOT NULL,
  content_type VARCHAR(100) NOT NULL,
  size BIGINT NOT NULL,
  thumbnail_small_key VARCHAR(500),
  thumbnail_large_key VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_media_files_owner ON media_files(owner_id);
CREATE INDEX idx_media_files_object_key ON media_files(object_key);
