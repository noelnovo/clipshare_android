#!/usr/bin/env bash
# Usage: sign-aab.sh <unsigned.aab> <signed.aab>
# Signs the Google Play bundle with the key from the environment and checks the
# result against the pinned certificate. On any failure no output is left behind.
set -euo pipefail
umask 077

in=$1 out=$2
for name in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD APK_CERT_SHA256; do
  [ -n "${!name:-}" ] || { echo "Missing $name; refusing to publish an unsigned bundle" >&2; exit 1; }
done

work=$(mktemp -d)
done=
trap 'rm -rf "$work"; [ -n "$done" ] || rm -f "$out"' EXIT

mkdir -p "$(dirname "$out")"
printf '%s' "$KEYSTORE_BASE64" | base64 -d > "$work/release.p12"
jarsigner -keystore "$work/release.p12" -storetype PKCS12 \
  -storepass:env KEYSTORE_PASSWORD -keypass:env KEY_PASSWORD \
  -signedjar "$out" "$in" "$KEY_ALIAS" > /dev/null

verified=$(jarsigner -verify "$out")
grep -q '^jar verified\.' <<<"$verified" || { echo "The bundle signature does not verify" >&2; exit 1; }
actual=$(keytool -printcert -jarfile "$out" | sed -nE 's/^[[:space:]]*SHA256: ([0-9A-F:]+)$/\1/p' | tr -d ':' | tr 'A-F' 'a-f' | sort -u)
if [ "$actual" != "$APK_CERT_SHA256" ]; then
  echo "Signing certificate ${actual:-none} is not the pinned Plusboard certificate" >&2
  exit 1
fi
chmod 644 "$out"
done=1
echo "Signed $out (certificate $actual)"
