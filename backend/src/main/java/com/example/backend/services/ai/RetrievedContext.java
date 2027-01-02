package com.example.backend.services.ai;

import java.util.List;

import com.example.backend.dto.CitationDto;
import com.example.backend.services.ai.HybridCodeRetriever.RankedChunk;

public record RetrievedContext(
        List<CitationDto> citations,
        String contextText,
        List<RankedChunk> chunks,
        double topScore) {

    public RetrievedContext(List<CitationDto> citations, String contextText) {
        this(citations, contextText, List.of(), 0.0);
    }
}
