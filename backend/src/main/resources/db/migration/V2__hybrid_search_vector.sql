-- Idempotent migration for Hybrid Retrieval (pgvector + PostgreSQL tsvector + GIN)
-- Safe to run multiple times on both local Docker Postgres and Neon.

ALTER TABLE IF EXISTS vector_store
    ADD COLUMN IF NOT EXISTS search_vector tsvector
    GENERATED ALWAYS AS (
        to_tsvector('simple', coalesce(content, '') || ' ' || coalesce(metadata->>'filePath', ''))
    ) STORED;

-- Note: search_vector is GENERATED ALWAYS ... STORED, so PostgreSQL populates it automatically
-- on column creation and on every INSERT/UPDATE.

CREATE INDEX IF NOT EXISTS idx_vector_store_search_vector
    ON vector_store USING GIN (search_vector);

CREATE INDEX IF NOT EXISTS idx_vector_store_repo_id
    ON vector_store ((metadata->>'repoId'));
