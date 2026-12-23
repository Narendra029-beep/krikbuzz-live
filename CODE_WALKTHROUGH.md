# Code walkthrough

Paths below are relative to the repository. Read the classes alongside this guide; method descriptions follow the implementation rather than describing a hypothetical system.

## Backend

| File | Responsibility and key entry points |
|---|---|
| `backend/pom.xml` | Java 21 target, Spring managed dependencies, PostgreSQL/Redis/Flyway, testing and Web Push libraries |
| `LiveApplication.java` | Spring application startup and scheduling configuration |
| `Cricket.java` | Pure scoring domain; `State` persists a match; `apply` handles one outcome; `nextInnings` advances innings/cycles; `points` compares buckets |
| `Simulator.java` | Scheduled `run` invokes transactional delivery generation without AI |
| `MatchService.java` | `initialize` creates permanent demo/rosters; `state` reads/locks stream; `tick` persists delivery and derived events; `score` settles predictions; `balls` returns ordered replay; `leaderboard` aggregates deterministic ranks |
| `Auth.java` | Validated signup/login, BCrypt, random token issuance, hash lookup/revocation and private admin initialization |
| `User.java`, `Users.java` | JPA user entity and repository; public view excludes password hash |
| `Security.java` | Stateless bearer filter, origin policy and endpoint/role authorization |
| `Api.java` | Exact REST routes, DTO validation and delegation to services |
| `ApiError.java` | Safe expected HTTP errors and exception mapping |
| `FanService.java` | Transactional prediction insertion, recent chat reads, approved chat writes and event insertion |
| `RateLimiter.java` | Shared rolling-window hit records protected by database locks |
| `LiveSocket.java` | Native WebSocket registration and one ordered virtual-thread writer per client; bounded database reads, replay watermark, duplicate suppression and live event cursor |
| `EventSignal.java`, `RedisRelay.java` | Commit/distribution wake signals and Redis relay; database reconciliation remains authoritative |
| `AiProvider.java`, `GeminiProvider.java` | Structured provider abstraction, real HTTP integration, timeout, shared daily allowance and circuit cooldown |
| `AiService.java` | Grounded question answers, local plus structured moderation, durable asynchronous commentary retries |
| `InningsSummaryWorker.java` | Durable leased summary jobs; model-curated highlight order and fixed openers; server renders exactly three stored facts |
| `PushNotifications.java` | Public push configuration, authenticated subscriptions, endpoint/key validation, per-device scan cursors, durable wicket jobs, bounded delivery retries and expired-subscription removal |
| `Json.java` | Shared Jackson serialization of persisted state and events |

All Java files are under `backend/src/main/java/com/krikbuzz/live/`. Flyway SQL lives in `backend/src/main/resources/db/migration/`. Configuration is `application.yml`; production Hibernate validates schema and does not drop it. Tests use their own profile and database. Testcontainers executes against PostgreSQL where Docker is available; a test-profile H2 database never replaces production storage.

## Frontend

| File | Responsibility |
|---|---|
| `frontend/src/main.tsx` | React root, Router and TanStack Query provider setup |
| `frontend/src/App.tsx` | Match selection/live routes, scoreboard and tab panels; auth/profile, predictions, chat, leaderboard, Ask, voice and settings interactions |
| `frontend/src/types.ts` | API snapshot, ball, user, chat, prediction and leaderboard types |
| `frontend/src/api.ts` | JSON fetch, bearer header and safe API errors; authentication state helpers |
| `frontend/src/live.ts` | Cached score, `SequenceBuffer`, deduplication, contiguous application, REST gap repair and native reconnect lifecycle |
| `frontend/src/styles.css` | Responsive navy/emerald layout, focus states and reduced-motion rules |
| `frontend/public/sw.js` | Cached application shell/offline behavior; push notification display/click handling |
| `frontend/public/manifest.webmanifest`, `icon.svg` | PWA identity and original logo/icon |
| `frontend/src/*.test.*` | Pure ordering/API and interactive component tests |
| `frontend/e2e/` | Real-backend browser navigation, responsive screenshots and user flows |

## Infrastructure and verification

`compose.yaml` starts the local persistent topology. `compose.dev.yaml` publishes only loopback dependency ports for host development. `compose.production.yaml` requires private production values and enables Caddy TLS. `compose.scale.yaml` adds a second backend. `infra/Caddyfile` routes HTTP and native WebSockets. `infra/init-postgres.sh` creates the restricted production application database role.

`scripts/api_contract.py` exercises actual required endpoints without printing tokens. `scripts/ws_load.py` uses native RFC6455 sockets, compares every client's deliveries with committed REST history, records latency and reconnect results, and can alternate across backend URLs. `scripts/verify.ps1` collects test artifacts. `.github/workflows/ci.yml` runs backend and frontend checks. `scripts/backup.sh` creates a private PostgreSQL archive. Scheduled verification is optional and depends on a running local computer.

## Database table tour

Read `DATABASE.md` for each table and constraint. The central path is `matches` → `match_cycles` → `balls`. Side effects live in `event_outbox` and `commentary_jobs`. `predictions` holds both the submitted bucket and its single settlement. `auth_tokens` contains digests, not raw bearer tokens. `push_jobs` has a composite key so the same subscription/wicket is not queued twice. Rate-hit records provide an instance-independent time window.

## Reading order

Start with `Cricket.apply`, its unit tests, `MatchService.tick`, the Flyway schema, `Api`, `Security`, `LiveSocket.write`, `SequenceBuffer.receive`, then UI event handlers. Finish with AI/provider code and infrastructure. Trace a real sequence from the database to a WebSocket frame to the React scoreboard; this is more useful than memorizing class names.
