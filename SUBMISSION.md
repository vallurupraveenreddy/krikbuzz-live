# KrikBuzz Live — Hackathon Submission

## Project Links

- Website: https://krikbuzz-live-zeta.vercel.app/
- Backend: https://krikbuzz-live-production-c2771766.up.railway.app/
- Repository: https://github.com/vallurupraveenreddy/krikbuzz-live

## Features

- Live simulated cricket scores and ball-by-ball commentary
- Real-time WebSocket streaming with reconnect and replay
- Distributed Redis-based event broadcasting
- JWT authentication and role-based authorization
- Over predictions and automatic scoring
- Live leaderboard
- Fan chat with moderation and rate limiting
- AI commentary, match questions and innings summaries
- AI quota management and deterministic fallback
- Match statistics and visualization
- Voice-enabled match assistant
- PWA offline support
- VAPID wicket push notifications
- Administrator simulation controls

## Technology Stack

React, Vite, Java 17, Spring Boot, MySQL, Redis,
WebSockets, JWT, Groq and Cloudflare Workers AI, Docker, Railway and Vercel.

## Verified Test Results

| Test | Result |
|---|---|
| Backend automated tests | 81 passed |
| Frontend automated tests | 3 passed |
| Distributed authentication | 10 passed |
| Prediction runtime tests | 18 passed |
| Chat runtime tests | 19 passed |
| WebSocket concurrent clients | 50 connected |
| WebSocket deliveries | 1,000 |
| Average observed latency | 27.12 ms |
| Maximum observed latency | 58 ms |
| Duplicate events | 0 |
| Sequence gaps | 0 |
| Reconnection replay | Passed |
| Redis outage recovery | Passed |
| Push provider acceptance | Passed |
| Cloud backend health | UP |
| Cloud simulation | Verified |

Distributed and load-test results were measured locally
using two backend instances.

## Public deployment test results

| Test | Result |
|---|---|
| Concurrent WebSocket clients | 50/50 |
| Ball deliveries | 950 |
| Average latency | 160.90 ms |
| Maximum latency | 529 ms |
| Missing or duplicate balls | 0 |
| Replayed messages | 125 |
| Live AI commentary | 14/14 |
| AI innings summary | Verified |
| History continuity | 1100 records |
| Offline scorecard | Verified |


## Limitations

The match uses simulated cricket data rather than a live
external cricket data feed.

External AI usage depends on provider quota. Deterministic
fallback maintains match functionality during rate limits.

The current cloud deployment uses trial resources.
Availability beyond the trial is not guaranteed.

Voice recognition and actual browser notification display
require final browser-level verification.

## Architecture

See ARCHITECTURE.md for system design details.

## Access

Visitors may create a FAN account using the Sign Up page.
Administrator credentials are managed privately and are not
included in the repository.
