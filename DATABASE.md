# Database

Production uses PostgreSQL with Flyway-managed schema and persistent Compose volumes. Hibernate validates rather than creates/drops production tables. Read migrations in `backend/src/main/resources/db/migration/` as the authoritative schema.

| Table | Purpose and important integrity rules |
|---|---|
| users | UUID identity; unique normalized email; BCrypt password hash; fan/admin check |
| auth_tokens | SHA-256 token digest; user foreign key; expiry index |
| matches | Permanent stream ID, latest sequence, cycle, JSON state and next delivery time; concurrency lock |
| teams / players | Original fictional teams and ordered rosters |
| match_cycles | Internal continuous-match cycles; persisted result |
| balls | Primary key match/sequence; cycle FK; innings/over checks; structured columns plus JSON payload |
| predictions | Unique user/cycle/innings/over; checked buckets; nullable points until settled; -1 for void |
| chat_messages | Approved text only, author FK, recent-history index |
| rate_locks / rate_hits | Shared transactionally locked rolling windows, including fallback when Redis is unavailable |
| event_outbox | Durable committed event payloads, ordered identity and match index |
| commentary_jobs | One job per ball, attempts/status/availability; ball FK |
| innings_summaries | One persisted summary per cycle/innings |
| innings_summary_jobs | One durable AI curation job per summary; bounded attempts and recovery lease |
| push_subscriptions | Unique endpoint, user FK, validated browser keys, last scanned delivery |
| push_jobs | Unique subscription/sequence; status, attempts and retry time; cascade on unsubscribe |

Delivery writes, sequence/state update, predictions and outbox events share one transaction and match lock. A crash cannot commit a ball without its durable notification. Applications share the same database; no in-memory production replacement exists.

## Migrations

Flyway runs at startup. Never edit applied production migrations; add the next numbered migration. Back up before upgrading. Local developer and production Compose configurations deliberately use different database volumes. Production initialization creates a nonsuperuser application role; the bootstrap password stays in the deployment environment.

## Backups and growth

Use `scripts/backup.sh` (see `DEPLOYMENT.md`) for a consistent logical dump. Store encrypted backups off the host; test restores into a new database before promotion. Back up Redis only for operational convenience: match truth remains in PostgreSQL.

At a two-second interval, 43,200 deliveries are generated daily. Actual row size depends on the embedded score snapshot, outbox copies, indexes and commentary. At an illustrative combined 12 KB per delivery this is about 518 MB/day, or 15.6 GB per 30 days before WAL/backups. This is a capacity assumption, not a measurement. Run `pg_total_relation_size` in the real deployment and budget space for multiple copies. No history purge is enabled; replay data must never disappear silently.
