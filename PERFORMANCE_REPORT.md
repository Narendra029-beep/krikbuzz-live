# Performance report

Actual network load execution is pending the corrected packaged runtime. No latency or throughput success is claimed yet.

## Reproducible method

```sh
python scripts/ws_load.py --base http://localhost:8080 --clients 50 --duration 120 --output artifacts/ws-load.json
python scripts/ws_load.py --base http://localhost:8080 --ws-bases http://localhost:8080,http://localhost:8081 --clients 50 --duration 120 --output artifacts/ws-cross-instance.json
```

The dependency-free script opens native RFC6455 clients, records sequence/order/duplicate data, deliberately disconnects and reconnects five clients, and compares each client with committed PostgreSQL-backed REST history at the end. It excludes replay samples from live latency measurements. Sequence coverage and latency are reported separately; every observed healthy live delivery must arrive within 1,000ms for the latency check to pass. Persisted timestamps also measure generation intervals. Required fields include client count, duration, expected/observed deliveries, missing/duplicate/out-of-order counts, median/p95/p99/max latency and reconnect outcome.

## Environment and limits

Local Windows host: 8GB RAM, JDK25 compiling Java21 target, Docker Desktop29.7.2 with approximately3.8GB assigned to Linux containers, PostgreSQL17 and Redis7.4. Heavy concurrent Java/Node/Docker builds caused paging; tests are serialized. This is not a production sizing experiment. Host/runtime/client share the computer clock for local tests; public testing would require clock synchronization or an explicitly reported offset.

No public host was supplied, so public-network latency, distributed-clock effects and large-scale capacity are BLOCKED. Do not extrapolate a 50-client local result to100,000 or one million fans. Read `ARCHITECTURE.md` for proposed scaling work, not a verified capacity claim.
