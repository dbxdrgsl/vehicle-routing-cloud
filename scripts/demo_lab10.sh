#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
root=$PWD
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
runtime="$root/.runtime/demo-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$runtime"
pids=()
cleanup(){ for p in "${pids[@]}"; do kill "$p" 2>/dev/null || true; done; wait || true; }
trap cleanup EXIT
for port in 8761 8888 8090 8091 8092 8192 8093 9090 9095 3000; do
 if ss -ltn | awk '{print $4}' | grep -q ":$port$"; then echo "Port $port occupied; aborting"; exit 1; fi
done
start(){ local name=$1; shift; "$@" >"$runtime/$name.log" 2>&1 & pids+=("$!"); }
health(){ local port=$1; for i in {1..100}; do if curl -fsS --max-time 1 "http://127.0.0.1:$port/actuator/health" >/dev/null 2>&1; then return; fi; sleep .4; done; echo "Health failed on $port, see $runtime"; return 1; }
jar(){ echo "$root/$1/target/$1-0.0.1-SNAPSHOT.jar"; }
cp -r config-repo "$runtime/config-repo"
start config "$java" -Xmx256m -jar "$(jar config-server)" --spring.cloud.config.server.native.search-locations="file:$runtime/config-repo"
start discovery "$java" -Xmx256m -jar "$(jar discovery-server)"
health 8888; health 8761
echo 'CONFIG PROFILES'
for profile in dev prod; do curl -fsS "http://127.0.0.1:8888/distance-service/$profile" | python3 -c 'import json,sys; p=json.load(sys.stdin); print(p["profiles"],[(x["source"].get("distance.environment-label")) for x in p["propertySources"] if "distance.environment-label" in x["source"]])'; done
start distance-a "$java" -Xmx256m -jar "$(jar distance-service)" --spring.profiles.active=cloud,dev
start distance-b "$java" -Xmx256m -jar "$(jar distance-service)" --spring.profiles.active=cloud,dev --server.port=8192
start requests "$java" -Xmx256m -jar "$(jar delivery-request-service)" --spring.profiles.active=cloud,dev --spring.datasource.url="jdbc:h2:file:$runtime/requests"
start gateway "$java" -Xmx256m -jar "$(jar api-gateway)"
start worker "$java" -Xmx384m -jar "$(jar optimization-worker)" --spring.profiles.active=cloud,dev --spring.rabbitmq.listener.simple.auto-startup=false --management.health.rabbit.enabled=false --vros.benchmark.enabled=true --distance.rate-limit=100000
health 8092; health 8192; health 8093; health 8090; health 8091
echo 'GATEWAY DISTRIBUTION'
python3 - <<'PY'
import urllib.request,json,time,collections
u="http://127.0.0.1:8090/api/instance"
for attempt in range(45):
    results=[]
    for i in range(10):
        try:
            with urllib.request.urlopen(u,timeout=2) as r: results.append(json.load(r)["instance"])
        except Exception: pass
    if len(set(results))==2:
        print(dict(collections.Counter(results)));break
    time.sleep(1)
