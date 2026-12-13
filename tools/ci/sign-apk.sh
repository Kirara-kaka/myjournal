#!/usr/bin/env bash
# Called only by isolated signing jobs; never runs Gradle or project build scripts.
set -euo pipefail
unsigned="$1"
signed="$2"
expected_cert="$3"
tools="${ANDROID_BUILD_TOOLS:?}"
[[ "$expected_cert" =~ ^[0-9a-f]{64}$ ]]
: "${KEYSTORE_BASE64:?Signing keystore is not configured}"
: "${KEYSTORE_PASSWORD:?Signing password is not configured}"
: "${KEY_ALIAS:?Signing alias is not configured}"
umask 077
scratch="$(mktemp -d)"
trap 'rm -rf -- "$scratch"' EXIT
printf '%s' "$KEYSTORE_BASE64" | base64 --decode > "$scratch/key.p12"
unset KEYSTORE_BASE64
mkdir -p -- "$(dirname -- "$signed")"
"$tools/zipalign" -P 16 -f 4 "$unsigned" "$scratch/aligned.apk"
"$tools/apksigner" sign --ks "$scratch/key.p12" --ks-type PKCS12 --ks-key-alias "$KEY_ALIAS" \
  --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEYSTORE_PASSWORD \
  --out "$scratch/signed.apk" "$scratch/aligned.apk"
rm -f "$scratch/key.p12"
unset KEYSTORE_PASSWORD
"$tools/apksigner" verify --verbose --print-certs "$scratch/signed.apk" > "$scratch/cert.txt"
[[ $(grep -c '^Signer #[0-9][0-9]* certificate SHA-256 digest:' "$scratch/cert.txt") == 1 ]]
grep -Fx "Signer #1 certificate SHA-256 digest: $expected_cert" "$scratch/cert.txt"
"$tools/zipalign" -c -P 16 4 "$scratch/signed.apk"
mv -- "$scratch/signed.apk" "$signed"
