package com.example.backend.services.indexing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.backend.services.ai.RagSettings;

@Component
public class CodeChunker {
    private final TokenTextSplitter splitter;
    private final CodeFileFilter fileFilter;

    public CodeChunker(
            @Value("${app.indexing.chunk-size:800}") int chunkSize,
            CodeFileFilter fileFilter) {
        // Spring AI splits by tokens; ~4 characters per token is a reasonable default for code.
        int chunkTokens = Math.max(50, chunkSize / 4);

        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(chunkTokens)
                .build();
        this.fileFilter = fileFilter;
    }

    public List<Document> chunkFile(String repoId, String filePath, String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }

        String language = fileFilter.detectLanguage(filePath);
        String header = "// File: " + filePath + "\n";

        Document source = new Document(header + content, baseMetadata(repoId, filePath, language));
        List<Document> split = splitter.apply(List.of(source));

        List<Document> result = new ArrayList<>(split.size());
        int searchFrom = 0;

        for (int i = 0; i < split.size(); i++) {
            Document chunk = split.get(i);
            String chunkText = chunk.getText() == null ? "" : chunk.getText();
            String body = chunkText.startsWith(header)
                    ? chunkText.substring(header.length())
                    : chunkText;

            int[] range = locateLineRange(content, body, searchFrom);
            int startLine = range[0];
            int endLine = range[1];
            searchFrom = range[2];

            result.add(withChunkMetadata(chunk, repoId, filePath, language, i, startLine, endLine));
        }

        return result;
    }

    private static int[] locateLineRange(String content, String body, int searchFrom) {
        if (body == null || body.isBlank()) {
            int line = countNewlines(content, 0, Math.min(searchFrom, content.length())) + 1;
            return new int[] { line, line, searchFrom };
        }

        String probe = body.stripLeading();
        if (probe.length() > 80) {
            probe = probe.substring(0, 80);
        }

        int idx = content.indexOf(probe, Math.max(0, searchFrom));
        if (idx < 0) {
            idx = content.indexOf(probe);
        }
        if (idx < 0) {
            int startLine = countNewlines(content, 0, Math.min(searchFrom, content.length())) + 1;
            int bodyLines = countNewlines(body, 0, body.length());
            return new int[] { startLine, startLine + bodyLines, searchFrom };
        }

        int startLine = countNewlines(content, 0, idx) + 1;
        int bodyLines = countNewlines(body, 0, body.length());
        int endLine = startLine + bodyLines;
        int nextSearchFrom = Math.min(content.length(), idx + Math.max(1, probe.length()));
        return new int[] { startLine, endLine, nextSearchFrom };
    }

    private static int countNewlines(String text, int from, int to) {
        int count = 0;
        for (int i = from; i < to; i++) {
            if (text.charAt(i) == '\n') {
                count++;
            }
        }
        return count;
    }

    private static Map<String, Object> baseMetadata(String repoId, String filePath, String language) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put(RagSettings.METADATA_REPO_ID, repoId);
        metadata.put("filePath", filePath);
        metadata.put("language", language);
        return metadata;
    }

    private static Document withChunkMetadata(
            Document chunk,
            String repoId,
            String filePath,
            String language,
            int chunkIndex,
            int startLine,
            int endLine) {
        Map<String, Object> metadata = new HashMap<>(chunk.getMetadata());
        metadata.put(RagSettings.METADATA_REPO_ID, repoId);
        metadata.put("filePath", filePath);
        metadata.put("language", language);
        metadata.put("chunkIndex", chunkIndex);
        metadata.put("startLine", startLine);
        metadata.put("endLine", endLine);
        return new Document(chunk.getText(), metadata);
    }
}
