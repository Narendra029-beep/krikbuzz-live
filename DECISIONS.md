# Engineering decisions

1. Use a nested independent repository to avoid modifying the user's unrelated parent repository.
2. PostgreSQL is authoritative for persisted balls and sequence recovery. Redis is a distribution aid, never replay storage.
3. Predictions and delivery generation must synchronize on the same match row; uniqueness constraints provide additional protection.
4. AI never blocks score delivery. Unavailable moderation fails closed; statistical answers may use clearly identified deterministic tools.
5. Treat hosting, real provider verification, and a five-day history as unverified until evidence exists. Do not fabricate links, users, tests or commits.
6. Java source/bytecode targets 21; the installed host JDK is 25, while CI/container runtime uses 21.
