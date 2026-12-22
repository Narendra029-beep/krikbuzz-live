# Deployment and operations

No public host is configured. The owner confirmed that no VPS/domain/hosting account is currently available. This repository prepares a persistent local/production topology; a production deployment and future uptime are not claimed.

## Local Docker

```sh
docker compose up --build -d
docker compose ps
```

Visit `http://localhost:8080`, check `/api/health`, and wait for two advancing deliveries. Local passwords are explicitly development defaults. PostgreSQL/Redis data lives in named volumes. `docker compose down` preserves data; **never add `-v` if you need to retain history**. Production containers use restart policies. Docker must itself start after reboot.

## Host development on Windows

Start dependencies only:

```powershell
docker compose -f compose.yaml -f compose.dev.yaml up -d postgres redis
$env:SPRING_DATASOURCE_PASSWORD = 'local-development-only'
$env:SPRING_DATA_REDIS_PASSWORD = 'local-development-only'
$env:APP_ALLOWED_ORIGINS = 'http://localhost:5173,http://127.0.0.1:5173,http://localhost:8080'
Set-Location backend
.\mvnw.cmd spring-boot:run
```

In another terminal run `npm ci` and `npm run dev` inside `frontend`. If you supplied your own `.env` database/Redis passwords, use those instead of the local defaults. A host JVM does not automatically load `.env`. No key is needed for deterministic commentary/answers; real moderation remains unavailable until a permitted provider is configured.

## Production VPS prerequisites

Use an authorized always-on Linux VPS with Docker and Compose 2.24.4+, DNS hostname, ports 80/443 open, persistent disk, off-host backups and a maintenance owner. Four GB RAM is a starting budget, not a measured production capacity guarantee. Ensure the host does not sleep. Set the DNS A/AAAA records correctly before Caddy requests a certificate.

Copy `.env.example` to private `.env` and configure:

- `DOMAIN` and `APP_ALLOWED_ORIGINS=https://your-domain`.
- Distinct strong `POSTGRES_PASSWORD`, `POSTGRES_ADMIN_PASSWORD`, `REDIS_PASSWORD`.
- Optional private admin initialization email/password. Never use a shared published admin login.
- `GEMINI_API_KEY`, an available `GEMINI_MODEL`, and an explicitly authorized `APP_AI_DAILY_LIMIT`. Zero keeps provider traffic disabled.
- `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` to enable browser wicket push.

Do not print these values or paste them into public issues. No service purchase or paid usage is authorized by these instructions alone.

```sh
docker compose -f compose.yaml -f compose.production.yaml up --build -d
```

Caddy terminates HTTPS and proxies `/api/*` and `/ws` to Java. The frontend is static Nginx content. PostgreSQL and Redis remain internal. Production uses a separate `postgres_production_data` volume and initialization script creating a restricted application role, so changing from local development does not silently reuse the development superuser database.

For two instances:

```sh
docker compose -f compose.yaml -f compose.production.yaml -f compose.scale.yaml up --build -d
```

Both instances must share the database, Redis, origins and credential configuration. The match-row lock elects the next delivery producer transactionally. This topology needs actual multi-instance verification; see `TEST_REPORT.md` before making a scaling claim.

## Restart, health and monitoring

```sh
docker compose -f compose.yaml -f compose.production.yaml restart backend frontend proxy
docker compose -f compose.yaml -f compose.production.yaml ps
docker compose -f compose.yaml -f compose.production.yaml logs --tail=100 backend proxy
```

Do not paste private logs publicly without review. `/api/health` is a liveness contract returning `{"status":"ok"}`; it does not itself prove PostgreSQL/Redis/provider readiness. Monitor both health and sequence advancement over at least six seconds. Alert on no advancing deliveries, outbox lag, commentary backlog, disk/WAL growth, database failures, elevated HTTP errors and failed backups. Compose rotates container logs. No external monitoring service is configured automatically.

## Backup and restore

On a Linux host from the project root:

```sh
sh scripts/backup.sh /srv/private/krikbuzz-backups
```

The script uses PostgreSQL's custom-format `pg_dump` and validates archive structure. Encrypt and copy dumps off the host. For restore, first stop writers and create a **new empty database**; run `pg_restore --no-owner` into that database using a role with appropriate permissions. Validate migrations, delivery continuity, user records and a restored sample before switching application connection configuration. Do not overwrite the active database as a routine verification step. Regularly test restoration on an isolated copy.

## Release checks

1. Run backend/frontend tests and builds; inspect dependency and secret scans.
2. Back up and test migration compatibility.
3. Build images, start services and verify origin/TLS headers on the real domain.
4. In an incognito browser confirm guest scores, signup/login, predictions, moderated chat and grounded questions.
5. Run the 50-client native WebSocket/reconnect script against your own deployment.
6. Restart one backend, then the host during a maintenance window; verify persisted sequences and recovery.
7. Verify real Gemini behavior with a bounded permitted quota and browser push on compatible devices.

## Costs and availability

No hosting quote/account/billing was supplied, so infrastructure cost is unverified. Provider prices vary by model and quota: consult [Gemini pricing](https://ai.google.dev/gemini-api/docs/pricing) and the actual selected host's quote. At two seconds per delivery, unbatched commentary would require 43,200 opportunities daily. The provider request cap does not replace an account spending limit. Local development is not independent hosting and does not satisfy availability through 31 January 2027.

`scripts/register-verification.ps1` prepares real local verification runs on 23–26 December 2026 at 20:00 IST. These depend on the Windows computer being awake, project dependencies available, and the local application running. They do not create artificial commits or guarantee autonomous fixes; see the final status for whether tasks were actually registered. Genuine five-day development cannot be manufactured during one session.
