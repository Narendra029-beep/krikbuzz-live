# Test report

Recorded 23 December 2026 IST. Results below are actual executions; remaining checks are named explicitly.

| Category | Result | Evidence and scope |
|---|---|---|
| Backend | PASS —41 unique tests,0failures/errors/skips | `artifacts/backend-test-summary.json`; full38-test Maven verify plus targeted21-test final regression (18overlap, not double counted) |
| Actual PostgreSQL | PASS —9integration tests | Testcontainers PostgreSQL17, Flyway migrations, auth, persistence, prediction concurrency/rate-window checks |
| H2 API integration | PASS —9tests | Test-only H2; never production storage |
| Cricket | PASS —8tests | Illegal/legal deliveries, free hit, strike/bowling rotation, statistics, targets/cycles,120balls, rates and all9bucket combinations |
| AI grounding/moderation unit | PASS —8tests | Mocked provider rejection/invalid data/outage, multilingual input plumbing, allowlisted intent, unknown-player/future/injection refusal; **not real-model quality** |
| Summary validation | PASS —4tests | Exactly3facts, invalid references rejected, zero/tied leaders handled |
| Scorecard retention | PASS —1integration test | Completed first-innings player statistics remain accessible during chase |
| Push defensive validation | PASS —2tests | Browser key shapes and push-gateway allowlist/SSRF rejection; no device delivery claim |
| Frontend unit/component | PASS —15tests | Vitest/Testing Library, sequence ordering/deduplication/cache/API and auth/navigation controls |
| Frontend static/build | PASS | ESLint, TypeScript and production build; service-worker `node --check` |
| Live API contract | PASS —14checks;1BLOCKED | `artifacts/api-contract.json`; real local server; real Gemini chat is opt-in and unavailable |
| Live concurrency | PASS —8requests | One prediction accepted,7conflicts; actual HTTP against shared persistence |
| Browser | PASS —6;1production-only check pending | Chrome via Playwright:360×800,390×844,768×1024,1366×768,1920×1080; guest Ask/scorecard/signup/sequence. Screenshots in`artifacts/screenshots/` |
| 50-client cross-instance WS/replay | RUNNING | Two real Java instances sharing PostgreSQL/Redis; final metrics pending |
| Production offline browser | NOT EXECUTED | Prepared production-only test; development-server run correctly skipped it |
| Caddy/configuration | PASS | Actual Caddy container validated local and HTTPS/two-upstream configurations; this is not a public TLS handshake |
| Restricted database role | PASS | `artifacts/production-db-role.json`: superuser/createdb/createrole false; schema create/insert succeeded in isolated PostgreSQL |
| Frontend dependencies | PASS —0reported vulnerabilities | `artifacts/frontend-audit.json`, npm audit |
| Backend dependency audit | BLOCKED | `artifacts/backend-dependency-audit.json`: OSV connection aborted by host network software; no clean-audit claim |
| Secret signatures | PASS —initial staged scan | `artifacts/secret-scan.json`; known patterns in worktree and Git history only; final scan pending publication |
| Real Gemini / push / voice device | BLOCKED or NOT EXECUTED | No Gemini/VAPID credentials; microphone/device permission checks need compatible real device interaction |
| Public production deployment | BLOCKED | Owner confirmed no hosting account/domain; no public URL or incognito HTTPS verification |

## Failures found and corrected

The initial H2 startup failed because `day` was a reserved identifier; the AI budget column is now`budget_day`. Initial persistence integration found Jackson attempted to mutate a getter-only immutable team list; the property is now read-only for deserialization. A test incorrectly accessed an autowired proxied service field and was corrected to inject the repository. Subsequent complete/targeted runs passed.

Defensive review also fixed WebSocket connection-count validation, applied timeout to the native Tomcat session, bounded request bodies, enforced BCrypt byte limits, corrected cached-sequence reload/reconnect lifecycle, and enforced the exact eligible prediction over. Browser/UI review corrected empty match equations, null pending-prediction points, push-subscription extra fields and misleading AI fallback labels. Further UI screenshot and production offline review is in progress.

## Reproduce

See README commands, `scripts/verify.ps1`, `scripts/api_contract.py`, and`PERFORMANCE_REPORT.md`. Backend tests need Docker for PostgreSQL/Testcontainers. A skipped container suite must never be described as PostgreSQL success. Public/device/provider checks remain separate from local mocked tests. No test result certifies guaranteed future availability or absence of all vulnerabilities.
