# RepoLens — $0 Free-Tier Deployment & Interview Guide

Deploy RepoLens permanently for **$0/month** using:
- **Frontend:** Vercel Hobby (Next.js App Router + TanStack Query)
- **Backend:** Render Free Web Service (Docker, 0.1 CPU, 512 MB RAM — spins down after 15 min idle, ~60s cold start)
- **Database:** Neon Free Postgres (`pgvector` enabled — permanent free tier, scales to zero after 5 min idle)
- **AI APIs:** Groq (`llama-3.3-70b-versatile`) / OpenRouter + Gemini embeddings (`768` dims)

---

## 1. Neon Free Postgres Setup
1. Create a Neon project (`pg16`) and enable extensions in the Neon SQL Editor:
   ```sql
   CREATE EXTENSION IF NOT EXISTS vector;
   CREATE EXTENSION IF NOT EXISTS hstore;
   CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
   ```
2. Copy the **pooled** or direct JDBC connection string (with `sslmode=require`):
   `jdbc:postgresql://<neon-host>/<db>?sslmode=require`

---

## 2. Render Free Web Service (Backend Docker)
Create a **Web Service** pointing to your GitHub repo:
- **Root Directory:** `backend`
- **Runtime:** `Docker` (uses `backend/Dockerfile` with `-Xmx256m -Xms128m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m`)
- **Health Check Path:** `/api/health`

**Render Environment Variables:**
| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `DB_URL` | `jdbc:postgresql://<neon-host>/<db>?sslmode=require` |
| `DB_USERNAME` | `<neon-user>` |
| `DB_PASSWORD` | `<neon-password>` |
| `AI_BASE_URL` | `https://api.groq.com/openai` (or `https://openrouter.ai/api/v1`) |
| `AI_API_KEY` | `<your-groq-or-openrouter-key>` |
| `AI_CHAT_MODEL` | `llama-3.3-70b-versatile` (or `openai/gpt-4o-mini`) |
| `EMBEDDING_DIMENSIONS` | `768` (for Gemini `gemini-embedding-001`) or `1536` |
| `GITHUB_CLIENT_ID` | `<prod-github-oauth-client-id>` |
| `GITHUB_CLIENT_SECRET` | `<prod-github-oauth-client-secret>` |
| `FRONTEND_URL` | `https://<your-app>.vercel.app` |
| `CORS_ALLOWED_ORIGINS` | `https://<your-app>.vercel.app` |
| `TOKEN_ENCRYPTOR_PASSWORD` | `<random-32+-char-secret>` |
| `TOKEN_ENCRYPTOR_SALT` | `<random-hex-salt>` |

> **Important:** In `prod` profile (`application-prod.properties`), `REPOLENS_SESSION` is automatically set with `Secure=true` and `SameSite=None` so cross-domain `credentials: "include"` calls from Vercel to Render succeed.

---

## 3. Vercel Hobby (Frontend)
Import the repo in Vercel with:
- **Root Directory:** `client`
- **Environment Variable:**
  - `NEXT_PUBLIC_API_BASE_URL` = `https://<your-render-service>.onrender.com` (no trailing slash)

---

## 4. GitHub OAuth App (Production)
Create a separate GitHub OAuth App for production:
- **Homepage URL:** `https://<your-app>.vercel.app`
- **Authorization callback URL:** `https://<your-render-service>.onrender.com/login/oauth2/code/github`

---

## 5. Pre-Interview Phone Wake-Up Routine (2–5 Minutes Before)
Render Free spins down after 15 minutes of inactivity (~60s cold start), and Neon wakes in ~1–2s. Do this on your phone before walking into the interview room:
1. **Wake the backend:** Open `https://<your-render-service>.onrender.com/api/health` on your phone browser and wait until you see `{"status":"UP"}`.
2. **Verify your pre-indexed repo:** Open `https://<your-app>.vercel.app/dashboard` (sign in if needed) and confirm at least one sample repo shows **`READY`** (this also wakes Neon Postgres).
3. **Demo:** You're warm and ready—if Render ever sleeps mid-wait, the UI automatically shows a non-blocking **60-second wake-up countdown** and polls `/api/health` until ready.
