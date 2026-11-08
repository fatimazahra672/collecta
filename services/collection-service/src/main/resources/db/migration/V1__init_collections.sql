CREATE TABLE collections (
  id            UUID PRIMARY KEY,
  owner_id      UUID         NOT NULL,
  name          VARCHAR(120) NOT NULL,
  description   VARCHAR(2000),
  type          VARCHAR(32)  NOT NULL,
  is_public     BOOLEAN      NOT NULL DEFAULT FALSE,
  share_token   VARCHAR(64)  UNIQUE,
  cover_item_id UUID,
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_collections_owner ON collections (owner_id);
