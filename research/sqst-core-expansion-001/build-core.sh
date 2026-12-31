#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
S="$PWD/stage"; B="$PWD/toolchain/sdk/android-15"; J="$PWD/toolchain/sdk/android-36/android.jar"; E="$PWD/toolchain/ecj.jar"
umask 077
KEYDIR=$(mktemp -d "$PWD/sign-core-qa1.XXXXXX")
trap 'rm -rf "$KEYDIR"; unset QA_PASS' EXIT
export QA_PASS="$(python3 -c 'import secrets;print(secrets.token_hex(24))')"
keytool -genkeypair -alias seqtik-core-qa1 -keyalg RSA -keysize 3072 -validity 3650 -dname 'CN=SEQTIK STUDIO CORE QA1 experimental' -keystore "$KEYDIR/key.p12" -storetype PKCS12 -storepass:env QA_PASS -keypass:env QA_PASS >/dev/null 2>&1
keytool -exportcert -alias seqtik-core-qa1 -keystore "$KEYDIR/key.p12" -storepass:env QA_PASS -file "$S/tools/experimental-certificate.der" >/dev/null 2>&1
CERT=$(sha256sum "$S/tools/experimental-certificate.der" | cut -d' ' -f1)
sed -i "s/^EXPERIMENTAL_CERT=.*/EXPERIMENTAL_CERT='$CERT'/" "$S/tools/verify-final.py"
(cd "$S"; find . -type f ! -path './SHA256SUMS' -print0 | sort -z | xargs -0 sha256sum | sed 's/  \./  /;s/  \//  /' > /tmp/core-qa1-manifest; cp /tmp/core-qa1-manifest SHA256SUMS)
export SQST_FINAL_AUTHORIZED=OWNER_CONFIRMED_SINGLE_APK_AND_SIGNER ECJ_JAR="$E"
bash "$S/tools/package-after-authorization.sh" "$S" "$J" "$B" "$PWD/core-out" >report/package.log 2>&1
APK="$PWD/core-out/SEQTIK-STUDIO-CORE-EXPANSION-QA1-arm64.apk"
"$B/apksigner" sign --ks "$KEYDIR/key.p12" --ks-key-alias seqtik-core-qa1 --ks-pass env:QA_PASS --key-pass env:QA_PASS --v4-signing-enabled false --out "$APK" "$PWD/core-out/aligned-UNSIGNED.apk"
python3 "$S/tools/verify-final.py" apk "$APK" "$B" "$S" 10011 >report/apk-final.log 2>&1
python3 "$S/tools/verify-dsp-pins.py" "$APK" "$S" "$B" "$E" "$PWD/core-out/dex/classes.dex" >report/pin-final.log 2>&1
"$B/apksigner" verify --verbose --print-certs "$APK" >report/signature.log
sha256sum "$APK"; tail -5 report/apk-final.log; tail -4 report/pin-final.log
