#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mvn_bin="${MVN_BIN:-mvn}"
for p in . optimization-worker distance-service delivery-request-service discovery-server config-server api-gateway; do
 "$mvn_bin" -B -ntp -f "$p/pom.xml" package
done
