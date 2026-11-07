-- Recherche tolerante aux fautes de frappe (trigrammes)
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE items (
  id             UUID PRIMARY KEY,
  collection_id  UUID         NOT NULL,   -- reference vers collection-service (pas de cle etrangere entre bases)
  owner_id       UUID         NOT NULL,   -- duplique pour filtrer sans appel inter-service
  title          VARCHAR(255) NOT NULL,
  subtitle       VARCHAR(255),
  creator        VARCHAR(255),
  cover_media_id UUID,
  rating         INTEGER CHECK (rating BETWEEN 0 AND 5),
  status         VARCHAR(32),
  notes          TEXT,
  metadata       JSONB        NOT NULL DEFAULT '{}'::jsonb,
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  -- Colonne calculee automatiquement par PostgreSQL pour la recherche full-text
  search_vector  TSVECTOR GENERATED ALWAYS AS (
    to_tsvector('simple',
      coalesce(title, '')    || ' ' ||
      coalesce(subtitle, '') || ' ' ||
      coalesce(creator, '')  || ' ' ||
      coalesce(notes, ''))
  ) STORED
);

CREATE TABLE tags (
  id       UUID PRIMARY KEY,
  owner_id UUID        NOT NULL,
  name     VARCHAR(50) NOT NULL,
  CONSTRAINT uq_tags_owner_name UNIQUE (owner_id, name)
);

CREATE TABLE item_tags (
  item_id UUID NOT NULL REFERENCES items (id) ON DELETE CASCADE,
  tag_id  UUID NOT NULL REFERENCES tags (id)  ON DELETE CASCADE,
  PRIMARY KEY (item_id, tag_id)
);

CREATE INDEX idx_items_collection ON items (collection_id, owner_id);
CREATE INDEX idx_items_search     ON items USING GIN (search_vector);
CREATE INDEX idx_items_metadata   ON items USING GIN (metadata);
CREATE INDEX idx_items_title_trgm ON items USING GIN (title gin_trgm_ops);
CREATE INDEX idx_tags_name_trgm   ON tags  USING GIN (name gin_trgm_ops);
