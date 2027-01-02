package com.example.backend.services.ai;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.backend.services.ai.HybridCodeRetriever.RankedChunk;

class ChatPromptBuilderTest {

    private final ChatPromptBuilder builder = new ChatPromptBuilder();

    @Test
    void formatSpecifiersInCodeChunksDoNotCrashPromptBuilding() {
        String codeWithPercent = """
                String sql = "SELECT * FROM users WHERE name LIKE '%admin%'";
                System.out.printf("Count: %d, Name: %s, Rate: 100%%", 5, "RepoLens");
                // Literal {{question}} and {{repo}} should stay intact
                """;
        List<RankedChunk> chunks = List.of(
                new RankedChunk("id-1", 0.03, "src/Query.java", 10, 42, "Java", codeWithPercent),
                new RankedChunk("id-2", 0.02, "src/Util.java", 5, 5, "Java", "return \"%s\";"));

        String sys = assertDoesNotThrow(() -> builder.systemPrompt("newcoder789/repolens%20test"));
        String usr = assertDoesNotThrow(() -> builder.userPrompt(chunks, "Why does %s fail here?"));

        assertTrue(sys.contains("newcoder789/repolens%20test"));
        assertTrue(sys.contains("[C1]"));
        assertTrue(usr.contains("[C1] src/Query.java:10-42 (Java)"));
        assertTrue(usr.contains("[C2] src/Util.java:5 (Java)"));
        assertTrue(usr.contains("Count: %d, Name: %s, Rate: 100%%"));
        assertTrue(usr.contains("Literal {{question}} and {{repo}} should stay intact"));
        assertTrue(usr.contains("Why does %s fail here?"));
    }
}
