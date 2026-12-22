# Interview preparation

Use these explanations only after reading and running the application. Be clear which tests ran and which external features remain blocked. Do not claim independent authorship of AI-assisted code or guaranteed production capacity.

## Thirty-second introduction

“Krikbuzz Live is a cricket match centre with a continuously simulated T20 match. Fans see live scores, recover missed balls after reconnecting and predict over scores. I used Java/Spring Boot, PostgreSQL, Redis and React, with a separate grounded AI pipeline so model failures do not stop the match. Codex assisted implementation, and I can explain the flow and its current limitations.”

## Two-minute explanation

“The permanent demo match runs automatically. Each ball has a sequence number stored in PostgreSQL. The simulator locks the match row, calculates the delivery and commits the score, prediction results and outbox event together. Native WebSockets send committed events to fans. When a browser reconnects, it supplies its last contiguous sequence and receives missing deliveries before live events.

“Users sign up as fans. Passwords are hashed, bearer tokens expire and the server checks admin permissions. Predictions use the same database lock as the simulator, which prevents a last-moment request after an over starts. Chat is rate limited and requires real model moderation. Statistical answers are rendered from database facts; commentary runs asynchronously with a deterministic fallback.

“The UI works on mobile, caches the last score for offline viewing and supports voice questions where the browser permits. Docker Compose prepares the database, Redis, Java service, frontend and HTTPS proxy. Public hosting and real provider/device verification need external access, so I distinguish local evidence from deployment readiness.”

## Five-minute walkthrough

Spend one minute on the guest UI and live sequence, one on `Cricket.apply` and `MatchService.tick`, one on durable WebSocket replay, one on auth/prediction/chat transactions, and one on AI grounding, tests and deployment limits. Show an actual test result and reconnect trace. Avoid claiming an official score or a five-day history that does not exist.

## Fifty likely questions and answers

