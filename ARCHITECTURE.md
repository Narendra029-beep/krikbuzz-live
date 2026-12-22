# Architecture

Krikbuzz Live is a continuously simulated, fictional T20 match stream. The permanent public identifier is `demo`; internal cycles separate completed matches without resetting delivery sequence numbers. PostgreSQL is the source of truth. Redis distributes wake-up notifications; durable database reconciliation repairs missed notifications.

```mermaid
flowchart LR
 Browser[React browser / offline shell] <-->|HTTPS / WSS| Proxy[Caddy]
 Proxy --> Web[Static frontend]
 Proxy --> API[Spring Boot instances]
 API --> PG[(PostgreSQL)]
 API <--> Redis[(Redis Pub/Sub)]
 AI[Bounded background AI worker] --> PG
 AI --> Gemini[Gemini API]
 API --> AI
 Push[Wicket push worker] --> PG
 Push --> Gateway[Browser Web Push gateway]
 Gateway --> Browser
```

## Data model

```mermaid
erDiagram
 USERS ||--o{ AUTH_TOKENS : authenticates
 USERS ||--o{ PREDICTIONS : submits
 USERS ||--o{ CHAT_MESSAGES : writes
 USERS ||--o{ PUSH_SUBSCRIPTIONS : owns
 PUSH_SUBSCRIPTIONS ||--o{ PUSH_JOBS : receives
 MATCHES ||--o{ MATCH_CYCLES : contains
 MATCHES ||--o{ BALLS : sequences
 MATCHES ||--o{ EVENT_OUTBOX : commits
 MATCH_CYCLES ||--o{ PREDICTIONS : scopes
 MATCH_CYCLES ||--o{ INNINGS_SUMMARIES : summarizes
 BALLS ||--|| COMMENTARY_JOBS : enriches
 TEAMS ||--o{ PLAYERS : contains
```

The current match state is a persisted JSON snapshot; delivery columns support replay and statistical queries. Player/team metadata is normalized. Innings are represented by cycle plus innings number, rather than a redundant standalone innings table. Prediction points and actual bucket live on the prediction row; a separate result table is unnecessary for the one-result relationship.

## Delivery transaction

```mermaid
sequenceDiagram
 participant Timer
 participant MatchService
 participant PostgreSQL
 participant Fanout
 participant Browser
 Timer->>MatchService: tick every 200ms
 MatchService->>PostgreSQL: lock permanent match row FOR UPDATE
 MatchService->>MatchService: due? generate delivery using pure Cricket logic
 MatchService->>PostgreSQL: insert ball, score over, update state, insert outbox/job
 MatchService->>PostgreSQL: commit
 Fanout->>PostgreSQL: read committed outbox in ID order
 Fanout->>Browser: native JSON events
```

Each instance checks the persisted due time under the same row lock. Only one can generate a due delivery. A failed transaction rolls back both sequence increment and all derived writes. The simulator does not call Gemini or push gateways.

## Replay and reconnect

Ball sequence is per permanent stream; outbox IDs order all event kinds. A native connection supplies `matchId` and `since`. Server-side ordered writers reconcile persisted deliveries and follow durable events. Frontend code keeps a highest contiguous sequence, discards repeats, repairs gaps through `/balls`, and reconnects with jitter. See the implementation in `LiveSocket.java` and `frontend/src/live.ts` for the exact algorithm and queue bounds; the requirement audit records which race cases were exercised.

Timestamps are useful for display, but cannot establish a gap-free order: clocks may tie or move. Sequence numbers provide unambiguous resume cursors. Redis messages are hints, never permanent storage. Polling the durable outbox repairs Redis outages. Ball history is retained across cycles and restarts.

## Predictions

```mermaid
sequenceDiagram
 participant Fan
 participant API
 participant DB
 Fan->>API: POST innings/over/bucket
 API->>DB: lock same match row as simulator
 API->>DB: check cycle and whether over has any deliveries
 API->>DB: unique insert
 API-->>Fan: created or conflict
```

An illegal first delivery locks an over too. Innings/over values are one-based. Only the eligible upcoming over is accepted. A unique user/cycle/innings/over constraint prevents simultaneous duplicate submissions. Finishing an over scores pending predictions once; updates require `points IS NULL`. A partial final over is scored using all actual runs, including extras. Predictions for future unplayed overs are voided using points `-1`, excluded from accuracy and totals.

## Moderation and grounding

Authenticated chat first passes a shared rolling-window limiter, local screening, then real structured model moderation. Provider unavailability fails closed with HTTP 503. Only approved messages are persisted and emitted. Rendering uses React text nodes.

Ask the Match uses allowlisted deterministic statistical facts from a consistent database snapshot. The provider may select fact identifiers; the server renders verified values. It cannot run SQL. Commentary starts with a deterministic delivery template and is enriched asynchronously through durable jobs. Fallback output is identified internally. A default-zero provider request allowance prevents accidental paid calls. A key and explicitly permitted quota are required to enable provider traffic.

## Security and recovery

Opaque random bearer tokens are stored only as SHA-256 hashes, expire, and can be revoked on logout. BCrypt hashes passwords. Public signup always creates a fan. Admin initialization is environment-driven; no admin credentials are committed. Row locks and uniqueness are cross-instance safeguards. Database errors return unavailable responses; simulation retries later.

Push subscriptions are authenticated, endpoint hosts allowlisted, and browser keys validated. Durable per-subscription cursors create wicket jobs; retries are bounded. Expired endpoints are removed. Gateway acceptance and user-visible delivery are different; retries can repeat a transport request after an ambiguous timeout, so a stable notification tag coalesces the same wicket.

## Trade-offs and scale

One global stream row is intentionally serialized: one ball every two seconds does not need distributed consensus. JSON snapshots simplify recovery but increase storage and couple state serialization to code. Replay currently returns full requested history without silent truncation; very old cursors can be expensive. Operational retention or explicit paginated replay would require a contract extension.

At 100,000 fans, broadcasting/replay connections and network egress become the first likely limits. Separate simulation, AI workers and WebSocket gateways; use a durable partitioned broker for event distribution, bounded fanout shards, read replicas for history, connection quotas, staged load tests, and metrics. Redis Pub/Sub alone cannot guarantee delivery. At one million fans, geographically distributed gateways and a resume protocol backed by durable regional logs would be needed. These are design proposals, not measured capacities of this implementation.

See `TEST_REPORT.md` and `PERFORMANCE_REPORT.md` for actual executed evidence. Public hosting, real provider behavior and browser push delivery require access that was not supplied during initial implementation.