else: raise SystemExit("Both instances not observed")
PY
echo 'DISCOVERY-BASED WORKER CALL'
curl -fsS "http://127.0.0.1:8091/demo/distance?lat1=47&lon1=27&lat2=48&lon2=27"; echo
echo 'REFRESH WITHOUT RESTART'
curl -fsS http://127.0.0.1:8092/api/instance; echo
sed -i 's/development/development-refreshed/' "$runtime/config-repo/distance-service-dev.yml"
curl -fsS -X POST http://127.0.0.1:8092/actuator/refresh; echo
curl -fsS http://127.0.0.1:8092/api/instance; echo
# Installations scoped to project, local bind only.
start prometheus "$root/.local-tools/prometheus-3.5.0.linux-amd64/prometheus" --config.file="$root/monitoring/prometheus.yml" --storage.tsdb.path="$runtime/prometheus" --web.listen-address=127.0.0.1:9090
for i in {1..120}; do curl -fsS --max-time 1 http://127.0.0.1:9090/-/ready >/dev/null 2>&1 && break; sleep .5; done
curl -fsS http://127.0.0.1:9090/-/ready >/dev/null
start webhook python3 "$root/scripts/alert_receiver.py"
export GF_PATHS_DATA="$runtime/grafana-data" GF_PATHS_LOGS="$runtime/grafana-logs" GF_PATHS_PROVISIONING="$root/monitoring/grafana/provisioning" GF_SERVER_HTTP_ADDR=127.0.0.1 GF_SERVER_HTTP_PORT=3000
export VROS_DASHBOARDS_PATH="$root/monitoring/grafana/dashboards" VROS_ALERT_WEBHOOK_URL=http://127.0.0.1:9095/
export GF_SECURITY_ADMIN_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_urlsafe(24))')"
export GF_ANALYTICS_REPORTING_ENABLED=false GF_ANALYTICS_CHECK_FOR_UPDATES=false GF_PLUGINS_PREINSTALL_DISABLED=true
mkdir -p "$GF_PATHS_DATA/plugins" "$GF_PATHS_LOGS"
start grafana "$root/.local-tools/grafana-12.1.1/bin/grafana" server --homepath "$root/.local-tools/grafana-12.1.1"
echo 'BENCHMARK (real HTTP distances)'
python3 - "$runtime/benchmark.csv" <<'PY'
import csv,json,sys,statistics,urllib.request
out=sys.argv[1]
def run(n):
    req=urllib.request.Request("http://127.0.0.1:8091/demo/benchmark/"+str(n),method="POST")
    with urllib.request.urlopen(req,timeout=60) as r: x=json.load(r)
    assert x["assigned"]==n,x
    return x
run(5)
with open(out,"w") as f:
    w=csv.writer(f);w.writerow(["deliveries","run","elapsed_ms","job_id"])
    for n in (5,10,20,40):
        runs=[]
        for i in range(3):
            x=run(n);w.writerow([n,i+1,x["elapsedMs"],x["jobId"]]);runs.append(x["elapsedMs"])
        print(n,"deliveries, median ms",round(statistics.median(runs),2),flush=True)
PY
echo 'WORKER ACTUATOR'
for metric in vros.optimization.invocations vros.optimization.duration; do curl -fsS "http://127.0.0.1:8091/actuator/metrics/$metric"; echo; done
echo 'CORRELATION'
python3 - "$runtime" <<'PY'
import pathlib,json,csv,sys
p=pathlib.Path(sys.argv[1]);job=next(csv.DictReader((p/"benchmark.csv").open()))["job_id"]
for name in ("worker","distance-a","distance-b"):
  lines=[]
  for l in (p/(name+".log")).open():
    try:
      o=json.loads(l)
      if o.get("jobId")==job: lines.append(o.get("message"))
    except ValueError: pass
  print(name,job,len(lines),lines[:2])
  assert lines, name
PY
echo 'PROMETHEUS SCRAPE'
scraped=false
for i in {1..60}; do
 if curl -fsSG http://127.0.0.1:9090/api/v1/query --data-urlencode 'query=sum(vros_optimization_invocations_total)' 2>/dev/null | python3 -c 'import sys,json; r=json.load(sys.stdin)["data"]["result"]; assert r and float(r[0]["value"][1])>=13; print(r[0]["value"][1])' 2>/dev/null; then scraped=true; break; fi; sleep 1
done
"$scraped" || { echo "Prometheus invocation metric not scraped"; exit 1; }
echo 'GRAFANA DASHBOARD + RULES'
for i in {1..50}; do
 if curl -fsS -u "admin:$GF_SECURITY_ADMIN_PASSWORD" http://127.0.0.1:3000/api/dashboards/uid/vros-observability > "$runtime/dashboard-api.json" 2>/dev/null; then break; fi; sleep .5
done
python3 - "$runtime/dashboard-api.json" <<'PY'
import json,sys
d=json.load(open(sys.argv[1]))["dashboard"]; print(d["title"],len(d["panels"]),"panels")
PY
curl -fsS -u "admin:$GF_SECURITY_ADMIN_PASSWORD" http://127.0.0.1:3000/api/v1/provisioning/alert-rules | python3 -c 'import json,sys; a=json.load(sys.stdin); print([(r["uid"],r["title"]) for r in a]); assert len(a)>=2'
echo "DEMO COMPLETE — logs and benchmark: $runtime"