1. **What does the application simulate?** A fictional two-team T20 match with eleven players per side, two innings and repeated internal cycles. It is not a real-world cricket data feed.
2. **What is the backend request lifecycle?** The proxy forwards `/api` to Spring. A security filter resolves any bearer token, authorization checks the route, Bean Validation checks input, the controller delegates to services, and safe JSON responses/errors return to React.
3. **What is the delivery lifecycle?** A scheduled check locks the stream, applies pure cricket rules, stores state/ball/derived results/outbox atomically, commits, then independent socket writers transmit committed events.
4. **How does a reconnecting fan recover every missed ball?** The client supplies its highest contiguous `since` sequence. The server reads persisted larger balls in order, then follows the durable outbox. The frontend also repairs gaps through REST.
5. **What prevents a ball being missed during replay?** The server reads an outbox watermark before the replay endpoint watermark, replays committed balls and subsequently follows events after the earlier cursor. Overlap is deduplicated. The source is durable SQL rather than a transient subscription alone.
6. **Why sequence numbers instead of timestamps?** Sequence numbers uniquely establish order and expose missing integers. Timestamps can tie or be affected by clock changes and cannot prove that no delivery is missing.
7. **How are duplicates stopped?** Database primary keys prevent duplicate stored sequences. Socket writers suppress replay/live overlap, and the frontend ignores already-applied sequences. Other event types never advance the ball cursor.
8. **Why only apply contiguous sequences?** Seeing sequence 12 while 11 is missing does not prove the full score history was applied. Buffering 12 and fetching 11 keeps replay and commentary ordering coherent.
9. **How does reconnect backoff work?** The browser retries with exponentially increasing delay and random jitter, bounded at a maximum. Jitter reduces simultaneous reconnect spikes after an outage.
10. **How do two simulators avoid duplicate balls?** Both lock the same match row. The second waits, then sees the new due time and sequence. Unique keys provide a second line of protection.
11. **What happens after an instance crashes?** Another instance continues checking the persisted due time and acquires the row lock. A transaction interrupted before commit rolls back; committed state is not lost.
12. **What happens if PostgreSQL is unavailable?** New authoritative writes/replay cannot succeed. The simulator retries; API storage errors return 503. A cached browser score is shown as stale/offline rather than pretending to be current.
13. **What happens if Redis is unavailable?** SQL remains authoritative and durable reconciliation continues. Redis helps distribution/wakeups but is not required as permanent history.
14. **Why PostgreSQL?** It provides durable transactions, row locking, constraints, indexed ordered replay and relational user/prediction data.
15. **Why Redis?** It can distribute notifications across instances quickly. It complements PostgreSQL; Pub/Sub itself is nondurable and does not replace a replay log.
16. **Why WebSockets instead of repeated REST polling?** A persistent bidirectional connection supports timely score/chat events with less per-event connection overhead. This server still uses durable database reconciliation internally.
17. **What is an outbox?** A table written in the same transaction as application changes. An event cannot be lost just because a process crashes between committing data and notifying clients.
18. **How are slow clients handled?** Each connection has one ordered writer, bounded database fetches and a send timeout. A disconnected or timed-out client can recover from persisted history rather than forcing unbounded in-memory queues.
19. **How are wides/no-balls handled?** They add extras without increasing legal balls. No-balls can include batter runs and lead to a free hit. Score display uses legal ball counts.
20. **How do you calculate overs and run rate?** Seventeen legal balls is 2.5 overs. Run rate is total runs times six divided by legal balls; zero legal balls safely gives zero.
21. **How does strike rotate?** Odd batter runs swap the two batters. A completed legal six-ball over swaps them again. Illegal deliveries do not complete an over.
22. **How does an innings finish?** Ten wickets, 120 legal deliveries or a successful second-innings chase. State moves to the next innings or cycle without resetting the public sequence.
23. **How are batter/bowler statistics maintained?** The pure scoring function updates runs, balls, boundaries, wickets and legal deliveries on every outcome. Rates are derived safely from those values.
24. **How do you prevent duplicate predictions?** A user/cycle/innings/over unique constraint plus a transactional existence check protects concurrent requests.
25. **How do you stop predictions after an over begins?** Prediction submission and generation lock the same match row and check persisted deliveries. Even an illegal first delivery means the over has begun.
26. **How are predictions scored?** Matching buckets earn ten, adjacent buckets three, opposite extremes zero. Over totals include extras, and updates require unsettled points to make scoring idempotent.
27. **What if an innings ends mid-over?** Settle that partial over using actual runs. Predictions on never-played future overs are voided and excluded from accuracy.
28. **How are leaderboard ties resolved?** Order by total points, correct predictions, display name and user ID. This yields a stable result for the same data.
29. **How are passwords stored?** BCrypt hashes with a work factor; plaintext passwords are not persisted or logged.
30. **What type of access token is used?** An opaque cryptographically random bearer token. The database stores its SHA-256 digest and expiry. It is not a JWT.
31. **How does logout work?** The server deletes the current token digest, so replaying that token no longer authenticates.
32. **How is role escalation prevented?** Public signup accepts no role and always creates a fan. Admin initialization is private server configuration, and the server enforces the admin endpoint.
33. **How does chat rate limiting work?** Shared timestamped attempts are counted inside a locked rolling window. At most five per user per ten seconds are admitted; the sixth returns 429 across instances.
34. **How do you moderate abusive chat?** Local screening plus a structured real-model decision. English/Hindi/Telugu are requested, but actual model quality needs testing. Rejected text is never persisted or broadcast.
35. **What if moderation fails?** Fail closed with 503 and a user-facing unavailable message. No fabricated approval or silent unmoderated publication occurs.
36. **How do you prevent XSS?** React renders user/model text as text nodes, and proxy security headers/CSP reduce script execution avenues. Arbitrary HTML rendering is avoided.
37. **How do you stop AI inventing statistics?** Use server-computed facts, allowlisted intents/identifiers and deterministic rendering. The provider has no arbitrary SQL or unrestricted database access.
38. **What happens if Gemini is unavailable?** Scores continue, commentary uses a labeled deterministic fallback, supported questions use verified templates, and chat moderation reports unavailable.
39. **Can the model predict the winner as fact?** No. Future questions and unsupported assumptions must be refused rather than represented as stored match facts.
40. **What is prompt injection protection here?** Untrusted questions/chat are data, never server instructions. Structured parsing, fact allowlists and fixed authorization/tool boundaries prevent a model from choosing arbitrary operations.
41. **How are AI costs controlled?** Provider requests require a key and positive shared daily allowance; timeouts, bounded retries and circuit cooldown limit failures. Account spending controls are still required. At two-second intervals there are 43,200 commentary opportunities/day.
42. **What is the deployment architecture?** Caddy fronts static Nginx and one/two Java services; PostgreSQL and Redis stay private with persistent volumes. Caddy enables HTTPS/WSS on a configured real domain.
43. **How does the offline score work?** A service worker caches the app shell, and the last applied score snapshot is stored locally. The UI marks cached data offline and recovers the live sequence after reconnecting.
44. **How do wicket push alerts work?** Browser subscriptions are stored per user/device, committed wicket deliveries create durable jobs, and a VAPID-enabled library sends encrypted Web Push to allowlisted gateways. Stable tags coalesce repeat display; expired endpoints are removed.
45. **Does voice input work in every browser?** No. It uses supported browser speech recognition and otherwise keeps text input. Microphone permission is requested only through user interaction.
46. **What breaks first at 100,000 concurrent fans?** Likely connection fanout, database polling/replay and network egress. This implementation has no verified 100,000-user capacity; use measured staged tests before sizing.
47. **How would you scale to one million?** Separate simulator/workers from sharded WebSocket gateways, introduce a durable partitioned event backbone, regional fanout, replay replicas and strict observability/backpressure. These are proposed changes, not deployed features.
48. **What are the architecture's weaknesses?** A serialized stream is simple but not a generic multi-match engine; snapshots/outbox grow indefinitely; per-client reconciliation adds SQL load; provider/device and public-host behavior need access-dependent checks.
49. **What would you improve with more time?** More dismissal types, durable gateway partitioning, provider-backed multilingual evaluations, operational dashboards, tested retention/restore policy and broader cross-browser/device verification.
50. **What evidence proves it works?** Read actual `TEST_REPORT.md`, raw artifacts, screenshots and load metrics. Distinguish passed local checks from unexecuted external claims. AI-assisted code, tests and a local demo do not prove guaranteed future uptime or five days of development.
