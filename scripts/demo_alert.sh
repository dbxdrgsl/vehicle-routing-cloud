#!/usr/bin/env bash
# Test alert delivery locally with a temporary low threshold; never edits committed production rules.
set -euo pipefail
cd "$(dirname "$0")/.."
root=$PWD
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
runtime="$root/.runtime/alert-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$runtime"
pids=()
cleanup(){ for p in "${pids[@]}"; do kill "$p" 2>/dev/null || true; done; wait || true; }
trap cleanup EXIT
for port in 8091 8092 9090 9095 3000; do
 if ss -ltn | awk '{print $4}' | grep -q ":$port$"; then echo "Port $port occupied; aborting"; exit 1; fi
done
start(){ local name=$1; shift; "$@" >"$runtime/$name.log" 2>&1 & pids+=("$!"); }
ready(){ for i in {1..120}; do curl -fsS --max-time 1 "$1" >/dev/null 2>&1 && return; sleep .5; done; return 1; }
start distance "$java" -Xmx192m -jar distance-service/target/distance-service-0.0.1-SNAPSHOT.jar
start worker "$java" -Xmx256m -jar optimization-worker/target/optimization-worker-0.0.1-SNAPSHOT.jar --spring.rabbitmq.listener.simple.auto-startup=false --management.health.rabbit.enabled=false --vros.benchmark.enabled=true
ready http://127.0.0.1:8092/actuator/health; ready http://127.0.0.1:8091/actuator/health
start prometheus "$root/.local-tools/prometheus-3.5.0.linux-amd64/prometheus" --config.file="$root/monitoring/prometheus.yml" --storage.tsdb.path="$runtime/prometheus" --web.listen-address=127.0.0.1:9090
ready http://127.0.0.1:9090/-/ready
start webhook python3 "$root/scripts/alert_receiver.py"
cp -r monitoring/grafana/provisioning "$runtime/provisioning"
python3 - "$runtime/provisioning/alerting/rules.yml" <<'PY'
import json,sys
p=sys.argv[1]; d=json.load(open(p))
r=d["groups"][0]["rules"][1]
r["title"]="Lab10 test — optimization duration over 0.00001 s"
r["for"]="0s"
r["data"][2]["model"]["conditions"][0]["evaluator"]["params"]=[0.00001]
json.dump(d,open(p,"w"),indent=2)
PY
export GF_PATHS_DATA="$runtime/grafana-data" GF_PATHS_LOGS="$runtime/grafana-logs" GF_PATHS_PROVISIONING="$runtime/provisioning" GF_SERVER_HTTP_ADDR=127.0.0.1 GF_SERVER_HTTP_PORT=3000
export VROS_DASHBOARDS_PATH="$root/monitoring/grafana/dashboards" VROS_ALERT_WEBHOOK_URL=http://127.0.0.1:9095/
export GF_SECURITY_ADMIN_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_urlsafe(24))')"
export GF_ANALYTICS_REPORTING_ENABLED=false GF_ANALYTICS_CHECK_FOR_UPDATES=false GF_PLUGINS_PREINSTALL_DISABLED=true
mkdir -p "$GF_PATHS_DATA/plugins" "$GF_PATHS_LOGS"
start grafana "$root/.local-tools/grafana-12.1.1/bin/grafana" server --homepath "$root/.local-tools/grafana-12.1.1"
ready http://127.0.0.1:3000/api/health
for i in {1..30}; do
 curl -fsS -X POST http://127.0.0.1:8091/demo/benchmark/5 >/dev/null
 if python3 - "$runtime/webhook.log" <<'PY'
import json,sys
for line in open(sys.argv[1]):
 try:
  event=json.loads(line)
  for a in event.get("alerts",[]):
   if a.get("status")=="firing" and a.get("labels",{}).get("alertname","").startswith("Lab10 test"):
    print("Verified Grafana webhook notification:",a["status"],a["labels"]["alertname"]);sys.exit(0)
 except ValueError: pass
sys.exit(1)
PY
 then echo "ALERT DELIVERY VERIFIED (temporary threshold); original 2s rule unchanged"; exit 0; fi
 sleep 2
done
echo "Alert not delivered during test; see $runtime"; exit 1
