# A beginner's walkthrough

Krikbuzz Live simulates a fictional cricket match. It does not scrape a commercial cricket website or claim to report a real fixture. A fan can watch without logging in. Creating an account enables predictions and chat; chat publication requires a configured moderation provider.

## Follow one delivery

1. `Simulator.run` checks periodically whether another ball is due.
2. `MatchService.tick` opens a transaction and locks the `demo` match row. A second instance waits, then checks the newly persisted due time.
3. `Cricket.apply` calculates runs, wickets, legal balls, strike and player statistics. This class has no database or model dependency.
4. The service stores the delivery, updated snapshot, prediction outcomes and a durable outbox event together.
5. Commit makes all those writes visible. A socket writer reads committed events and sends native JSON.
6. `frontend/src/live.ts` checks the sequence, applies only contiguous balls and updates React state. The UI redraws the score.
7. A separate AI worker may enrich commentary later. Its event refers to the original ball sequence, so it cannot create a second delivery.

## Follow a login

The React form sends email/password over `/api/auth/login`. Spring validates the request, normalizes the email and checks BCrypt. A successful response contains a random bearer token and public user details. The server stores only the token hash and expiry. Later protected requests send the bearer header; the security filter resolves the user from the database and enforces the role. Logout deletes the token record. Public signup cannot choose an admin role.

## Follow a prediction

The UI shows the server's eligible innings/over and three buckets. A submission acquires the same row lock as delivery generation. If any delivery has started that over, including a wide/no-ball, the server rejects it. The unique database key stops duplicate requests. At over completion, actual runs including extras determine points. A conditional update prevents awarding points twice. A partial terminal over is scored on its actual runs; never-played overs are void.

## Follow a reconnect

The browser remembers its highest contiguous sequence and cached score. A new connection supplies `since`. The server first replays all larger persisted balls through a committed watermark, then follows the outbox and suppresses duplicates. A delivery committed during replay is either included in the replay or subsequently read from the durable outbox; it is not dependent on a transient Redis message. The frontend buffers out-of-order arrivals, fetches missing balls when a gap exists and ignores repeated sequences.

## Follow a question or chat message

Ask reads a consistent match snapshot, identifies a supported statistical intent and calculates facts server-side. The language model has no SQL credentials or arbitrary tools. Unsupported and future questions are refused. If a provider is unavailable, supported deterministic answers remain possible. Commentary is queued separately from scores. Read `AI_USAGE_LOG.md` for the exact source labels and limitations.

For chat, authentication and the rolling limiter run before moderation. A real model must approve the untrusted text. Rejected content is never stored or broadcast. Provider failure returns an explicit unavailable error. React displays approved text safely.

## Run and inspect

Start with `docker compose up --build -d`, visit localhost:8080, and open browser developer tools. Observe GET `/api/matches`, the `/ws` connection and JSON frames. Disconnect network temporarily, then reconnect and compare sequences. Open PostgreSQL in a separate development tool to inspect `balls` and `event_outbox`; do not edit live data during a test. Use your own disposable signup account rather than an admin credential.

Read `CODE_WALKTHROUGH.md` next, then rehearse the explanations in `INTERVIEW_PREPARATION.md`. If a feature is marked blocked or partial in the final audit, explain that honestly. Running generated software does not automatically mean understanding every line.
