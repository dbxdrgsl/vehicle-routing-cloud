# Lab 10 presentation guide

Run build_lab10.sh and demo_lab10.sh from the repository root (see README).
Show MeasuredOptimizer and the two named Micrometer metrics. Timer units are seconds in Actuator/Prometheus; CSV reports milliseconds.
Show structured JSON jobId and matching logs in worker/distance instances; explain that high-cardinality IDs belong in logs, not metric labels.
Show Eureka registry and two instances, then use gateway /api/instance repeatedly.
Show Config Server /distance-service/dev and /distance-service/prod. Change the native repo dev label and POST /actuator/refresh for the instance; the demo uses a temporary repository.
Show Prometheus query sum(vros_optimization_invocations_total), the Grafana dashboard, and two alert rules. Use demo_alert.sh for controlled firing. Use demo_vault.sh for real restricted secret retrieval.

## Interactive local dashboard (after building, on Tower)

Start desired VROS services in separate terminals; bind to loopback.
For a minimal monitoring demo, start distance-service and worker:
```bash
java -jar distance-service/target/distance-service-0.0.1-SNAPSHOT.jar
java -jar optimization-worker/target/optimization-worker-0.0.1-SNAPSHOT.jar --spring.rabbitmq.listener.simple.auto-startup=false --management.health.rabbit.enabled=false --vros.benchmark.enabled=true
```
Run Prometheus from the root (separate terminal):
```bash
mkdir -p .runtime/interactive
.local-tools/prometheus-3.5.0.linux-amd64/prometheus --config.file=monitoring/prometheus.yml --storage.tsdb.path=.runtime/interactive/prometheus --web.listen-address=127.0.0.1:9090
```
Start python3 scripts/alert_receiver.py in another terminal. Then run Grafana with a password you choose:
```bash
export GF_PATHS_DATA="$PWD/.runtime/interactive/grafana-data"
export GF_PATHS_LOGS="$PWD/.runtime/interactive/grafana-logs"
export GF_PATHS_PROVISIONING="$PWD/monitoring/grafana/provisioning"
export GF_SERVER_HTTP_ADDR=127.0.0.1 GF_SERVER_HTTP_PORT=3000
export VROS_DASHBOARDS_PATH="$PWD/monitoring/grafana/dashboards"
export VROS_ALERT_WEBHOOK_URL=http://127.0.0.1:9095/
read -rs -p "Grafana admin password: " GF_SECURITY_ADMIN_PASSWORD; echo
export GF_SECURITY_ADMIN_PASSWORD
mkdir -p "$GF_PATHS_DATA/plugins" "$GF_PATHS_LOGS"
.local-tools/grafana-12.1.1/bin/grafana server --homepath "$PWD/.local-tools/grafana-12.1.1"
```
Browse http://127.0.0.1:3000/d/vros-observability and sign in as admin with the password set at initial startup. To generate actual workload, run curl -X POST http://127.0.0.1:8091/demo/benchmark/20. Observe metrics and logs. Press Ctrl-C in each terminal to stop your services. Do not share the demo endpoints externally.

The full PostgreSQL/RabbitMQ setup is documented in README; the local benchmark intentionally does not need those dependencies.
