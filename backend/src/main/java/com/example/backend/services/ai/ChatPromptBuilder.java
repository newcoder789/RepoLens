package com.example.backend.services.ai;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.example.backend.services.ai.HybridCodeRetriever.RankedChunk;

/**
 * Builds the prompts sent to OpenAI-compatible chat models.
 *
 * <p>Uses {@link String#replace} only on single-placeholder templates and direct
 * {@link StringBuilder} assembly for retrieved chunks so {@code %} tokens or
 * literal placeholder strings inside code never trigger {@code MissingFormatArgumentException}.
 */
@Component
public class ChatPromptBuilder {

    private static final String SYSTEM_TEMPLATE = """
            You are RepoLens, an expert assistant for the {{repo}} codebase.
            Answer using ONLY the provided code chunks below.
            Each chunk has a stable citation ID like [C1], [C2], etc. mapped to filePath:lineRange.
            Cite your claims using [C1]-style tags (or [filePath:startLine-endLine]) strictly from the provided chunks.
            Never invent file paths, line numbers, or symbols not present in the chunks.
            Prior conversation turns are for context only; cite ONLY [C1]..[Cn] IDs from the current turn's code chunks.
            If the provided chunks are insufficient to answer accurately, respond with:
            """ + RagSettings.INSUFFICIENT_CONTEXT_FALLBACK + "\nBe concise and technical.\n";

    public String systemPrompt(String repositoryFullName) {
        String safeRepo = Objects.requireNonNullElse(repositoryFullName, "this");
        return SYSTEM_TEMPLATE.replace("{{repo}}", safeRepo);
    }

    public String formatChunksWithIds(List<RankedChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return "(no matching code chunks found)";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            if (i > 0) {
                sb.append("\n\n---\n\n");
            }
            RankedChunk chunk = chunks.get(i);
            sb.append("[C").append(i + 1).append("] ");
            sb.append(formatLocation(chunk));
            if (chunk.language() != null && !chunk.language().isBlank()) {
                sb.append(" (").append(chunk.language()).append(')');
            }
            sb.append('\n');
            sb.append(Objects.requireNonNullElse(chunk.content(), ""));
        }
        return sb.toString();
    }

    public String userPrompt(List<RankedChunk> chunks, String question) {
        return userPrompt(formatChunksWithIds(chunks), question);
    }

    public String userPrompt(String codeContext, String question) {
        String safeContext = Objects.requireNonNullElse(codeContext, "");
        String safeQuestion = Objects.requireNonNullElse(question, "");
        return "Code context:\n" + safeContext + "\n\nUser question:\n" + safeQuestion + "\n";
    }

    private static String formatLocation(RankedChunk chunk) {
        String path = Objects.requireNonNullElse(chunk.filePath(), "unknown");
        Integer start = chunk.startLine();
        Integer end = chunk.endLine();
        if (start == null) {
            return path;
        }
        if (end != null && !end.equals(start)) {
            return path + ":" + start + "-" + end;
        }
        return path + ":" + start;
    }
}
