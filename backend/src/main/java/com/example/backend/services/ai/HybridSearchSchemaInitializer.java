package com.example.backend.services.ai;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Ensures {@code vector_store.search_vector} (generated {@code tsvector} column)
 * and its GIN / repoId indexes exist after Spring AI initializes {@code vector_store}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HybridSearchSchemaInitializer {

    private final JdbcTemplate jdbcTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void ensureSearchVectorColumn() {
        try {
            String table = jdbcTemplate.queryForObject(
                    "SELECT to_regclass('public.vector_store')::text",
                    String.class);
            if (table == null) {
                log.debug("vector_store table not present yet; skipping hybrid search index init");
                return;
            }

            jdbcTemplate.execute("""
                    ALTER TABLE vector_store
                    ADD COLUMN IF NOT EXISTS search_vector tsvector
                    GENERATED ALWAYS AS (
                        to_tsvector('simple', coalesce(content, '') || ' ' || coalesce(metadata->>'filePath', ''))
                    ) STORED
                    """);

            jdbcTemplate.execute("""
                    CREATE INDEX IF NOT EXISTS idx_vector_store_search_vector
                    ON vector_store USING GIN (search_vector)
                    """);

            jdbcTemplate.execute("""
                    CREATE INDEX IF NOT EXISTS idx_vector_store_repo_id
                    ON vector_store ((metadata->>'repoId'))
                    """);

            log.info("Hybrid search tsvector column and GIN index verified on vector_store");
        } catch (Exception ex) {
            log.warn("Could not initialize hybrid search_vector on vector_store: {}", ex.getMessage());
        }
    }
}
