# KrikBuzz Live: real-time cricket match centre with AI

Java 17 / Spring Boot 3 backend, React + Vite + Tailwind frontend, MySQL, Redis, Gemini/Groq.
An always-on demo match (`demo`) is simulated by the backend, so the app is live without any browser open.

## Honest status (read this first)

This project was generated in a sandbox that had **no access to Maven Central**, so the Spring backend was
**never compiled or run there**. What was actually verified:

| Area | Verified how |
|---|---|
| Scoring engine, strike rotation, legal balls, over/innings end | 8 unit tests, compiled with javac and run: **pass** |
| Prediction bucket scoring (10 / 3 / 0) | unit test: **pass** |
| Race-safe replay + buffer + duplicate removal (`ClientSession`) | unit test: **pass** |
| Spring backend syntax | javac syntax-only pass: no parse errors. **Full compile NOT done** |
| Spring integration tests (`ApiContractIntegrationTest`) | written, **not run** |
| Frontend | `npm run build` OK, 3 Vitest tests pass. **Not run against a live backend** |
| 50-client load test (`loadtest/ws-load-test.mjs`) | written, **not run** |
| Redis Pub/Sub with two instances | implemented, **not run** |
| AI (Gemini/Groq) | implemented, **not run** (needs your key). Fallbacks cover no-key mode |

**Expect to fix a few compile errors on the first `mvn test`.** Send them to me and I will fix them.

## Feature status

| Requirement | Status |
|---|---|
| M1 Auth + roles (BCrypt, JWT, logout denylist, FAN/ADMIN, seeded admin) | Implemented |
| M2 Scoreboard + data model (balls, seq, legal balls, extras) | Implemented |
| M3 WebSocket `/ws?matchId&since`, replay, backoff reconnect, gap resync | Implemented |
| Simulator (3s tick, always on, leader lock + DB row lock) | Implemented |
| M4 Predictions (lock, 409 duplicate, 423 locked, scoring, leaderboard) | Implemented |
| M5 Chat (REST + WS broadcast, 5/10s limit, 422 moderation) | Implemented |
| M6 AI commentary (async + fallback), Ask the Match (grounded), moderation | Implemented |
| G1 Redis Pub/Sub | Implemented |
| G2 AI innings summary (3 highlights) | Implemented |
| Bonus: Offline PWA (manifest, service worker, cached last scorecard, offline banner) | Implemented |
| Bonus: Voice Ask the Match (Web Speech + typed fallback + read aloud) | Implemented |
| Bonus: Push notifications on wicket | **NOT implemented** (needs web-push + VAPID; do not claim it) |

### Known simplifications (deliberate)
- `prediction_scores` is merged into `predictions` (points, actual_runs, scored_at columns).
- No separate `innings`, `players` or `push_subscriptions` tables; players are names stored on each ball.
- Matches page lists only the demo match; history shows per-innings summaries.
- The frontend refetches `/state` after each ball. Fine for 50 clients, a cache or pushing state over WS is the next step at scale.

## Run locally
```
docker compose up -d                       # MySQL + Redis
cp .env.example .env                       # export these variables, or set them in your IDE
cd backend && mvn spring-boot:run          # Flyway creates the schema automatically
cd frontend && cp ../.env.example .env && npm install && npm run dev   # http://localhost:5173
```
Test logins: sign up in the UI (FAN). Admin = `ADMIN_EMAIL` / `ADMIN_PASSWORD` from your env.

## Tests
```
cd backend && mvn test
cd frontend && npm test
node loadtest/ws-load-test.mjs ws://localhost:8080 40
```

## API
`GET /api/health` | `POST /api/auth/signup|login|logout` | `GET /api/matches` | `GET /api/matches/{id}/balls?since=`
`WS /ws?matchId=&since=` | `POST /api/matches/{id}/predictions` | `GET /api/matches/{id}/leaderboard`
`POST|GET /api/matches/{id}/chat` | `POST /api/matches/{id}/ask` | `POST /api/matches/{id}/simulate` (ADMIN)
Extras: `/state`, `/stats`, `/summaries`, `/predictions/mine`, `/api/users/me`, `/api/admin/overview`.

## Deploy
- **Frontend (Vercel)**: root `frontend`, set `VITE_API_URL=https://<backend>` and `VITE_WS_URL=wss://<backend>`.
- **Backend (Render/Railway)**: Docker, root `backend`, health check `/api/health`, set all env vars from `.env.example`;
  `CORS_ORIGINS` must contain your Vercel URL. **Use an always-on plan**: free tiers sleep and stop the simulator.
- **MySQL**: Railway/Aiven/PlanetScale-compatible MySQL. **Redis**: Upstash (`rediss://`).

## AI usage log
Generated with Claude (Anthropic) from the project brief; architecture, code and tests reviewed by the author. Fill in your own edits here.

## Hosted Demo

- Live application: https://krikbuzz-live-zeta.vercel.app/
- Backend API: https://krikbuzz-live-production-c2771766.up.railway.app/
- Submission details: [SUBMISSION.md](SUBMISSION.md)
