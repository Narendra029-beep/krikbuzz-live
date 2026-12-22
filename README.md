# Krikbuzz Live

A mobile-first cricket match centre built around a continuously running fictional T20 stream. Follow ball-by-ball scores, recover missed deliveries, predict over totals and ask questions grounded in recorded match data.

**Public deployment:** not configured. The owner has no hosting account yet; no live URL is claimed. **AI:** provider integration requires a Gemini key and authorized request allowance. See [feature evidence](FINAL_REQUIREMENTS_CHECKLIST.md) and [submission status](SUBMISSION.md) before treating this as competition-ready.

## Run locally

Prerequisite: Docker Desktop/Engine with Compose, at least 4 GB available RAM and network access to pull images.

```sh
docker compose up --build -d
```

Open **http://localhost:8080**. The fictional `demo` match starts automatically and schedules a delivery every two seconds even with no viewers. Data survives container restarts through named volumes. This command uses explicitly local development database/Redis passwords. Set unique production values before public deployment; the production overlay requires them.

For configuration, copy `.env.example` to `.env` (PowerShell: `Copy-Item .env.example .env`). Never commit `.env`. Leave AI allowance at zero until you authorize provider usage. No external cricket feed or paid account is needed for the simulator.

## Features and honest limitations

- Original Harbour Hawks vs Deccan Royals rosters; T20 innings, extras, wickets, targets, player statistics and continuous cycles.
- Persisted increasing delivery sequences, native WebSocket replay, reconnect and gap recovery.
- BCrypt signup/login, expiring revocable bearer tokens, fan/admin authorization.
- Server-locked over predictions and deterministic leaderboard scoring.
- Stored fan chat with shared rolling-window rate limits and fail-closed real-provider moderation.
- Verified database answers, asynchronous commentary pipeline and three-highlight innings summaries; metadata identifies deterministic output.
- Responsive scoreboard, scorecard, statistics, commentary, predictions, chat, profile and admin controls.
- Offline application shell and last recorded score; voice recognition when supported.
- Web Push subscriptions and durable wicket notification jobs, enabled only when VAPID is configured.

Real Gemini output/moderation, public HTTPS/WSS, long-term hosting and device push delivery require separate verification. There are no fabricated chat users, live audience counts, testimonials or successful provider responses. See the requirement checklist for feature-level status rather than assuming every specification item has passed.

## Stack

Backend: Java 21 target, Spring Boot, Security, JPA/Hibernate, JDBC transactions, Flyway, PostgreSQL, Redis and native Spring WebSocket. Frontend: React, TypeScript, Vite, Tailwind, Router, TanStack Query, Lucide and Recharts. Testing: JUnit/Mockito/Testcontainers, Vitest/Testing Library, Playwright, Python native-WebSocket load and contract scripts. Deployment: multi-stage Docker builds, Compose, Caddy and GitHub Actions.

Dependencies are pinned in `backend/pom.xml` and `frontend/package-lock.json`. The development host has JDK 25; CI and containers use JDK 21. [Spring compatibility documentation](https://docs.spring.io/spring-boot/system-requirements.html) was consulted during setup.

## Developer setup

Prerequisites: JDK 21+, Node.js 24+, Python 3.11+ for the dependency-free network scripts, Docker for PostgreSQL/Redis and Testcontainers.

```sh
docker compose -f compose.yaml -f compose.dev.yaml up -d postgres redis
cd backend
./mvnw spring-boot:run
# second terminal
cd frontend
npm ci
npm run dev
```

On Windows use `mvnw.cmd`. Host-run backend environment must match `.env` database and Redis values; Spring does not automatically import a root `.env` into host processes. Vite proxies `/api` and `/ws` to the local backend. Flyway applies migrations on startup; Hibernate validates the schema. See [deployment instructions](DEPLOYMENT.md) for exact PowerShell startup commands and production settings.

## Evaluate authentication

Choose **Join the match** / signup in the UI and create a disposable fan account with your own email/name and a password of at least 12 characters. No shared privileged login exists. Public viewing and statistical questions need no login. Public signup always creates a fan; supplying a role is rejected. Log out to revoke the current bearer token. Admin accounts can only be initialized through private server environment variables.

## API and WebSocket

The complete [API contract](API_CONTRACT.md) documents all fields/errors. Required paths are preserved:

```text
GET  /api/health
POST /api/auth/signup
POST /api/auth/login
GET  /api/matches
GET  /api/matches/:id/balls?since=<seq>
WS   /ws?matchId=<id>&since=<seq>
POST /api/matches/:id/predictions
GET  /api/matches/:id/leaderboard
POST /api/matches/:id/chat
POST /api/matches/:id/ask
POST /api/matches/:id/simulate
```

```js
const socket = new WebSocket('ws://localhost:8080/ws?matchId=demo&since=0');
socket.onmessage = event => console.log(JSON.parse(event.data));
```

Production uses `wss://<domain>/ws`. Only actual deliveries have `type:"ball"`. Reconnect using your highest contiguous applied sequence. `/balls` returns every larger stored sequence in ascending order, without silent truncation. Predictions use one-based innings/overs and buckets `0-5`, `6-10`, `11+`.

## Test

```sh
cd backend
./mvnw verify
cd ../frontend
npm ci
npm run lint
npm run typecheck
npm test -- --run
npm run build
npm run test:e2e
cd ..
python scripts/api_contract.py --base http://localhost:8080
python scripts/ws_load.py --base http://localhost:8080 --clients 50 --duration 120
```

Playwright needs installed Chromium (`npx playwright install chromium`) and a running local application. The load script compares clients against committed history, deliberately reconnects selected clients and writes real metrics. Do not load-test services you do not own. Read [test results](TEST_REPORT.md) and [performance evidence](PERFORMANCE_REPORT.md) for actual outcomes, including blocked checks. `scripts/verify.ps1` runs the supported local checks and preserves artifacts.

## Documentation

- [Architecture and trade-offs](ARCHITECTURE.md), [database](DATABASE.md), [API](API_CONTRACT.md)
- [Security](SECURITY.md), [deployment/backup/restart](DEPLOYMENT.md)
- [Beginner walkthrough](WALKTHROUGH.md), [source tour](CODE_WALKTHROUGH.md), [interview preparation](INTERVIEW_PREPARATION.md)
- [AI usage disclosure](AI_USAGE_LOG.md), [requirements audit](FINAL_REQUIREMENTS_CHECKLIST.md), [submission](SUBMISSION.md)

Codex assisted development, integration, debugging and documentation. Read the educational material and source before making any personal competition declaration. Future improvements include measured large-scale gateway fanout, provider-backed multilingual evaluation, more cricket dismissal types and operational monitoring/retention tooling. Public uptime through 31 January 2027 requires an independently hosted deployment and ongoing operations; local Docker depends on this computer remaining on.
