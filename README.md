# VROS — Lab 10: Cloud-Native Applications with Spring Cloud

Assignment: https://edu.info.uaic.ro/tehnologii-java/labs/lab_10.html (2026–2027).
Built from Lab 9, commit daaac27. Earlier laboratory projects are unchanged.
Java 21, Spring Boot 4.1.1, compatible Spring Cloud 2025.1.5.

## Applications

| Application | Default port | Purpose |
|---|---:|---|
| VROS core | 8081 (management 9081) | Auth, routing, optimization orchestration |
| OptimizationWorker | 8091 | Measured algorithm, resilient distance client |
| Distance service | 8092 (second instance 8192) | Distance calculation |
| Delivery request service | 8093 | Request intake and independent H2 database |
| Gateway | 8090 | Load-balanced route to distance service |
| Eureka | 8761 | Registration and discovery |
| Config Server | 8888 | Native external configuration repository |

Prometheus 9090, Grafana 3000, Vault 8200 and local alert receiver 9095.

## Build on Tower

```bash
export JAVA_HOME="$HOME/.local/share/jdk21"
export PATH="$JAVA_HOME/bin:$PATH"
export MVN_BIN="$(find "$HOME/.m2/wrapper/dists" -path '*/bin/mvn' | head -1)"
./scripts/build_lab10.sh
```

On other systems use Java 21 and Maven on PATH. The monitoring binaries are already installed on Tower under ignored .local-tools; other Linux hosts may install the versions specified in monitoring/compose.yml and vault/compose.yml, or obtain the same archives from upstream.

## Reproducible demos (no container runtime required on Tower)

```bash
./scripts/demo_lab10.sh
./scripts/demo_vault.sh
./scripts/demo_alert.sh
```

The first script starts Config Server, Eureka, two distance instances, gateway, worker, request service, Prometheus and Grafana. It verifies gateway distribution, a worker service-name call, external configuration and refresh, a real HTTP benchmark, Actuator metrics, cross-service correlation, scraped data and dashboard/alert provisioning. The Vault demo starts an isolated dev-mode Vault, creates throwaway secrets and a read-only token, verifies write denial and runs a real Spring Cloud Vault integration test. The alert demo uses a temporary low threshold to exercise local notification delivery, without changing committed alert thresholds.

All scripts bind internal demo services to loopback, abort if their ports are already occupied, and stop only processes they started. Runtime data and logs are ignored by Git. Grafana receives an ephemeral administrator password for the automated run, not stored in Git. For interactive monitoring, start the services manually using the instructions in docs/lab10/PRESENTATION.md. The automated test does not leave a running server behind.

## Full stack

On a host with Docker use root docker compose up -d (PostgreSQL 5440, RabbitMQ 5672). Build all applications. Start config/discovery, distance, requests, worker and gateway. Start VROS with the appropriate profiles, configured credentials and JWT secret. Use the core management port 9081 for scraping. On Linux, monitoring/compose.yml can run the monitor using host networking. Do not expose local demo endpoints or Vault dev mode to untrusted networks. Use TLS, service identity, network controls and properly managed Vault in production.

See LAB10_REQUIREMENTS_CODE_MAP.md and docs/lab10/ for evidence and limitations.
