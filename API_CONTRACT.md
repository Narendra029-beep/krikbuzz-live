# API contract

Base path `/api`. Native WebSocket path `/ws` has no STOMP or Socket.IO requirement. Request/response bodies are JSON. Unknown JSON fields are rejected. Public viewing needs no account. Protected requests use `Authorization: Bearer <token>`. Sequence numbers are positive integers and never reset for `demo`; `since=0` requests all recorded deliveries.

## Required endpoints

| Method and path | Authentication | Body / response |
|---|---|---|
| GET `/api/health` | Public | `200 {"status":"ok"}`; process liveness, not a dependency-readiness guarantee |
| POST `/api/auth/signup` | Public, rate limited | `{email,password,name}` → `201 {token,user}` |
| POST `/api/auth/login` | Public, rate limited | `{email,password}` → `200 {token,user}` |
| GET `/api/matches` | Public | `200 Snapshot[]`, always containing `id:"demo"` once initialized |
| GET `/api/matches/:id/balls?since=<seq>` | Public | `200 {balls:Ball[]}`; every stored ball with larger seq, ascending, no silent truncation |
| WS `/ws?matchId=<id>&since=<seq>` | Public | Native JSON event stream; replay then live |
| POST `/api/matches/:id/predictions` | Fan/admin | `{innings,over,bucket}` → `201 Prediction`; conflict if locked/duplicate |
| GET `/api/matches/:id/leaderboard` | Public | `200 LeaderboardEntry[]` for current cycle |
| POST `/api/matches/:id/chat` | Fan/admin | `{text}` → `201 ChatMessage`; only after moderation approval |
| POST `/api/matches/:id/ask` | Public, rate limited | `{question}` → `200 {answer,...traceability metadata}` |
| POST `/api/matches/:id/simulate` | Admin only | No body required; `200 Ball`, forcing one transactional delivery |

## Authentication

```json
{"email":"fan@example.com","password":"SecurePassword123!","name":"Cricket Fan"}
```

Passwords require 12–72 characters; use ASCII for evaluator passwords within BCrypt's byte limit. Names are nonempty, at most 60 characters. Emails are trimmed/lowercased, at most 254 characters and must pass email validation. Signup never accepts a role.

```json
{"token":"opaque-random-bearer-token","user":{"id":"uuid","email":"fan@example.com","name":"Cricket Fan","role":"fan"}}
```

Tokens expire server-side (default 12 hours). Never use example text as a real token. Logout revokes the current token: POST `/api/auth/logout`; GET `/api/auth/me` returns the current public user. Both require a bearer token. A missing/invalid token returns 401. A fan calling `/simulate` returns 403.

## Snapshot and balls

`Snapshot` includes `id`, numeric `seq`, numeric `cycleId`, `innings`, `over`, `overs`, `legalBalls`, `totalRuns`, `wickets`, `target`, `runRate`, `requiredRunRate`, `status`, `teams`, `battingTeam`, `bowlingTeam`, `striker`, `nonStriker`, `bowler`, `batters`, `bowlers`, `recentBalls`, `eligiblePrediction` and result/transition flags. `target=0` means no chase yet. `eligiblePrediction` is null or `{innings,over}`.

Batters expose `name,runs,balls,fours,sixes,out,strikeRate`; bowlers expose `name,runs,wickets,legalBalls,economy`. `overs` is legal balls divided by six with remainder, never decimal division. A wide/no-ball increases extras, not legal balls.

```json
{"type":"ball","matchId":"demo","seq":1,"cycleId":1,"innings":1,"over":1,"delivery":1,"legalBalls":1,"striker":"Arin Mehra","nonStriker":"Dev Sethi","bowler":"Gautam Pillai","runs":1,"extras":0,"extraType":"","totalDeliveryRuns":1,"wicket":false,"wicketType":"","totalRuns":1,"wickets":0,"timestamp":"2026-12-22T15:00:00Z","commentary":"Arin Mehra adds a single.","commentaryStatus":"fallback","snapshot":{}}
```

