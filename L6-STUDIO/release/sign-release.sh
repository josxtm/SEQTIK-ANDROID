#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
: "${L6_KEYSTORE:?Point to recovered release keystore outside the checkout}"
: "${L6_PASSWORD_FILE:?Point to temporary private password file outside the checkout}"
: "${L6_CUSTODY_VERIFIED:?Set to YES only after both private copies have been read back and restored}"
[[ "$L6_CUSTODY_VERIFIED" == YES ]]
root=$(realpath .)
for f in "$L6_KEYSTORE" "$L6_PASSWORD_FILE"; do
  [[ -f "$f" ]]
  case "$(realpath "$f")" in "$root"/*) echo "Refusing signer material inside checkout" >&2; exit 1;; esac
done
bt=${BT:-${ANDROID_HOME}/build-tools/35.0.0}
pin=$(tr -d '[:space:]' < release/certificate.sha256)
[[ "$pin" =~ ^[0-9a-f]{64}$ ]]
actual=$(keytool -exportcert -keystore "$L6_KEYSTORE" -storetype PKCS12 -storepass:file "$L6_PASSWORD_FILE" -alias l6-studio-release 2>/dev/null | sha256sum | cut -d' ' -f1)
[[ "$actual" == "$pin" ]] || { echo "Signer does not match registered certificate" >&2; exit 1; }
python - <<'PY'
import json,xml.etree.ElementTree as ET
p=json.load(open('release/identity.json'));m=ET.parse('AndroidManifest.xml').getroot();a='{http://schemas.android.com/apk/res/android}'
assert m.get('package')==p['application_id']=='org.mwave.l6studio'
assert m.get(a+'versionName')==p['version_name']
assert int(m.get(a+'versionCode'))==p['version_code']>=10000
PY
apk=build/L6-STUDIO-1.0.0.apk
[[ -f build/aligned.apk ]]
"$bt/apksigner" sign --ks "$L6_KEYSTORE" --ks-key-alias l6-studio-release --ks-pass "file:$L6_PASSWORD_FILE" --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out "$apk" build/aligned.apk
verify=$("$bt/apksigner" verify --verbose --print-certs "$apk")
printf '%s\n' "$verify"
[[ $(printf '%s\n' "$verify" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p') == "$pin" ]]
"$bt/aapt" dump permissions "$apk"
sha256sum "$apk"
