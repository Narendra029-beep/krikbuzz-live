# AI usage disclosure

Codex assisted architecture, Java and TypeScript implementation, database migrations, UI, tests, debugging, infrastructure and documentation. Parallel coding agents were used with separate backend/frontend/infrastructure ownership, as explicitly requested. The primary agent integrated changes and maintained verification records. The human supplied the specification, authorized autonomous local development and public GitHub publication, and confirmed that hosting is unavailable and Gemini credentials will be supplied later.

Important instruction summary: build a Java 21/Spring Boot + React cricket centre with exact REST/native WebSocket contracts, durable replay, secure authentication, real moderation, grounded match answers, testing and honest submission evidence. Do not invent tests, activity, secrets, links or a five-day history.

## Runtime providers

Gemini is the configured primary provider through a server-side abstraction. Model selection uses `GEMINI_MODEL`; credentials use `GEMINI_API_KEY`. Provider traffic additionally requires `APP_AI_DAILY_LIMIT` greater than zero. This defaults to zero to avoid unauthorized charges. No real Gemini request was authorized by providing credentials during the initial build; live provider checks must remain BLOCKED until executed.

The score stream never waits for AI. Commentary has a fact-based deterministic fallback; the model currently selects verified sentence variants, labeled `ai-selected`, rather than generating unrestricted prose. Moderation fails closed if real provider approval cannot be obtained. Ask optionally uses structured model intent selection, then renders verified server facts and refuses unsupported questions. A durable summary worker lets the provider curate three recorded highlight identifiers and a fixed opener; the server renders their actual values. Summaries distinguish `deterministic` from `ai-curated-verified-facts`. These constrained forms deliberately limit expressive prose to prevent invented claims.

## Limitations and quota

A continuously running two-second simulator creates 43,200 delivery commentary opportunities daily (30/minute). One-request-per-ball plus moderation/questions is unlikely to fit a small free allowance. Google documents project-level RPM/TPM/RPD limits and model-dependent pricing: [rate limits](https://ai.google.dev/gemini-api/docs/rate-limits), [pricing](https://ai.google.dev/gemini-api/docs/pricing). Check the actual account before enabling provider calls. Daily token/financial usage cannot be verified without a configured model account. If each call used 400 input and 60 output tokens, commentary alone would use an illustrative 17.28M input and 2.592M output tokens/day. Multiply by the selected model's current published per-token rates; no cost or future free quota is promised.

Model mistakes, multilingual moderation gaps and provider downtime remain possible. Structured parsing and fact identifiers reduce unsupported claims; they do not constitute a general proof of model correctness. Read source and walkthroughs before making any personal competition declaration. No declaration or competition form was submitted on the user's behalf.
