#!/usr/bin/env bash
# Usage: sign-apk.sh <unsigned.apk> <signed.apk>
# Signs with the key from the environment and checks the result against the
# pinned certificate. On any failure no output APK is left behind.
set -euo pipefail
umask 077

in=$1 out=$2
for name in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD APK_CERT_SHA256; do
  [ -n "${!name:-}" ] || { echo "Missing $name; refusing to publish an unsigned APK" >&2; exit 1; }
done

tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n1)
work=$(mktemp -d)
done=
trap 'rm -rf "$work"; [ -n "$done" ] || rm -f "$out"' EXIT

mkdir -p "$(dirname "$out")"
printf '%s' "$KEYSTORE_BASE64" | base64 -d > "$work/release.p12"
"$tools/zipalign" -f -P 16 4 "$in" "$work/aligned.apk"
"$tools/apksigner" sign --ks "$work/release.p12" --ks-type PKCS12 --ks-key-alias "$KEY_ALIAS" \
  --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD \
  --v4-signing-enabled false --out "$out" "$work/aligned.apk"

actual=$("$tools/apksigner" verify --print-certs "$out" | sed -nE 's/^.*certificate SHA-256 digest: ([0-9a-f]{64})$/\1/p' | sort -u)
if [ "$actual" != "$APK_CERT_SHA256" ]; then
  echo "Signing certificate ${actual:-none} is not the pinned ClipShare certificate" >&2
  exit 1
fi
chmod 644 "$out"
done=1
echo "Signed $out (certificate $actual)"
