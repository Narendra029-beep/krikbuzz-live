# Security and operational boundaries

Public viewing and a simulated cricket feed require no secrets. Production credentials are supplied through environment or a secrets manager and must never appear in Git, screenshots, logs or submission text.

## Defensive controls

- BCrypt password hashing and email normalization; public signup has no role field.
- Random 256-bit opaque bearer tokens; only a digest is stored, with expiry and server-side logout revocation. Tokens are not JWTs and cannot grant a client-chosen role.
- Server-side fan/admin authorization; a fan cannot invoke the simulator endpoint.
- Bean Validation and JSON field validation; parameterized queries; safe generic error payloads.
- Per-user chat and per-address authentication/question limits backed by shared transactional state.
- Shared match-row locking for simulation and prediction cutoffs; database unique/check/foreign-key constraints.
- React renders chat/model output as text rather than executable HTML.
- CORS and browser WebSocket Origin allowlists. Native test clients can omit Origin. Production proxy uses HTTPS/WSS and security headers.
- AI input is untrusted data; moderation cannot change server permissions, execute SQL or publish without structured approval.
- Push subscriptions accept only known browser push gateways over HTTPS, avoiding an arbitrary outbound URL fetch. Browser key shape and device limits are checked.
- Production PostgreSQL bootstrap creates a nonsuperuser app role; database/Redis are not exposed publicly.

## Secrets

`.gitignore` excludes `.env`, private keys, IDE state and generated dependencies/build outputs. `.env.example` contains names/placeholders only. Do not use local development passwords on a public host. Set distinct database bootstrap/application and Redis passwords. Keep `VAPID_PRIVATE_KEY` server-only. `GEMINI_API_KEY` is never sent to the frontend. Provider allowance defaults to zero; granting a positive allowance may incur provider usage under your account.

Browser authentication is application-managed bearer state. Review frontend storage and CSP when changing authentication; browser script compromise can expose a bearer token accessible to JavaScript. Do not cache protected API responses in shared service-worker caches. Use short token lifetimes and log out shared devices.

## Verification and residual limits

Read `TEST_REPORT.md` for actual auth, role, dependency and repository scan results. A pattern scan cannot prove the absence of every secret, and dependency auditing cannot prove the absence of every vulnerability. Do not claim a penetration test or security certification. Proxy headers and origin lists must be tested on the final domain. The production hosting environment and TLS were not available during initial local development.

Rate limiting by remote address behind a proxy can aggregate users unless trusted-forwarded-header handling is configured carefully. Never trust arbitrary client `X-Forwarded-For`. Durable outbox/ball retention grows continuously; disk monitoring and backups are operational requirements. Notification gateway timeouts are ambiguous; stable notification tags reduce repeat display, while transport-level exactly-once push is not promised.

Report security issues privately to the repository owner rather than posting credentials or user data in a public issue. Rotate any exposed secret before relying on the deployment again.
