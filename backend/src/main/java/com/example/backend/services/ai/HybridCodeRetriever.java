package com.example.backend.services.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.example.backend.dto.CitationDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Hybrid code retriever combining pgvector semantic search with PostgreSQL
 * full-text {@code tsvector} search via Reciprocal Rank Fusion (RRF).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HybridCodeRetriever {

    private static final String NO_MATCHES = "(no matching code chunks found)";

    private static final String FTS_SQL = """
            SELECT id::text AS id,
                   content,
                   metadata->>'filePath' AS file_path,
                   metadata->>'language' AS language,
                   NULLIF(metadata->>'startLine', '')::int AS start_line,
                   NULLIF(metadata->>'endLine', '')::int AS end_line,
                   ts_rank(search_vector, websearch_to_tsquery('simple', ?)) AS rank_score
            FROM vector_store
            WHERE metadata->>'repoId' = ?
              AND search_vector @@ websearch_to_tsquery('simple', ?)
            ORDER BY rank_score DESC
            LIMIT ?
            """;

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;

    public record RankedChunk(
            String id,
            double score,
            String filePath,
            Integer startLine,
            Integer endLine,
            String language,
            String content) {
    }

    public RetrievedContext retrieve(UUID repositoryId, String question) {
        List<RankedChunk> merged = retrieveChunks(repositoryId, question);

        List<CitationDto> citations = merged.stream()
                .map(chunk -> new CitationDto(
                        chunk.filePath(),
                        chunk.startLine(),
                        chunk.endLine(),
                        chunk.language()))
                .distinct()
                .toList();

        String contextText = merged.stream()
                .map(RankedChunk::content)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n\n---\n\n"));

        if (contextText.isBlank()) {
            contextText = NO_MATCHES;
        }

        double topScore = merged.isEmpty() ? 0.0 : merged.get(0).score();
        return new RetrievedContext(citations, contextText, merged, topScore);
    }

    public List<RankedChunk> retrieveChunks(UUID repositoryId, String question) {
        String repoIdStr = repositoryId.toString();
        List<RankedChunk> semantic = fetchSemanticCandidates(repoIdStr, question);
        List<RankedChunk> keyword = fetchKeywordCandidates(repoIdStr, question);
        return mergeRrf(semantic, keyword, RagSettings.HYBRID_TOP_K);
    }

    private List<RankedChunk> fetchSemanticCandidates(String repoId, String question) {
        var filter = new FilterExpressionBuilder()
                .eq(RagSettings.METADATA_REPO_ID, repoId)
                .build();

        var search = SearchRequest.builder()
                .query(question)
                .topK(RagSettings.HYBRID_CANDIDATE_K)
                .filterExpression(filter)
                .build();

        List<Document> docs = vectorStore.similaritySearch(search);
        if (docs == null || docs.isEmpty()) {
            return List.of();
        }

        List<RankedChunk> results = new ArrayList<>(docs.size());
        for (Document doc : docs) {
            Map<String, Object> meta = doc.getMetadata();
            results.add(new RankedChunk(
                    doc.getId(),
                    0.0,
                    stringVal(meta.get("filePath")),
                    intVal(meta.get("startLine")),
                    intVal(meta.get("endLine")),
                    stringVal(meta.get("language")),
                    doc.getText()));
        }
        return results;
    }

    private List<RankedChunk> fetchKeywordCandidates(String repoId, String question) {
        if (question == null || question.isBlank()) {
            return List.of();
        }
        try {
            return jdbcTemplate.query(
                    FTS_SQL,
                    (rs, rowNum) -> new RankedChunk(
                            rs.getString("id"),
                            rs.getDouble("rank_score"),
                            rs.getString("file_path"),
                            (Integer) rs.getObject("start_line"),
                            (Integer) rs.getObject("end_line"),
                            rs.getString("language"),
                            rs.getString("content")),
                    question,
                    repoId,
                    question,
                    RagSettings.HYBRID_CANDIDATE_K);
        } catch (DataAccessException ex) {
            log.warn("Keyword full-text search unavailable; falling back to vector-only: {}", ex.getMessage());
            return List.of();
        }
    }

    /**
     * Merges semantic and keyword ranked lists using Reciprocal Rank Fusion (RRF):
     * {@code score = sum(1.0 / (60 + rank))} with 1-based ranks.
     */
    public static List<RankedChunk> mergeRrf(
            List<RankedChunk> semantic,
            List<RankedChunk> keyword,
            int limit) {
        if (limit <= 0) {
            return List.of();
        }

        Map<String, RrfAccumulator> byKey = new LinkedHashMap<>();
        accumulate(byKey, semantic);
        accumulate(byKey, keyword);

        return byKey.values().stream()
                .map(acc -> new RankedChunk(
                        acc.chunk.id(),
                        acc.score,
                        acc.chunk.filePath(),
                        acc.chunk.startLine(),
                        acc.chunk.endLine(),
                        acc.chunk.language(),
                        acc.chunk.content()))
                .sorted(Comparator.comparingDouble(RankedChunk::score).reversed())
                .limit(limit)
                .toList();
    }

    private static void accumulate(Map<String, RrfAccumulator> byKey, List<RankedChunk> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            RankedChunk chunk = list.get(i);
            int rank = i + 1;
            double contribution = 1.0 / (RagSettings.RRF_K + rank);
            String key = dedupeKey(chunk);

            RrfAccumulator acc = byKey.get(key);
            if (acc == null) {
                byKey.put(key, new RrfAccumulator(chunk, contribution));
            } else {
                acc.score += contribution;
            }
        }
    }

    private static String dedupeKey(RankedChunk chunk) {
        if (chunk.id() != null && !chunk.id().isBlank()) {
            return chunk.id();
        }
        return (chunk.filePath() != null ? chunk.filePath() : "")
                + ":"
                + (chunk.content() != null ? chunk.content().hashCode() : 0);
    }

    private static final class RrfAccumulator {
        private final RankedChunk chunk;
        private double score;

        private RrfAccumulator(RankedChunk chunk, double score) {
            this.chunk = chunk;
            this.score = score;
        }
    }

    private static String stringVal(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Integer intVal(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
