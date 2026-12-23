# Project status

Started 22 December 2026 (Asia/Kolkata). This file records actual progress, not a completion claim.

## Environment

- Isolated repository in `krikbuzz-live`; parent repository contains unrelated changes and is untouched.
- Available: Git, authenticated GitHub CLI, Java 25 (compile target 21), Maven, Node 24, npm, Docker client.
- Docker engine initially stopped; startup attempted.
- No Gemini/VAPID/hosting credentials discovered in process environment.
- Public hosting and real AI calls require external access. No purchases authorized.

## Latest resume — 23 December 2026

- Source implemented for backend/frontend, persistent Compose topology, native replay, authentication, prediction scoring, moderated chat adapter, grounded Ask, offline/voice/push UI and durable workers.
- Resolved initial H2 `day` reserved-word migration failure and a persisted-state Jackson immutable-team-list deserialization bug. Earlier failures are not counted as success.
- Current regression evidence: AI unit 8/8, cricket 8/8, summary fact validation 2/2, H2 API integration 9/9 passed. PostgreSQL/Testcontainers regression is running; final scorecard preservation integration is pending.
- Frontend: 15 unit/component tests passed, lint/typecheck/build passed; actual browser and offline checks await the corrected runtime.
- Original request has 727 bulleted items, preserved with conservative individual traceability in `REQUIREMENTS_AUDIT.csv`; this does not infer that every item has passed.
- Caddy HTTP/TLS/two-upstream configuration and restricted production database-role initialization were tested. Real public TLS/hosting remains unavailable.
- Frontend dependency audit reported zero vulnerabilities. Backend OSV query was blocked by a host network error; no clean backend vulnerability claim.
- Host has 8 GB RAM and experienced heavy paging. Docker builds and browser/database tests are being serialized to reduce resource contention.

## Work ownership

- Backend agent: Java/Spring services, persistence, simulation, auth, WebSockets, predictions, chat, AI, backend tests.
- Frontend agent: React application, responsive UI, replay/reconnect, PWA, browser checks.
- Infrastructure agent: Compose, proxy, CI, load and contract scripts.
- Primary agent: integration, documentation, verification, repository publication and final audit.

## Remaining verification

Finish PostgreSQL regression and the scorecard test; launch corrected runtime; run real API, 50-client native WebSocket/replay/cross-instance checks; inspect responsive screenshots and production offline behavior; build/start final Compose topology; scan and publish GitHub; finish evidence-based submission/audit documents. Provider/device push/public deployment checks remain access-dependent. No public URL or guaranteed uptime is claimed.

