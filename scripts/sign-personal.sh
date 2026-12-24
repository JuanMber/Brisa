#!/usr/bin/env bash
# Sign a local release build. Never create a replacement key automatically.
set -euo pipefail
cd "$(dirname "$0")/.."
keys="${BRISA_SIGNING_DIR:-../brisa-signing}"
tools="${ANDROID_HOME:?Define ANDROID_HOME}/build-tools/35.0.0"
out=app/build/outputs/apk/release
fingerprint=d47cf1bc46a71cc407d72e2fb9424fcfba539f35c4d347f2430a6fba9936fef0
tmp=$(mktemp -d)
trap 'rm -f "$tmp/signed.apk" "$tmp/signed.apk.idsig"; rmdir "$tmp"' EXIT
"$tools/apksigner" sign --ks "$keys/brisa.p12" --ks-key-alias brisa \
    --ks-pass "file:$keys/password" --out "$tmp/signed.apk" "$out/app-release-unsigned.apk"
cert=$("$tools/apksigner" verify --print-certs "$tmp/signed.apk")
grep -Fx "Signer #1 certificate SHA-256 digest: $fingerprint" <<< "$cert"
info=$("$tools/aapt" dump badging "$tmp/signed.apk")
grep "^package: name='es.brisa.personal' " <<< "$info"
version=$(sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p" <<< "$info")
test -n "$version"
cp "$tmp/signed.apk" "$out/Brisa-Personal-$version.apk"
