#!/usr/bin/env bash
# Local dev-mode Vault, throwaway secrets and a scoped token. Never print secret values.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
root=$PWD
vault="$root/.local-tools/vault/vault"
export VAULT_ADDR=http://127.0.0.1:8200
if ss -ltn | awk '{print $4}' | grep -q ':8200$'; then echo 'Vault port already occupied; aborting'; exit 1; fi
runtime=$(mktemp -d)
root_token=$(python3 -c 'import secrets; print(secrets.token_urlsafe(24))')
"$vault" server -dev -dev-root-token-id="$root_token" -dev-listen-address=127.0.0.1:8200 >"$runtime/vault.log" 2>&1 & pid=$!
cleanup(){ kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -rf "$runtime"; }
trap cleanup EXIT
export VAULT_TOKEN="$root_token"
for i in {1..30}; do "$vault" status >/dev/null 2>&1 && break; sleep .3; done
export EXPECTED_VAULT_VALUE="$(python3 -c 'import secrets;print(secrets.token_urlsafe(20))')"
export EXPECTED_VAULT_API_KEY="$(python3 -c 'import secrets;print(secrets.token_urlsafe(20))')"
"$vault" kv put secret/vros DB_PASSWORD="$EXPECTED_VAULT_VALUE" vros.external.api-key="$EXPECTED_VAULT_API_KEY" >/dev/null
"$vault" policy write vros-read vault/vros-policy.hcl >/dev/null
export VAULT_TOKEN="$("$vault" token create -policy=vros-read -ttl=5m -format=json | python3 -c 'import sys,json;print(json.load(sys.stdin)["auth"]["client_token"])')"
if "$vault" kv put secret/vros unauthorized=true >/dev/null 2>&1; then echo 'Unexpected write permission'; exit 1; fi
echo 'Vault read-only policy: write denied as expected'
export LAB10_VAULT_TEST=true
"${MVN_BIN:-mvn}" -B -ntp -Dtest=VaultIntegrationTest test >"$runtime/test.log" 2>&1 || { grep '^\[ERROR\]' "$runtime/test.log" | cut -c1-220; exit 1; }
grep -E '^\[INFO\] (Tests run:|BUILD SUCCESS)' "$runtime/test.log"
echo 'Vault imported the database credential and API key; H2 connection verified. Secrets not printed.'