This is a schema illustration; actual `snapshot` contains the complete state. `runs` counts batter runs, `extras` are additional runs, `extraType` is `WD`, `NB` or empty. `over` is one-based; `delivery` identifies the next legal delivery position and may repeat for illegal balls. Commentary updates refer to the same delivery `seq`. Clients must not advance the ball cursor for other event types.

WebSocket invalid subscriptions are closed. Connections can receive `ball`, `commentary`, `chat`, `leaderboard`, `prediction_result`, `innings_end`, `match_end`, `match_start` and transition events. Each ball is committed before transmission. Ping frames maintain liveness; clients do not need custom acknowledgements. A future `since` is rejected with an error event and close. Third-party native clients may omit Origin; browser Origin must be allowlisted.

## Predictions and leaderboard

```json
{"innings":1,"over":5,"bucket":"6-10"}
```

Only `0-5`, `6-10`, `11+` are accepted. Innings are 1–2, overs 1–20. Use the server snapshot's eligible over. The first delivery of an over, including WD/NB, locks submissions. A user has one prediction per cycle/innings/over. Matching bucket gives 10 points, adjacent gives 3, opposite gives 0. Extras count. A partially completed terminal over is scored on actual runs; unplayed future overs are voided.

`Prediction` includes `id,cycleId,innings,over,bucket,status,points` (pending points may be null). GET `/api/matches/:id/predictions` returns `{predictions:[...]}` and requires authentication. `LeaderboardEntry` includes `rank,userId,name,totalPoints,correctPredictions,totalPredictions,accuracy`. Accuracy counts settled, nonvoid predictions; ties use points, correct count, name and user ID deterministically.

## Chat and Ask

Chat text must be nonempty, at most 500 characters. Exactly five attempts per user in a rolling ten-second window are admitted; the sixth returns 429. Rejected attempts still consume a slot, so unavailable AI cannot be used to bypass request limits. Abusive content returns 422 without persistence/broadcast; missing provider/budget returns 503. GET `/api/matches/:id/chat` returns `{messages:ChatMessage[]}` publicly. Messages expose `id,userId,name,text,timestamp`.

Ask question text is nonempty and at most 500 characters. Guest limit is 15 requests/minute per remote address. Responses always include `answer` and may include source/sequence metadata. Supported statistical questions use verified database facts; unsupported, future or unrelated requests receive a refusal rather than invented data. Provider calls never have arbitrary SQL access.

## Additional endpoints

- GET `/api/matches/:id`: complete snapshot, public.
- GET `/api/matches/:id/scorecard`: `{cycleId,innings:Snapshot[]}`, public; includes persisted completed-innings player statistics and the current innings, in innings order.
- GET `/api/matches/:id/summaries`: `{summaries:[{cycleId,innings,text,highlights,source}]}`, public, current cycle. Three factual highlights; source is disclosed. Optional asynchronous curation emits `type:"innings_summary"` with the same cycle/innings and verified facts.
- GET `/api/push/key`: public `{enabled,publicKey}`. Disabled until VAPID is configured.
- POST `/api/push/subscriptions`: authenticated `{endpoint,keys:{p256dh,auth}}` → `201 {id}`. Browser-generated subscription only; at most ten devices/user.
- DELETE `/api/push/subscriptions`: authenticated `{endpoint}` → `{ok:true}`; only the current user's subscription is removed.

## Errors

Errors use `{"error":"safe user-facing explanation"}`. 400 invalid fields/JSON/cursor; 401 authentication required or invalid token; 403 insufficient role; 404 unknown match; 409 duplicate/locked/conflicting request; 413 request too large; 422 rejected chat; 429 rate limited; 500 unexpected error; 503 storage/provider unavailable. No stack traces, passwords, tokens or provider keys appear in responses. Transport/proxy behavior may close oversized requests before application handling. See executed contract checks in `TEST_REPORT.md`.
