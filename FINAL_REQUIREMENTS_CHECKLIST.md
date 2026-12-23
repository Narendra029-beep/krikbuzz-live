# Requirements audit

Audit in progress, resumed 23 December 2026 IST. No official rubric score is claimed. **PASS** applies only to the explicitly described verification scope; **PARTIAL** means implemented or partly tested with remaining work; **BLOCKED** needs unavailable external access; **FAIL** identifies an unresolved executed failure.

Every one of the original specification's **727 bulleted items** is individually cataloged in [REQUIREMENTS_AUDIT.csv](REQUIREMENTS_AUDIT.csv), with its section/line identifier, sources, tests, evidence references, limitations and remaining work. The preserved [request](docs/REQUEST_SPECIFICATION.txt) also contains prose requirements. Individual CSV entries deliberately remain conservative until separately certified. The curated matrix below records stronger evidence where specific behavior has actually been tested; a passing group does not certify every source bullet.

Backend Java paths below abbreviate `backend/src/main/java/com/krikbuzz/live/`; tests abbreviate `backend/src/test/java/com/krikbuzz/live/`.

| ID / requirement | Status | Sources | Tests / actual evidence | Limitations and remaining work |
|---|---|---|---|---|
| ENV-01 isolated repository; preserve existing changes | PASS | `.git/`, `PROJECT_STATUS.md` | Git inspection; parent project files untouched | No parent commits made |
| STACK-01 Java21/Spring/Security/JPA/Flyway/PostgreSQL/Redis/native WS | PASS | `backend/pom.xml`, `application.yml` | Compilation release21; 38-test verification including actual PostgreSQL | Host JDK25; Java21 CI/container runtime verification pending |
| STACK-02 React/TS/Vite/Tailwind/Router/Query/Lucide/Recharts | PASS | `frontend/package-lock.json`, source/config | Build, lint, typecheck, 15 tests passed | Browser verification pending |
| API-01 exact mandatory endpoints and methods | PARTIAL | `Api.java`, `Auth.java`, `LiveSocket.java`, `API_CONTRACT.md` | Source contract preserved; API integration passes | External real-runtime contract run pending |
| AUTH-01 signup/login/normalize/duplicate email | PASS | `Auth.java`, `Users.java` | H2 and PostgreSQL API integration | No shared evaluator credentials; documented signup |
| AUTH-02 expiring hashed opaque tokens; logout | PASS | `Auth.java`, `auth_tokens` migration | Signup/login/logout/denial integration checks | Comprehensive expiry-clock tests still useful |
| AUTH-03 fan cannot administer; signup cannot choose role | PASS | `Security.java`, `Auth.java` | Guest/fan admin access checks; strict DTO fields | Private admin bootstrap configuration remains operator-owned |
| AUTH-04 authentication limits and input defenses | PARTIAL | `RateLimiter.java`, `BoundedRequest.java`, DTOs | Shared-window tests; source review | Unicode/chunked/proxy edge coverage not exhaustive |
| SIM-01 T20 legal/illegal deliveries, strike/player/rates | PASS | `Cricket.java` | Eight scoring tests, all nine prediction scoring combinations and repeated game invariants | Simplified dismissal set; fictional outcomes |
| SIM-02 targets, innings/cycle completion and permanent sequence | PASS | `Cricket.java`, `MatchService.java` | Unit invariants and actual PG persistence tests | Operational restart verification pending |
| SIM-03 two-second cadence when unwatched | PARTIAL | `Simulator.java`, `MatchService.java` | Configured persisted due time | Actual measured interval pending |
| SIM-04 cross-instance election and transactional writes | PARTIAL | `MatchService.java`, Flyway constraints | Shared row-lock implementation and PostgreSQL tests | Two-instance live/restart verification pending |
| SCORE-01 full first/second-innings scorecard | PARTIAL | `Api.java /scorecard`, frontend scorecard | New preservation integration test pending | UI selectors need browser verification |
| WS-01 native public endpoint, ordered replay/live merge | PARTIAL | `LiveSocket.java` | Durable watermark/cursors inspected | 50-client/replay race run pending |
| WS-02 single writer, bounded reads, slow-client limits | PARTIAL | `LiveSocket.java` | Fixed client-counter/native timeout defects in review | Slow-client stress not yet executed |
| WS-03 reconnect, dedupe, contiguous application, offline reload | PARTIAL | `frontend/src/live.ts` | Sequence-buffer unit tests passed; review fixes applied | Real-browser/network replay pending |
| WS-04 durable outbox and Redis reconciliation | PARTIAL | `RedisRelay.java`, `EventSignal.java`, outbox schema | Source and actual PG transactional tests | Redis-outage/cross-instance live test pending |
| PRED-01 one-based buckets and unique submission | PARTIAL | `FanService.java`, constraints | Existing H2/PG concurrency tests passed | Final exact eligible-over tightening regression pending |
| PRED-02 illegal first delivery locks over | PASS | `FanService.java`, `MatchService.java` | API integration locking test on illegal delivery | Final regression includes upcoming-over correction |
| PRED-03 10/3/0 points, extras, once-only settlement | PASS | `Cricket.points`, `MatchService.score` | All nine combinations and idempotent scoring integration | Long-running restart settlement test pending |
| PRED-04 partial final overs, void future overs, deterministic ranks | PARTIAL | `MatchService.java`, `DATABASE.md` | Implementation/source review; leaderboard integration | Every terminal-over/tie permutation not separately tested |
| CHAT-01 persistent authenticated send, public history, safe rendering | PARTIAL | `FanService.java`, frontend chat | Authentication/source checks | Approved real-provider publication blocked |
| CHAT-02 five-per-rolling-ten-seconds shared limit | PASS | `RateLimiter.java`, `Api.java` | Exact rolling-window tests on H2 and PostgreSQL | Full cross-instance HTTP boundary test pending |
| CHAT-03 real multilingual model moderation and failure behavior | BLOCKED | `AiService.java`, `GeminiProvider.java` | Eight AI unit tests validate rejection/malformed/outage paths using mocks | No Gemini key; actual English/Hindi/Telugu evaluation not executed |
| AI-01 asynchronous durable commentary retries, fallback | PARTIAL | `AiService.java`, commentary jobs | Source/compilation and fact-selection tests | Provider chooses verified variants; unrestricted generated prose intentionally absent; live calls blocked |
| AI-02 grounded statistical Ask, no arbitrary SQL | PARTIAL | `AiService.java`, `AiProvider.java` | AI intent/fallback/injection/unknown-player unit tests passed | Real provider verification blocked; supported intents constrained |
| AI-03 timeout, circuit cooldown, shared request budget | PARTIAL | `GeminiProvider.java`, V3 migration | Default-zero allowance and structured parsing inspected | Live timeout/quota behavior not executed without key |
| SUMMARY-01 three persisted factual highlights | PASS | `MatchService.java`, `InningsSummaryWorker.java` | Two fact-reference validation tests passed | Added zero/tie tests pending final run |
| SUMMARY-02 AI curation and asynchronous event | BLOCKED | `InningsSummaryWorker.java`, V4 migration | Durable lease/retry code and provider-output validation | Needs actual provider; deterministic fallback source disclosed |
| SCALE-01 two Java instances, shared storage/Redis/proxy | PARTIAL | `compose.scale.yaml`, relay/locks | Compose/Caddy validation passed | Actual same-delivery/cross-reconnect run pending |
| PUSH-01 genuine VAPID/Web Push, stored preferences/jobs | PARTIAL | `PushNotifications.java`, V2 migration, frontend SW/settings | Two gateway/key validation tests passed | No keys or actual browser push delivery; transport exactly-once not promised |
| PWA-01 manifest/icons/shell/latest-score offline | PARTIAL | `frontend/public/`, `live.ts`, build plugin | Build and service-worker syntax pass | Actual offline reload/cache exclusions pending |
| VOICE-01 recognition/editable text/fallback/speech | PARTIAL | `frontend/src/App.tsx` | Feature detection and text fallback implemented | Actual microphone and device permission behavior not exercised |
| UI-01 original navy/emerald responsive branding | PARTIAL | `styles.css`, original SVG/PNG icons | Build/lint/components passed | Five viewport screenshots and visual inspection pending |
| UI-02 all required panels/auth/profile/admin/settings | PARTIAL | `frontend/src/App.tsx` | Fifteen frontend unit/component tests passed | Real route/button flow verification pending |
| UI-03 empty/loading/error/a11y/reduced-motion states | PARTIAL | `App.tsx`, `styles.css` | Forms/component tests and source review | Full keyboard/screen-reader audit not executed |
| DB-01 persistent normalized metadata and constraints | PASS | Flyway V1–V4, `DATABASE.md` | Actual PostgreSQL migrations and API persistence suite | Snapshot JSON intentionally denormalized; no separate redundant innings/result tables |
| DB-02 backup/restore/storage budgeting | PARTIAL | `scripts/backup.sh`, operations docs | Script and volume configuration inspected | Off-host restore drill not yet executed; size estimate is an assumption |
| SEC-01 safe errors, roles, XSS/SQL/origins/secrets | PARTIAL | `Security.java`, `ApiError.java`, `SECURITY.md` | Auth/API/AI/push checks plus defensive source review | No comprehensive penetration test; final domain unavailable |
| SEC-02 dependency vulnerabilities | PARTIAL | lockfiles, Dependabot configuration | npm audit: zero; OSV backend query BLOCKED by network error | Backend dependency audit must be completed; zero-vulnerability claim not made |
| SEC-03 worktree/history secret pattern scan | PARTIAL | `scripts/scan_secrets.py`, `.gitignore` | Final staging/scan pending | Known-signature scan is not a comprehensive proof |
| TEST-01 JUnit/Mockito/Spring/Testcontainers | PASS | Backend tests | Full 38-test suite passed including actual PostgreSQL; later additions pending | Final counts recorded in `TEST_REPORT.md` |
| TEST-02 Vitest/Testing Library/build/lint/types | PASS | Frontend tests/config | Fifteen tests plus build/lint/typecheck passed | Browser/device tests are separate |
| TEST-03 50-client latency/reconnect/gaps | PARTIAL | `scripts/ws_load.py` | Reproducible native script implemented | Actual run pending |
| OPS-01 multi-stage builds/Compose/restart/health/volumes | PARTIAL | Dockerfiles/Compose | Frontend Docker build and configuration checks passed | Final full stack/current backend image pending |
| OPS-02 HTTPS/WSS configuration | PARTIAL | `infra/Caddyfile`, production overlay | Real Caddy HTTP/TLS/two-upstream config validation passed | Public DNS/TLS handshake unavailable |
| OPS-03 least-privilege production DB role | PASS | `infra/init-postgres.sh` | Actual isolated PostgreSQL test: no superuser/createdb/createrole; create/insert succeeded | Final public host deployment still requires operator configuration |
| HOST-01 public independent always-on deployment | BLOCKED | `DEPLOYMENT.md` | Owner confirmed no hosting account/domain | Supply authorized hosting; no temporary tunnel substitution |
| HOST-02 availability through 31 January2027 | BLOCKED | `DEPLOYMENT.md`, `SUBMISSION.md` | No deployed host; no future-uptime guarantee | Hosting/backup/monitoring/usage funding and ongoing operator required |
| GIT-01 new public krikbuzz-live repository | PARTIAL | Local isolated repository | Genuine local commits on actual work | Final scan/create/push/public accessibility verification pending |
| GIT-02 genuine commits over five days | PARTIAL | Actual Git history; schedule scripts | Work begun22Dec and continued23Dec; no backdating | Five days have not elapsed; future genuine work cannot be claimed now |
| GIT-03 CI tests/build/config validation | PARTIAL | `.github/workflows/ci.yml` | Workflow present, pinned action SHAs inspected | Remote CI execution pending publication |
| DOC-01 required documentation and examples | PARTIAL | Root documentation files | Architecture/API/database/operations/walkthrough/interview drafts exist | Final evidence reports/submission/checklist reconciliation pending |
| DOC-02 honest AI disclosure and educational walkthrough | PASS | `AI_USAGE_LOG.md`, walkthroughs and50Q&A | Source-based documentation reviewed | User must personally review before any declaration |
| SUB-01 do not submit competition/declarations | PASS | No submission actions performed | Only software/repository work authorized | User decides any personal declaration after review |

No unverified external feature is marked passed. Remaining work and real failures will be reconciled with final artifacts before completion is reported.
