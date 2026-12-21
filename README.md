# KrikBuzz Live: real-time cricket match centre with AI

Java 17 / Spring Boot 3 backend, React + Vite + Tailwind frontend, MySQL, Redis, Groq and Cloudflare Workers AI.
An always-on demo match (`demo`) is simulated by the backend, so the app is live without any browser open.

## Verified results

| Test | Result |
|---|---|
| Backend automated tests | 81 passed |
| Frontend automated tests | 3 passed |
| Frontend dependency audit | 0 vulnerabilities |
| Public WebSocket clients | 50/50 |
| Public deliveries | 950 |
| Average public latency | 160.90 ms |
| Maximum public latency | 529 ms |
| Missing or duplicate balls | 0 |
| Replayed messages | 125 |
| Live AI commentary | 14/14 |
| Two-instance Redis scaling | Passed locally |

See SUBMISSION.md for detailed test results.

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
| Bonus: Push notifications on wicket | Implemented with VAPID; browser delivery verification pending |
| M7 Responsive UI, error states and accessibility | Implemented |

### Known simplifications (deliberate)
- `prediction_scores` is merged into `predictions` (points, actual_runs, scored_at columns).
- No separate `innings`, `players` tables; players are names stored on each ball.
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

## AI configuration

Cloudflare Workers AI is preferred for ball commentary.
Groq handles interactive AI requests with Cloudflare fallback.
Configure CF_ACCOUNT_ID, CF_API_TOKEN and CF_MODEL privately.
Redis tracks shared AI quota usage.

AI responses use validated match facts.
Deterministic fallback keeps the live feed responsive.

## AI usage log

Claude assisted with the initial project scaffold.
ChatGPT assisted with debugging, security, contract tests,
WebSocket recovery, AI grounding, push notifications,
mobile accessibility and documentation.
The author executed tests and configured deployments.

## Hosted Demo

- Live application: https://krikbuzz-live-zeta.vercel.app/
- Backend API: https://krikbuzz-live-production-c2771766.up.railway.app/
- Submission details: [SUBMISSION.md](SUBMISSION.md)
