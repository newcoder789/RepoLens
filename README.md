# RepoLens

**Repository-aware RAG with grounded source citations.**  
Connect your GitHub account, index any public or private repository into PostgreSQL `pgvector`, and stream technical answers cited to exact file paths.

---

## Architecture

```mermaid
flowchart LR
    UI["Next.js App Router\n(TanStack Query + Tailwind + shadcn/ui)"]
    API["Spring Boot API\n(Spring Security OAuth2 + Spring AI)"]
    GH["GitHub REST API\n(OAuth2 + Repo Trees/Files)"]
    DB[("PostgreSQL 16 + pgvector\n(Relational + HNSW Vectors)")]
    LLM["OpenAI-Compatible LLM\n(OpenRouter / Groq + Embeddings)"]

    UI -->|"Session Cookies + REST + SSE"| API
    API -->|"Fetch Repos & Trees"| GH
    API -->|"JPA + VectorStore (1536/768-dim)"| DB
    API -->|"Embeddings & Streaming Chat"| LLM
```

---

## Engineering Highlights

- **Asynchronous Repository Indexing:** `POST /api/repos/{id}/index` returns `202 Accepted` immediately while `IndexingService.indexAsync` runs on a dedicated `indexingExecutor` thread pool (`PENDING → INDEXING → READY`). The frontend polls `/api/repos/{id}/status` via TanStack Query's conditional `refetchInterval`.
- **Metadata-Filtered RAG Retrieval:** `CodeChunker` tags every chunk with `repositoryId`, `filePath`, and `language` metadata. At query time, `CodeContextRetriever` enforces a `FilterExpressionBuilder` equality filter on `repositoryId` before running `pgvector` HNSW cosine similarity search, preventing cross-repo context leakage.
- **SSE Token Streaming + Grounded Citations:** `ChatController` streams LLM tokens over `SseEmitter` (`TEXT_EVENT_STREAM_VALUE` with `X-Accel-Buffering: no`) via `ChatStreamHandler`, persisting the final assistant message and `CitationDto` references to PostgreSQL.
- **Encrypted Token Storage & OAuth2:** GitHub OAuth2 tokens are encrypted at rest via `CryptoConfig` and scoped to `REPOLENS_SESSION` (`HttpOnly`, `SameSite=Lax` locally / `SameSite=None; Secure` in production).
- **Cold-Start Resilience:** Includes a lightweight `/api/health` liveness endpoint, Neon-tuned HikariCP pooling (`minimum-idle=0`), and a frontend `BackendWakeBanner` with a 60-second countdown and automatic `/api/health` recovery polling.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| **Frontend** | Next.js 16 (App Router), TypeScript, Tailwind CSS v4, shadcn/ui, TanStack Query |
| **Backend** | Java 17, Spring Boot 4.2, Spring Security (OAuth2 Client), Spring Data JPA, Spring AI |
| **Database** | PostgreSQL 16 + `pgvector` (HNSW + `COSINE_DISTANCE`) |
| **AI Providers** | OpenAI-compatible chat & embeddings (OpenRouter / Groq / Gemini via config) |

---

## Local Development

### Prerequisites
- Docker & Docker Compose
- Java 17+
- Node.js 20+
- A [GitHub OAuth App](https://github.com/settings/developers) with callback URL `http://localhost:8080/login/oauth2/code/github`

### 1. Start PostgreSQL (`pgvector`)
```powershell
docker compose up -d
```
Postgres runs on `localhost:5433` (`repolens` database) with `vector`, `hstore`, and `uuid-ossp` initialized via `docker/postgres/init-extensions.sql`.

### 2. Start the Spring Boot Backend
Set your environment variables and launch:
```powershell
cd backend
$env:GITHUB_CLIENT_ID="your_github_client_id"
$env:GITHUB_CLIENT_SECRET="your_github_client_secret"
$env:OPENROUTER_API_KEY="your_api_key"
.\mvnw.cmd spring-boot:run
```
Backend listens on `http://localhost:8080`.

### 3. Start the Next.js Frontend
```powershell
cd client
npm install
npm run dev
```
Open `http://localhost:3000` and sign in with GitHub.

---

## Deployment

See [DEPLOYMENT.md](./DEPLOYMENT.md) for the **$0/month production setup** (Vercel Hobby + Render Free Docker + Neon Free Postgres `pgvector`).
