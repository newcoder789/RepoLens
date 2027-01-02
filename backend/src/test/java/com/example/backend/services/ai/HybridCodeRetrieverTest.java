package com.example.backend.services.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.example.backend.services.ai.HybridCodeRetriever.RankedChunk;

class HybridCodeRetrieverTest {

    @Test
    void mergeRrfBoostsOverlapAcrossSemanticAndKeywordLists() {
        RankedChunk semanticOnlyTop = chunk("doc-1", "src/A.java", 1, 20);
        RankedChunk overlapB = chunk("doc-2", "src/B.java", 10, 30);
        RankedChunk semanticThird = chunk("doc-3", "src/C.java", 1, 15);
        RankedChunk keywordOnlyTop = chunk("doc-4", "src/D.java", 5, 25);

        // doc-2 is rank 2 in semantic + rank 2 in keyword => 2 * (1/62) = 0.032258...
        // doc-1 is rank 1 in semantic only               => 1/61       = 0.016393...
        // doc-4 is rank 1 in keyword only                => 1/61       = 0.016393...
        List<RankedChunk> semantic = List.of(semanticOnlyTop, overlapB, semanticThird);
        List<RankedChunk> keyword = List.of(keywordOnlyTop, overlapB);

        List<RankedChunk> merged = HybridCodeRetriever.mergeRrf(semantic, keyword, 6);

        assertEquals(4, merged.size());
        assertEquals("doc-2", merged.get(0).id());
        assertEquals((1.0 / 62.0) + (1.0 / 62.0), merged.get(0).score(), 1e-9);
        assertEquals("src/B.java", merged.get(0).filePath());
        assertEquals(10, merged.get(0).startLine());
        assertEquals(30, merged.get(0).endLine());
    }

    @Test
    void mergeRrfLimitsToTopSixAndDeduplicates() {
        List<RankedChunk> semantic = IntStream.rangeClosed(1, 10)
                .mapToObj(i -> chunk("id-" + i, "File" + i + ".java", i, i + 5))
                .toList();
        List<RankedChunk> keyword = List.of(
                chunk("id-8", "File8.java", 8, 13),
                chunk("id-1", "File1.java", 1, 6));

        List<RankedChunk> merged = HybridCodeRetriever.mergeRrf(semantic, keyword, 6);

        assertEquals(6, merged.size());
        assertEquals("id-1", merged.get(0).id());
        assertEquals("id-8", merged.get(1).id());
        assertTrue(merged.stream().map(RankedChunk::id).distinct().count() == 6);
    }

    @Test
    void mergeRrfHandlesEmptyAndNullInputs() {
        RankedChunk only = chunk("doc-9", "Only.java", null, null);

        assertTrue(HybridCodeRetriever.mergeRrf(List.of(), List.of(), 6).isEmpty());
        assertTrue(HybridCodeRetriever.mergeRrf(null, null, 6).isEmpty());

        List<RankedChunk> single = HybridCodeRetriever.mergeRrf(List.of(), List.of(only), 6);
        assertEquals(1, single.size());
        assertEquals(1.0 / 61.0, single.get(0).score(), 1e-9);
    }

    @Test
    void buildCodeTsQuerySplitsCamelCaseAndRemovesStopwords() {
        String tsQuery = HybridCodeRetriever.buildCodeTsQuery(
                "Where is ChatPromptBuilder implemented and how does it avoid MissingFormatArgumentException?");
        assertTrue(tsQuery.contains("chatpromptbuilder"));
        assertTrue(tsQuery.contains("chat"));
        assertTrue(tsQuery.contains("prompt"));
        assertTrue(tsQuery.contains("builder"));
        assertTrue(tsQuery.contains(" | "));
        assertTrue(!tsQuery.contains("where"));
    }

    private static RankedChunk chunk(String id, String filePath, Integer start, Integer end) {
        return new RankedChunk(id, 0.0, filePath, start, end, "Java", "class Example {}");
    }
}
