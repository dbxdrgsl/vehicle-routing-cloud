#!/usr/bin/env bash
# Local-only demo. Build jars first; no running broker is necessary for this HTTP-only demonstration.
set -euo pipefail
cd "$(dirname "$0")/.."
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
tmp=$(mktemp -d)
pids=()
cleanup(){ for p in "${pids[@]}"; do kill "$p" 2>/dev/null || true; done; wait || true; rm -rf "$tmp"; }
trap cleanup EXIT
for port in 8091 8092 8093 8094; do
 if ss -ltn | awk '{print $4}' | grep -q ":$port$"; then echo "Port $port already occupied; aborting without touching existing services"; exit 1; fi
done
"$java" -jar distance-service/target/distance-service-0.0.1-SNAPSHOT.jar --distance.demo.enabled=true >"$tmp/distance.log" 2>&1 & distance=$!; pids+=("$distance")
"$java" -jar optimization-worker/target/optimization-worker-0.0.1-SNAPSHOT.jar --spring.rabbitmq.listener.simple.auto-startup=false --management.health.rabbit.enabled=false >"$tmp/worker.log" 2>&1 & pids+=("$!")
"$java" -jar delivery-request-service/target/delivery-request-service-0.0.1-SNAPSHOT.jar --spring.datasource.url="jdbc:h2:file:$tmp/requests" >"$tmp/requests.log" 2>&1 & pids+=("$!")
"$java" -jar optimization-worker/target/optimization-worker-0.0.1-SNAPSHOT.jar --server.port=8094 --distance.resilience.enabled=false --spring.rabbitmq.listener.simple.auto-startup=false --management.health.rabbit.enabled=false >"$tmp/raw.log" 2>&1 & pids+=("$!")
for port in 8091 8092 8093 8094; do
 for i in {1..60}; do if curl -fsS --max-time 1 "http://127.0.0.1:$port/actuator/health" >/dev/null 2>&1; then break; fi; sleep .5; done
 if ! curl -fsS --max-time 1 "http://127.0.0.1:$port/actuator/health" >/dev/null; then tail -30 "$tmp/"*.log; exit 1; fi
done
q='lat1=47&lon1=27&lat2=48&lon2=27'
get(){ curl -fsS --max-time 5 "http://127.0.0.1:8091/demo/distance?$q"; echo; }
fault(){ curl -fsS -X POST "http://127.0.0.1:8092/demo/fault?$1"; }
echo 'HEALTHY'; get
echo 'TRANSIENT FAILURES'; fault 'failNext=2'; get
echo 'SLOW SERVICE'; fault 'delayMs=1500'; get; fault 'delayMs=0'
echo 'PERSIST REQUEST'; body=$(curl -fsS -X POST -H 'Content-Type: application/json' -d '{"customerId":42,"quantity":3,"notes":"books"}' http://127.0.0.1:8093/api/delivery-requests); echo "$body"
id=$(python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])' <<<"$body")
curl -fsS "http://127.0.0.1:8093/api/delivery-requests/$id"; echo
echo 'STOP DISTANCE SERVICE'; kill "$distance"; wait "$distance" || true
echo 'RESILIENT'; get
echo 'RAW'; curl -sS -o /dev/null -w 'HTTP %{http_code}\n' --max-time 5 "http://127.0.0.1:8094/demo/distance?$q"
echo 'METRIC NAMES'; curl -fsS http://127.0.0.1:8091/actuator/metrics | python3 -c 'import json,sys; print("\n".join(n for n in json.load(sys.stdin)["names"] if n.startswith(("resilience4j","vros.distance"))))'
echo 'DEMO COMPLETE'
