#!/usr/bin/env bash
# Usage: with-signing-key.sh <command...>
# Logs in to Vault with this job's GitHub OIDC identity, reads the Plusboard
# signing key and runs the command with it in the environment. Vault only accepts
# the release workflow of this repository running for a v* tag.
set -euo pipefail

vault=https://vault.downops.win
fetch() { curl -fsS --retry 3 --max-time 30 "$@"; }

jwt=$(fetch -H @<(printf 'Authorization: bearer %s' "$ACTIONS_ID_TOKEN_REQUEST_TOKEN") \
  "$ACTIONS_ID_TOKEN_REQUEST_URL&audience=$vault" | jq -er .value)
token=$(printf '%s' "$jwt" | jq -Rs '{role: "plusboard-android-signing", jwt: .}' |
  fetch --data @- "$vault/v1/auth/github-actions/login" | jq -er .auth.client_token)
echo "::add-mask::$token"
trap 'fetch -X POST -H @<(printf "X-Vault-Token: %s" "$token") "$vault/v1/auth/token/revoke-self" || true' EXIT

record=$(fetch -H @<(printf 'X-Vault-Token: %s' "$token") "$vault/v1/noelnovo/data/apps/plusboard/prod/android-signing")
for name in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_PASSWORD KEY_ALIAS; do
  value=$(jq -er --arg name "$name" '.data.data[$name]' <<<"$record")
  [ "$name" = KEY_ALIAS ] || echo "::add-mask::$value"
  export "$name=$value"
done
unset record value jwt

"$@"
