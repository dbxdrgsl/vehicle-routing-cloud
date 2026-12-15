# Lab 9 — Microservices and Resilience Patterns
Official assignment: https://edu.info.uaic.ro/tehnologii-java/labs/lab_09.html

| Requirement | Implementation / demonstration |
|---|---|
| Compulsory: separate distance app | distance-service, DistanceController, GET /api/distance |
| Compulsory: REST call by OptimizationWorker | DistanceClient, injected by WorkerListener into GreedySolver; per-solve leg cache |
| Compulsory: different ports and unavailability | Worker 8091, distance 8092; scripts/demo_lab9.sh actually stops the distance process |
| Homework: independent business capability | delivery-request-service, POST /api/delivery-requests, GET /api/delivery-requests/{id}, private file-backed H2 DB |
| Homework: VROS integration | DeliveryRequestGateway forwards authenticated customer/admin requests, checks customer ownership; admin retains direct planned-delivery CRUD |
| Homework: retries | Resilience4j Retry; GET only, transient network errors and 500/502/503/504; 3 attempts with 100ms delay by default |
| Homework: timeout | HTTP connect and read timeouts, 600ms each by default, configurable per attempt (not a global deadline) |
| Homework: fallback | Local great-circle estimate, same mathematical algorithm, labelled LOCAL_FALLBACK in demo and counted in metrics |
| Homework: configurable policies | optimization-worker/src/main/resources/application.properties, DistanceClient.Settings |
| Homework: simulate/test failures | DistanceClientTest: transient recovery, slow HTTP, shutdown, raw comparison, non-retryable 400 |
| Advanced: circuit breaker | CLOSED -> OPEN -> HALF_OPEN -> CLOSED tested using real local HTTP responses |
| Advanced: bulkhead | Concurrent calls with a single permit; excess work falls back while admitted call completes |
| Advanced: rate limiter | One permit per window in test; excess calls fall back without reaching server |
| Advanced: metrics and comparison | Resilience4j Micrometer binders + Boot Actuator; raw worker on 8094 fails when resilient worker succeeds |

## Design rationale and boundaries
Call nesting: rate limiter -> semaphore bulkhead -> circuit breaker -> retry -> HTTP call. Fallback is outside the chain. Rate limits and breaker count logical calls, not every HTTP attempt; the bulkhead holds its permit across retries. The circuit breaker does not count client errors or rejections by the outer admission controls. A 600ms connect/read timeout is per attempt, not an overall deadline; total wall time may include multiple connection/read waits and retry delays. Do not retry non-idempotent request submissions; the gateway currently returns an explicit 503 when unavailable. The raw comparison disables resilience decorators and fallback while keeping the same HTTP timeout.
Distance is estimated using Haversine (straight-line, not road-network routing). Fallback preserves this approximation without depending on the external service; identical values are intentional. The worker limits duplicate remote calculations with a per-solve cache.

Customer submission has been moved out of the public customer-facing direct delivery creation path. Existing VROS delivery records remain the administrator-managed planning model. The request service owns submissions, has no dependency on the VROS database, and can be deployed independently; customer IDs are references. Automatic approval/import of requests into routing deliveries is not implemented. Existing Lab 6 HTTP demonstration scripts predate this change. Internal microservices bind to loopback by default; do not expose them publicly without service authentication and network controls. No remote push/deployment was performed.

## Test evidence (2026-12-08)
- Core: 30 discovered, 28 passed, 2 opt-in PostgreSQL tests skipped.
- Distance service: 3 passed.
- Delivery request service: 2 passed.
- Worker: 12 passed (7 new resilience tests and 5 previous worker/solver tests).
- Total: 47 discovered, 45 passed, 2 skipped.
- Live demo: separate Spring Boot processes on 8091–8094; healthy and retry results REMOTE; slow and stopped distance service results LOCAL_FALLBACK; raw worker HTTP 500; delivery request POST and GET returned identical persisted record; Actuator listed resilience metrics.
- Live demo intentionally disabled AMQP listeners because Docker/RabbitMQ and PostgreSQL are not available on Tower. Full broker-to-worker-to-core round trip and secured gateway against live services have not been verified.
