package com.example.backend.services.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
                   ts_rank_cd(search_vector, to_tsquery('simple', ?)) AS rank_score
            FROM vector_store
            WHERE metadata->>'repoId' = ?
              AND search_vector @@ to_tsquery('simple', ?)
            ORDER BY rank_score DESC
            LIMIT ?
            """;

    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does",
            "for", "from", "how", "i", "if", "in", "into", "is", "it", "its", "of",
            "on", "or", "that", "the", "this", "to", "use", "used", "using", "was",
            "what", "when", "where", "which", "who", "why", "will", "with");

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
        return toRetrievedContext(merged);
    }

    public RetrievedContext retrieveLexicalOnly(UUID repositoryId, String question) {
        List<RankedChunk> lexical = fetchKeywordCandidates(repositoryId.toString(), question);
        List<RankedChunk> top = lexical.stream()
                .limit(RagSettings.HYBRID_TOP_K)
                .toList();
        return toRetrievedContext(top);
    }

    public RetrievedContext retrieveWeighted(
            UUID repositoryId,
            String question,
            double semanticWeight,
            double keywordWeight) {
        String repoIdStr = repositoryId.toString();
        List<RankedChunk> semantic = fetchSemanticCandidates(repoIdStr, question);
        List<RankedChunk> keyword = fetchKeywordCandidates(repoIdStr, question);
        List<RankedChunk> merged = mergeRrf(
                semantic, keyword, RagSettings.HYBRID_TOP_K, semanticWeight, keywordWeight, question);
        return toRetrievedContext(merged);
    }

    private RetrievedContext toRetrievedContext(List<RankedChunk> merged) {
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
        return mergeRrf(semantic, keyword, RagSettings.HYBRID_TOP_K, 1.0, 1.0, question);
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
        String tsQuery = buildCodeTsQuery(question);
        if (tsQuery.isEmpty()) {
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
                    tsQuery,
                    repoId,
                    tsQuery,
                    RagSettings.HYBRID_CANDIDATE_K);
        } catch (DataAccessException ex) {
            log.warn("Keyword full-text search unavailable; falling back to vector-only: {}", ex.getMessage());
            return List.of();
        }
    }

    /**
     * Builds a code-friendly OR {@code tsquery} string (e.g. {@code chatpromptbuilder | chat | prompt | builder})
     * by splitting camelCase, snake_case, kebab-case, and file paths while removing English stopwords.
     */
    public static String buildCodeTsQuery(String question) {
        if (question == null || question.isBlank()) {
            return "";
        }
        Set<String> terms = new LinkedHashSet<>();
        for (String raw : question.split("[^A-Za-z0-9_]+")) {
            if (raw.isBlank()) continue;
            String lower = raw.toLowerCase(Locale.ROOT);
            if (!STOPWORDS.contains(lower) && lower.length() >= 2) {
                terms.add(lower);
            }
            // Split camelCase / PascalCase sub-tokens (e.g. ChatPromptBuilder -> chat, prompt, builder)
            for (String sub : raw.split("(?<=[a-z0-9])(?=[A-Z])|_+")) {
                String subLower = sub.toLowerCase(Locale.ROOT);
                if (!STOPWORDS.contains(subLower) && subLower.length() >= 2) {
                    terms.add(subLower);
                }
            }
            if (terms.size() >= 18) {
                break;
            }
        }
        return String.join(" | ", terms);
    }

    /**
     * Merges semantic and keyword ranked lists using Reciprocal Rank Fusion (RRF):
     * {@code score = sum(1.0 / (60 + rank))} with 1-based ranks.
     */
    public static List<RankedChunk> mergeRrf(
            List<RankedChunk> semantic,
            List<RankedChunk> keyword,
            int limit) {
        return mergeRrf(semantic, keyword, limit, 1.0, 1.0);
    }

    public static List<RankedChunk> mergeRrf(
            List<RankedChunk> semantic,
            List<RankedChunk> keyword,
            int limit,
            double semanticWeight,
            double keywordWeight) {
        return mergeRrf(semantic, keyword, limit, semanticWeight, keywordWeight, null);
    }

    public static List<RankedChunk> mergeRrf(
            List<RankedChunk> semantic,
            List<RankedChunk> keyword,
            int limit,
            double semanticWeight,
            double keywordWeight,
            String question) {
        if (limit <= 0) {
            return List.of();
        }

        Map<String, RrfAccumulator> byKey = new LinkedHashMap<>();
        accumulate(byKey, semantic, semanticWeight);
        accumulate(byKey, keyword, keywordWeight);

        return byKey.values().stream()
                .map(acc -> {
                    double multiplier = pathScoreMultiplier(acc.chunk.filePath(), question);
                    return new RankedChunk(
                            acc.chunk.id(),
                            acc.score * multiplier,
                            acc.chunk.filePath(),
                            acc.chunk.startLine(),
                            acc.chunk.endLine(),
                            acc.chunk.language(),
                            acc.chunk.content());
                })
                .sorted(Comparator.comparingDouble(RankedChunk::score).reversed())
                .limit(limit)
                .toList();
    }

    /**
     * Down-weights third-party skill docs ({@code .agents/skills}) and generic markdown docs
     * unless the question explicitly references that doc filename.
     */
    public static double pathScoreMultiplier(String filePath, String question) {
        if (filePath == null || filePath.isBlank()) {
            return 1.0;
        }
        String lowerPath = filePath.toLowerCase(Locale.ROOT);
        if (lowerPath.contains("/.agents/") || lowerPath.startsWith(".agents/")) {
            return 0.20;
        }
        if (lowerPath.endsWith(".md")) {
            String fileName = lowerPath.substring(lowerPath.lastIndexOf('/') + 1);
            String lowerQ = question == null ? "" : question.toLowerCase(Locale.ROOT);
            if (!fileName.isBlank() && lowerQ.contains(fileName)) {
                return 1.0;
            }
            return 0.65;
        }
        return 1.0;
    }

    private static void accumulate(
            Map<String, RrfAccumulator> byKey,
            List<RankedChunk> list,
            double weight) {
        if (list == null || list.isEmpty() || weight == 0.0) {
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            RankedChunk chunk = list.get(i);
            int rank = i + 1;
            double contribution = weight / (RagSettings.RRF_K + rank);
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
