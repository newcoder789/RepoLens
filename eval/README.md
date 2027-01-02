# RepoLens Offline RAG Evaluation Suite

A strictly offline, opt-in benchmark for evaluating RepoLens retrieval quality, latency percentiles, and low-confidence abstention across **4 retrieval modes**:
1. `vector_only` (`rag.hybrid.enabled=false`)
2. `lexical_only` (PostgreSQL `tsvector` + `GIN` only)
3. `hybrid_rrf` (`rag.hybrid.enabled=true`, 1:1 Reciprocal Rank Fusion)
4. `hybrid_weighted_rrf (1.0:0.6)` (semantic-prioritized RRF ablation)

---

## Architecture

```mermaid
flowchart LR
    Q["eval/queries.json\n(36 Labeled Queries)"]
    T["RagEvaluationTest\n(1 Warm-up + 4 Modes)"]
    R["CodeContextRetriever"]
    V["pgvector HNSW\n(Top 20 Semantic)"]
    L["tsvector GIN\n(Top 20 Lexical)"]
    F["RRF Merger\n1 / (60 + rank)"]
    M["Metrics & Win/Loss\nError Analysis"]
    OUT["eval/results.md\neval/results.json"]

    Q --> T --> R
    R --> V --> F
    R --> L --> F
    F --> M --> OUT
```

---

## Dataset (`eval/queries.json`)

36 labeled queries across 5 categories:
- `exact_symbol` (9): Class/method/component lookups (`ChatPromptBuilder`, `mergeRrf`, `BackendWakeBanner`).
- `conceptual` (8): Architecture & mechanism questions (async indexing, cross-repo isolation, confidence gate).
- `multi_file` (8): End-to-end cross-layer flows (UI → Next.js proxy → Spring Controller → Service → Postgres).
- `config_docs` (5): `application.properties`, `application-prod.properties`, `Dockerfile`, `docker-compose.yml`, `DEPLOYMENT.md`.
- `unanswerable` (6): Negative probes (`shouldAbstain: true`, `expectedFilePaths: []`) testing the `rag.min-score` guardrail without diluting `Recall@5`.

---

## Metrics & Formulas

All retrieval quality metrics are computed over **answerable queries** (`shouldAbstain == false`) using the top $K = 5$ unique retrieved `filePath`s:

- **$\text{Recall@5}$:** Fraction of expected files present in the top 5 results:
  $$\text{Recall@5} = \frac{|\text{Top5} \cap \text{Expected}|}{|\text{Expected}|}$$
- **$\text{Precision@5}$:** Fraction of the top 5 retrieved files that are relevant:
  $$\text{Precision@5} = \frac{|\text{Top5} \cap \text{Expected}|}{|\text{Top5}|}$$
- **$\text{Hit@1}$:** Binary indicator ($1.0$ if the #1 ranked file is in $\text{Expected}$, else $0.0$).
- **$\text{MRR}$ (Mean Reciprocal Rank):** Position of the first relevant file:
  $$\text{MRR} = \frac{1}{|Q|} \sum_{q \in Q} \frac{1}{\text{rank}_q}$$
- **$\text{nDCG@5}$:** Position-weighted ranking quality normalized against the ideal ranking:
  $$\text{DCG@5} = \sum_{i=1}^{\min(5, |\text{Top5}|)} \frac{\text{rel}_i}{\log_2(i + 1)}, \quad \text{nDCG@5} = \frac{\text{DCG@5}}{\text{IDCG@5}}$$
- **Latency (`Avg`, `P50`, `P95` ms):** Measured per query with `System.nanoTime()` after **1 warm-up query** (excluded from stats).
- **Abstention Rate (Unanswerable Queries):** Fraction of negative probes where `chunks.isEmpty() || topScore < rag.min-score`.

---

## How to Run

### Prerequisites
1. Start Postgres (`pgvector`):
   ```powershell
   docker compose up -d
   ```
2. Ensure `OPENROUTER_API_KEY` (or `AI_API_KEY`), `GITHUB_CLIENT_ID`, and `GITHUB_CLIENT_SECRET` are set in your terminal.
3. Have your target repo indexed (`READY`) and copy its UUID from `/chat/<UUID>` or:
   ```powershell
   docker exec -it repolens-postgres psql -U postgres -d repolens -c "SELECT id, full_name FROM repositories;"
   ```

### Run Benchmark
```powershell
cd backend
.\mvnw.cmd test "-Dtest=RagEvaluationTest" "-Deval.repoId=<YOUR_REPO_UUID>"
```

### Run with Optional Citation & Abstention Spot Checks
```powershell
cd backend
.\mvnw.cmd test "-Dtest=RagEvaluationTest" "-Deval.repoId=<YOUR_REPO_UUID>" "-Deval.judge=true"
```

Outputs are written to `eval/results.md` (clean Markdown tables) and `eval/results.json` (full per-query metrics + `WIN`/`LOSS`/`TIE` deltas).

---

## How to Interpret Regressions (Viva / Report Guide)

If **equal-weight `hybrid_rrf` trails `vector_only`** (e.g., `0.6174` vs `0.6553`), inspect the **Win/Loss/Tie** section in `eval/results.md` and `eval/results.json`:
1. **Noisy lexical matches on conceptual queries:** Natural-language words (*"flow"*, *"config"*, *"handle"*) match many unrelated files in `tsvector`, boosting them via equal `1:1` RRF. Compare against `hybrid_weighted_rrf (1.0:0.6)` in the same table—down-weighting lexical RRF preserves exact-symbol wins while protecting conceptual queries.
2. **Candidate pool / final cutoff asymmetry:** Baseline `vector_only` fetches `TOP_K_CHUNKS = 8` chunks while `HybridCodeRetriever` returns `HYBRID_TOP_K = 6` chunks—when 2–3 chunks come from the same file, fewer unique files fit in the top 5. Increasing `HYBRID_TOP_K` or deduplicating per file before truncation fixes this.
3. **CamelCase / snake_case tokenization:** PostgreSQL `'simple'` splits on punctuation/spaces but not camelCase (`ChatPromptBuilder` stays one token). Splitting camelCase into sub-tokens in `search_vector` improves partial-identifier recall.
