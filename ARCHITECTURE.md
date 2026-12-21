# Architecture

```
React (Vercel) --REST--> Spring Boot A --+--> MySQL (source of truth)
     |                                    |
     +--native WS (wss)--> A or B --------+--> Redis (Pub/Sub, rate limit, denylist, leader lock)
                              |
                              +--> Cloudflare Workers AI / Groq (async, never in the ball path)
```

## Ball pipeline
1. `SimulatorService.step()` (one DB transaction): lock match row (`SELECT ... FOR UPDATE`), rebuild innings state from stored balls,
   `InningsState.apply()` computes the result, `BallService.record()` assigns `seq = last_seq + 1`, saves ball + fallback commentary.
2. **After commit**: publish JSON to Redis channel `krikbuzz:events`; every instance's listener hands it to its `WebSocketHub`.
3. Async: `CommentaryService` asks the LLM, updates the stored commentary and broadcasts `{"type":"commentary"}`.

Sequence safety: row lock + `UNIQUE(match_id, seq)`. Duplicate simulator instances cannot create duplicate balls even if the Redis lock fails.

## Reconnect replay (race-safe)
`ClientSession`: (1) register and BUFFER live events, (2) read `seq > since` from MySQL and send, (3) drain buffer skipping `seq <= lastSent`, go live.
A ball committed before the DB read is replayed; one committed after is buffered; one in both is deduplicated by `lastSent`.
Client: tracks `lastSeq`, reconnects with exponential backoff (1s..15s), and if a live `seq` skips ahead it resyncs via `GET /balls?since=`.

## Redis Pub/Sub / scaling
All instances subscribe to one channel. Publisher also receives its own message, so there is one broadcast path (no duplicates).
If Redis publish fails, the instance broadcasts locally. If an instance dies, its clients reconnect to another with `since=lastSeq` and replay from MySQL;
the simulator leader lock (15s TTL) expires and another instance takes over.

## Predictions
Allowed only for `upcoming_over` of the current innings. The submit transaction locks the same match row as ball insertion, so a prediction either
commits before the over's first ball or is rejected with 423. `UNIQUE(user, match, innings, over)` gives 409 on duplicates.
Scoring (`PredictionScorer`): same bucket 10, adjacent 3, else 0; run when an over completes (or the innings ends mid-over).

## AI
- Commentary: ball data only, asynchronous validated AI sentences, fallback text always present.
- Ask the Match: keyword router -> facts from `StatsService` (SQL-derived) -> no facts = refusal without calling AI; AI only rephrases; question is wrapped as untrusted input.
- Moderation: local blocklist, then AI classifier (3s timeout). Configured AI failure: reject temporarily with HTTP 503 (fail-closed). Blocked = HTTP 422.
- Summary: three highlights computed from balls; AI may only reword them (must return exactly 3 lines, else computed text is kept).

## Security
BCrypt; JWT (HS256, `jti`) with Redis denylist on logout; role checks in `SecurityConfig` (simulate = ADMIN, FAN gets 403, anonymous 401);
signup ignores any `role` field; user id always from the token; chat sanitised (tags stripped) and rendered as text; CORS from env; no stack traces to clients.

## Trade-offs / what breaks first at 100k clients
One WS node holds ~10-50k connections at best, so run many nodes behind a WS-aware load balancer. First bottlenecks: (1) per-ball REST `/state` refetch by every client
(push state in the WS event or cache it in Redis), (2) the replay query for very long offline gaps (indexed queries and batched replay), (3) Redis single channel fan-in (shard by match),
(4) match-row lock contention if many matches share one DB.


## Data model

- Users: identity, password hash and FAN or ADMIN role.
- Matches: teams, innings, current state and last sequence.
- Balls: persistent sequenced deliveries and scoring data.
- Predictions: user, match, innings, over, bucket and points.
- Chat messages: match, author, message and timestamp.
- Innings summaries: three match-grounded highlights.
- Push subscriptions and deliveries: wicket notification tracking.

## AI reliability

Cloudflare Workers AI handles commentary.
Groq handles interactive AI requests with Cloudflare fallback.
Redis coordinates provider quotas across instances.
Only validated answers derived from match facts are accepted.

## Deployment verification

The public deployment currently runs one backend instance.
Two-instance Redis scaling was tested locally.
Public testing achieved 50 concurrent clients, 950 deliveries,
zero sequence gaps and a maximum latency of 529 ms.
