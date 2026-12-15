# Lab 10 — requirement-to-code map

Source: https://edu.info.uaic.ro/tehnologii-java/labs/lab_10.html (2026–2027).
Verified with the actual course server on 2026-12-08.

| Requirement | Implementation / evidence |
|---|---|
| Compulsory: health and metrics | Actuator in all seven apps, health/metrics/prometheus endpoints; management port 9081 for core |
| Compulsory: algorithm invocation counter | MeasuredOptimizer.java, vros.optimization.invocations |
| Compulsory: algorithm execution timer | MeasuredOptimizer.java, vros.optimization.duration, percentile histogram; records success and failure |
| Compulsory: SLF4J logging | WorkerListener, MeasuredOptimizer, OptimizationService, DistanceController; appropriate INFO/WARN/ERROR |
| Homework: Prometheus and Grafana installation | Tower-local pinned binaries, optional monitoring/compose.yml; promtool config check |
| Homework: scrape VROS | monitoring/prometheus.yml, live PromQL count = 13 |
| Homework: dashboard | monitoring/grafana/dashboards/vros.json, 8 panels verified via Grafana HTTP API |
| Homework: algorithm performance | BenchmarkController, scripts/demo_lab10.sh, docs/lab10/benchmark.csv (3 samples per size after warmup) |
| Homework: alerts | Grafana provisioning rules and webhook contact point; thresholds 80% heap and 2 s mean algorithm duration sustained 30 s |
| Homework: structured correlated logs | Boot logstash JSON, job ID in MDC, AMQP correlationId, HTTP X-Correlation-ID; live worker and two distance-instance log matches |
| Advanced: service discovery | Eureka; cloud-profile worker uses load-balanced RestClient with http://distance-service |
| Advanced: gateway and load balancing | api-gateway route lb://distance-service, 5/5 live distribution across 8092 and 8192 |
| Advanced: centralized configuration | Config Server native repository config-repo, all four VROS apps opt in via cloud profile |
| Advanced: development and production | Separate distance and worker dev/prod configuration files |
| Advanced: refresh without restart | DistanceSettings @RefreshScope, POST /actuator/refresh, changed environment label confirmed |
| Advanced: Vault | Vault profile, read-only policy, real VaultIntegrationTest verifies password, API key and database connection |

## Performance analysis

The measured workload uses one vehicle, sufficient capacity and deterministic distinct delivery coordinates. Each reported result is a median of three runs (one warm-up of size 5). Real HTTP calls are included, and a per-run leg cache avoids duplicated distance calculation. Median latency increases from 44.13 ms (5 deliveries) through 366.78 ms (10), 1376.13 ms (20) to 1725.58 ms (40). Greedy nearest-neighbor scans the remaining deliveries each step (quadratic number of candidate comparisons in this case). Measured end-to-end timing does not demonstrate a clean asymptotic curve because JIT warm-up, scheduling, connection reuse, distance calls, resilience behavior and concurrent monitoring affect it. This is a local microservice benchmark, not a production capacity estimate. The demo raises the worker's rate limit for measurement and uses the dev timeout/retry settings.

## Evidence and limitations

Default four application test suites: 46 passes, no failures, 2 opt-in PostgreSQL tests skipped before adding the Vault test. Vault test passed separately against a real local Vault and H2. Thus 47 tests have passed across runs; the Vault test is opt-in in the ordinary suite. All seven applications packaged successfully with compatibility checks enabled. Initial Spring Cloud 2026.0.0 required Boot 4.2; resolved by using 2025.1.5, without disabling the verifier.
The live demonstration verified HTTP services, discovery, config refresh, metrics, Grafana dashboard and rule provisioning. RabbitMQ listener startup was disabled for the HTTP-only demo. Full live PostgreSQL/RabbitMQ path is not yet verified (Tower has no container runtime). AMQP correlation is implemented but live logs were verified only across worker and distance services. Vault demonstrated real secret retrieval with a restricted read-only token and H2, not production Vault or PostgreSQL credential rotation. Local webhook notifications are not external email/SMS notifications. Do not use the dev profile, demo endpoints or dev-mode Vault on an untrusted network. Native Config Server uses a file repository, not a remote Git repository; only the refresh-scoped setting is demonstrated as dynamically refreshed. The worker's immutable resilience configuration is applied at startup; changing it requires restart or an explicit refresh-aware redesign.

Grafana alert delivery: verified firing notification at the local webhook receiver using a temporary threshold of 0.00001 s, with the original 2 s rule unchanged. See docs/lab10/alert-demo.txt.
