#!/usr/bin/env bash
set -euo pipefail
umask 077

apksigner="$ANDROID_HOME/build-tools/35.0.0/apksigner"
expected=$(<.github/termux-x-release-cert.sha256)
[[ "$expected" =~ ^[0-9a-f]{64}$ ]]

work=$(mktemp -d)
trap 'unlink "$work/keystore.p12"; rmdir "$work"' EXIT
printf '%s' "$TERMUX_X_SIGNING_KEYSTORE" | base64 --decode > "$work/keystore.p12"
unset TERMUX_X_SIGNING_KEYSTORE

for apk in dist/*.apk; do
  signed="$work/${apk##*/}"
  "$apksigner" sign --ks "$work/keystore.p12" --ks-key-alias termux-x \
    --ks-pass env:TERMUX_X_SIGNING_PASSWORD --v4-signing-enabled false --out "$signed" "$apk"
  actual=$("$apksigner" verify --print-certs "$signed" |
    awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ { print tolower($NF) }')
  [[ "$actual" == "$expected" ]]
  mv "$signed" "$apk"
done
