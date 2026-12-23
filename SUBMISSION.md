# Submission package — draft until final verification

Deadline:27December2026,11:59PM IST. Independent hosting through31January2027 is not configured; no future uptime is guaranteed.

## 1. GitHub repository link

Not yet published/verified. A local isolated `krikbuzz-live` Git repository contains genuine commits from actual development; no backdating or fabricated activity. Final public link and creation/accessibility evidence will be recorded after successful publication.

## 2. Live link to working solution

**BLOCKED:** no VPS/domain/hosting account supplied. There is no public HTTPS application URL. Local development is not a substitute for independent hosting. No temporary development tunnel is claimed as a final deployment.

## 3. What was built in three lines

Krikbuzz Live is a simulated cricket match centre with live scores, replay, over predictions and grounded match questions.
It uses Java/Spring Boot, PostgreSQL, Redis, native WebSockets and a responsive React app with optional Gemini and Web Push adapters.
Next I would verify real AI/device behavior, deploy an independent host and measure larger-scale fanout.

## 4. Before-submit checklist

| Item | Verified status |
|---|---|
| Public repository with genuine commits across five days | PARTIAL — local genuine history; five days not yet elapsed |
| No secrets in repository/history | PARTIAL — final signature scan pending; no comprehensive guarantee |
| Live application works in an incognito window | BLOCKED — public host unavailable |
| README setup instructions | PASS — documented local/Docker workflows |
| .env.example | PASS — placeholders and safe configuration names |
| Test login or signup instructions | PASS — disposable self-signup, no public admin credentials |
| Feature status documented | PASS — curated and727-item conservative audits |
| AI usage documented | PASS — Codex assistance and constrained runtime provider behavior disclosed |
| Architecture diagrams | PASS — Mermaid system/ER/sequence diagrams |
| Database model documented | PASS — tables, relationships and migrations |
| Engineering trade-offs documented | PASS — durable replay, locking, snapshots and scale limits |
| Required endpoints/tool names preserved | PARTIAL — source/integration verified; real contract run pending |
| Demo delivery every three seconds or faster | PARTIAL — configured2s; measurement pending |
| 50-client WebSocket test executed | PARTIAL — script ready; execution pending |
| Reconnect replay verified | PARTIAL — sequence unit tests; real network run pending |
| Continuous production hosting | BLOCKED — no hosting access |

## 5. Testing summary

Full backend verification passed38tests, including9H2 API tests and9actual PostgreSQL tests; later exact-eligible-over, tie-summary and full-scorecard changes are undergoing targeted regression. Frontend15unit/component tests, lint, typecheck and build passed. API/native WebSocket/concurrency/load/browser results will be reconciled in `TEST_REPORT.md` before final status. AI provider/device push and production deployment checks remain BLOCKED. Frontend audit reported0vulnerabilities; backend OSV query was blocked by a host network error.

## 6. Access and operations

- Evaluator: watch as guest; create a disposable fan account through signup, using your own password of at least12characters. No shared privileged credentials exist.
- Local startup:`docker compose up --build -d`, then`http://localhost:8080` when the final stack is running.
- Production restart:`docker compose -f compose.yaml -f compose.production.yaml restart backend frontend proxy` after a real host is configured.
- Health:`/api/health` (liveness only); monitor sequence advancement separately.
- API:`API_CONTRACT.md`; architecture:`ARCHITECTURE.md`; interview preparation:`INTERVIEW_PREPARATION.md` and`CODE_WALKTHROUGH.md`.
- Operations: persistent disks, automatic Docker startup, private secrets, DNS/TLS, off-host backups, disk/backlog monitoring and a maintenance owner are required.
- External dependencies: authorized hosting/domain, Gemini key with permitted model/quota, VAPID configuration and compatible browser permissions for real push/voice testing.
- Costs: no host quote/account is available. A2s simulator creates43,200commentary opportunities/day; real cost depends on model/token usage/account pricing. See linked provider references in`AI_USAGE_LOG.md`; no unapproved purchase or provider charge is authorized.

## 7. Honest completion status

Implemented: core source, tests, persistent architecture, responsive app, provider adapters, Docker/CI configuration and educational documentation. In progress: final network/browser/container verification, source/history scan and public GitHub publication. Blocked: public hosting and real Gemini/device delivery checks. Five-day history is not yet complete. Verified claims are limited to the results explicitly recorded in the reports.

The competition form has not been submitted and no personal declaration has been checked on the owner's behalf. Review the source and walkthroughs before deciding what you can truthfully declare.
