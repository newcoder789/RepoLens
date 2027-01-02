# RepoLens Offline RAG Evaluation Report

- **Repository ID:** `4559b71a-7096-4711-95cf-c90522fd0b87`
- **Total Queries:** 36 (30 answerable + 6 unanswerable)
- **RRF Confidence Gate (`rag.min-score`):** 0.016
- **Vector Confidence Gate (`rag.min-vector-score`):** 0.74

## 1. Baseline (Before Fixes)

| Mode | Recall@5 | MRR | nDCG@5 | True Abstention |
| --- | ---: | ---: | ---: | ---: |
| vector_only | 0.7472 | 0.7278 | 0.6945 | 0.00% |
| lexical_only | 0.0000 | 0.0000 | 0.0000 | 100.00% |
| hybrid_rrf | 0.7194 | 0.7278 | 0.6789 | 0.00% |

- Baseline Hybrid vs. Vector: **0 wins / 2 losses (`Q07`, `Q24`) / 28 ties**; `Q31`/`Q32` abstention **FAIL**.

## 2. Root-Cause Diagnosis

1. **Strict `AND` FTS query (`websearch_to_tsquery`):** Multi-word questions required every English stopword to appear in a single chunk, returning `0` lexical rows.
2. **Doc & skill pollution:** `.agents/skills/shadcn/*.md`, `README.md`, and `DEPLOYMENT.md` matched broad terms and outranked `.java` / `.ts` source files.
3. **Abstention & cutoff calibration:** `rag.min-score = 0.02` caused false abstentions on single-leg rank-1 hits (`0.0164`), and `HYBRID_TOP_K = 6` trailed `TOP_K_CHUNKS = 8`.

## 3. Changes Applied

- **`HybridCodeRetriever.java`:** Switched to `buildCodeTsQuery` (`to_tsquery('simple', 't1 | t2 ...')` + `ts_rank_cd`) and added `pathScoreMultiplier` (`0.20x` for `.agents/`, `0.65x` for unreferenced `.md` docs).
- **`RagSettings.java`:** Aligned `HYBRID_TOP_K = 8` with `TOP_K_CHUNKS = 8`.
- **`application.properties` & `ChatService.java`:** Calibrated `rag.min-score = 0.016` and `rag.min-vector-score = 0.74`.
- **`RagEvaluationTest.java`:** Separated Recall@5 vs. MRR Win/Loss/Tie, plus False Abstention (`Q01`–`Q30`) vs. True Abstention (`Q31`–`Q36`) confusion metrics.

## 4. Updated Results (After Fixes)

### Overall Comparison

| Mode | Recall@5 | Precision@5 | Hit@1 | MRR | nDCG@5 | Avg (ms) | P50 (ms) | P95 (ms) | False Abstain (Q01-30) | True Abstain (Q31-36) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| vector_only | 0.7472 | 0.2611 | 0.6000 | 0.7278 | 0.6945 | 990.6 | 948.7 | 1322.6 | 10.00% | 33.33% |
| lexical_only | 0.4333 | 0.1150 | 0.1000 | 0.2339 | 0.2759 | 43.2 | 24.4 | 159.4 | 0.00% | 16.67% |
| hybrid_rrf (1.0:1.0) | 0.7472 | 0.2428 | 0.6333 | 0.7306 | 0.6755 | 1033.1 | 998.5 | 1285.2 | 0.00% | 0.00% |
| hybrid_weighted_rrf (1.0:0.6) | 0.7472 | 0.2606 | 0.6667 | 0.7611 | 0.7027 | 1016.2 | 994.9 | 1215.2 | 0.00% | 0.00% |
| hybrid_weighted_rrf (1.0:0.3) | 0.7583 | 0.2789 | 0.7333 | 0.8000 | 0.7330 | 1094.1 | 990.2 | 1806.7 | 0.00% | 0.00% |

### Per-Category Breakdown (Vector vs. Hybrid RRF)

| Category | Queries | Vector Recall@5 | Hybrid Recall@5 | Vector MRR | Hybrid MRR | Vector nDCG@5 | Hybrid nDCG@5 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| exact_symbol | 9 | 0.8889 | 0.8889 | 0.8333 | 0.7778 | 0.8342 | 0.7980 |
| conceptual | 8 | 0.6250 | 0.6250 | 0.5000 | 0.5417 | 0.5252 | 0.5525 |
| multi_file | 8 | 0.5521 | 0.5521 | 0.6667 | 0.8542 | 0.5155 | 0.5664 |
| config_docs | 5 | 1.0000 | 1.0000 | 1.0000 | 0.7500 | 1.0000 | 0.8264 |

### Win / Loss / Tie Analysis (Hybrid RRF vs. Vector-only)

- **Recall@5:** Wins: **0** | Losses: **0** | Ties: **30**
- **MRR (Rank Order):** Wins: **6** | Losses: **6** | Ties: **18**

### Citation & Abstention Spot Checks (`hybrid_rrf (1.0:1.0)`, `-Deval.judge=true`)

| ID | Category | Citations Present | Expected Path Covered | Abstention Correct |
| --- | --- | :---: | :---: | :---: |
| Q01 | exact_symbol | PASS | PASS | PASS |
| Q02 | exact_symbol | PASS | N/A | PASS |
| Q03 | exact_symbol | PASS | PASS | PASS |
| Q04 | exact_symbol | PASS | PASS | PASS |
| Q05 | exact_symbol | PASS | PASS | PASS |
| Q31 | unanswerable | PASS | N/A | FAIL |
| Q32 | unanswerable | PASS | N/A | FAIL |

## 5. Key Takeaway (Before vs. After Delta)

| Metric | Vector-only | Hybrid (1.0:1.0) | Hybrid Weighted (1.0:0.3) | Best vs. Vector |
| --- | ---: | ---: | ---: | ---: |
| Recall@5 | 0.7472 | 0.7472 | 0.7583 | +0.0111 |
| Precision@5 | 0.2611 | 0.2428 | 0.2789 | +0.0178 |
| Hit@1 | 0.6000 | 0.6333 | 0.7333 | +0.1333 |
| MRR | 0.7278 | 0.7306 | 0.8000 | +0.0722 |
| nDCG@5 | 0.6945 | 0.6755 | 0.7330 | +0.0385 |
| Avg Latency (ms) | 990.6 | 1033.1 | 1094.1 | +103.5 |
| P95 Latency (ms) | 1322.6 | 1285.2 | 1806.7 | +484.1 |
| False Abstention (Q01-30) | 10.00% | 0.00% | 0.00% | -10.00% |
| True Abstention (Q31-36) | 33.33% | 0.00% | 0.00% | -33.33% |
| Lexical-Only Recall@5 | — | — | 0.4333 (lexical_only) | +0.4333 vs baseline |
