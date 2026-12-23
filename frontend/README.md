# Krikbuzz Live frontend

React/TypeScript match centre using real Spring REST and native WebSocket APIs. See the root [README](../README.md), [API contract](../API_CONTRACT.md) and [test report](../TEST_REPORT.md) for setup, schemas and verified results.

Run `npm ci`, then `npm run dev`. Vite proxies `/api` and `/ws` to the backend at localhost:8080. Checks: `npm run lint`, `npm run typecheck`, `npm test -- --run`, `npm run build`.

`npm run test:e2e` uses installed Chrome and the real backend. Set `WEB_BASE_URL` to an existing production frontend for service-worker offline tests. No fabricated match, chat or leaderboard data is bundled. Protected API responses are excluded from service-worker caches; only the latest public score is stored locally. Voice/push depend on browser capabilities, permissions and server configuration.
