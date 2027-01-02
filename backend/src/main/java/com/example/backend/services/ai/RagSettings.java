package com.example.backend.services.ai;

public final class RagSettings {
    /** How many code chunks to fetch in baseline vector-only mode. */
    public static final int TOP_K_CHUNKS = 8;

    /** How many candidates to fetch per retrieval leg in hybrid mode. */
    public static final int HYBRID_CANDIDATE_K = 20;

    /** Final number of merged chunks returned after Reciprocal Rank Fusion. */
    public static final int HYBRID_TOP_K = 6;

    /** RRF smoothing constant k in score = sum(1.0 / (k + rank)). */
    public static final int RRF_K = 60;

    /** Deterministic fallback when retrieved chunks are empty or below confidence threshold. */
    public static final String INSUFFICIENT_CONTEXT_FALLBACK =
            "I don't have enough indexed context in this repository to answer that accurately.";

    /** Max time (ms) to keep an SSE stream open while the model is responding. */
    public static final long STREAM_TIMEOUT_MS = 180_000L;

    /**
     * Metadata key stored on each embedded document (must match
     * {@link com.example.backend.services.indexing.CodeChunker}).
     */
    public static final String METADATA_REPO_ID = "repoId";

    private RagSettings() {
    }
}
