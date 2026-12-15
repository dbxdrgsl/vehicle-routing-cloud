# VROS — Lab 9: Microservices and Resilience Patterns

Continues Lab 8 while restoring the independent optimization worker. Four independently deployable Maven/Spring Boot applications; Java 21.

| Application | Default port | Responsibility |
|---|---:|---|
| VROS core (root) | 8081 | Identity, scenarios, routing records, optimization job orchestration |
| optimization-worker | 8091 | Asynchronous route optimization and resilient REST distance client |
| distance-service | 8092 | Distance estimation and opt-in fault injection |
| delivery-request-service | 8093 | Customer request submission and private persistent H2 storage |

## Build and test

On Tower:
```bash
export JAVA_HOME="$HOME/.local/share/jdk21"
export PATH="$JAVA_HOME/bin:$PATH"
mvn="$(find "$HOME/.m2/wrapper/dists" -path '*/bin/mvn' | head -1)"
for p in . distance-service delivery-request-service optimization-worker; do
  "$mvn" -f "$p/pom.xml" package || break
done
```

With Maven on PATH, use mvn directly. No external database required for default unit/module tests.

## Live local demonstration (without RabbitMQ)
```bash
./scripts/demo_lab9.sh
```
Starts three services plus a raw comparison worker, exercises remote REST, simulated failures, timeout, fallback, database-backed submission and metrics, stops only its own processes. Ports 8091–8094 must be free. It uses a temporary H2 database and disables RabbitMQ listeners for this HTTP-only demonstration.

## Full stack
On a computer with Docker, run docker compose up -d from the root (PostgreSQL 5439, RabbitMQ 5672). Build each application, start the distance and delivery-request services and the worker jars, then the VROS root application using its dev profile for local-only testing or prod with a configured secret and admin credentials. To use the production security profile, follow the retained Lab 8 reference README with the Lab 9 database name/port. Do not expose the dev profile externally.

## Presentation
1. Explain distance-service and worker REST interaction. Stop the distance service, compare raw and resilient results.
2. Show separate delivery-request-service DB and API. Customer POST /api/delivery-requests through VROS; admin GET by UUID. Direct POST /api/deliveries is now admin-only and represents planning records, not incoming requests.
3. Show DistanceClient and its configurable policies. Run DistanceClientTest.
4. Explain CLOSED, OPEN, HALF_OPEN, bulkhead and rate limiter tests.
5. Inspect http://127.0.0.1:8091/actuator/metrics and individual resilience4j metrics.

See LAB9_REQUIREMENTS_CODE_MAP.md for all requirements, results and limitations. The prior lab notes are historical references.
