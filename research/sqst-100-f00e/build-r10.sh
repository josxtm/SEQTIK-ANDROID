#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
bt="$PWD/tools/android-15"
chmod +x "$bt"/{aapt2,d8,apksigner,zipalign,dexdump}
jar="$PWD/tools/android.jar"
mkdir -p out/dex
sed 's/\.r9"/.r10"/;s/versionCode="11"/versionCode="12"/;s/3.0-gui9/3.0-gui10/;s/Studio R9/Studio R10/' base/research/sqst-100-f00d/AndroidManifest.r9.xml > AndroidManifest.r10.xml
"$bt/d8" --min-api 31 --release --lib "$jar" --output out/dex out/stdlib.jar $(find classes -type f -name '*.class'|sort)
"$bt/aapt2" compile --dir base/research/ns-studio/res -o out/theme.zip
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.r10.xml -A out/assets -o out/base.apk out/theme.zip
(cd out; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
"$bt/zipalign" -f -P 16 4 out/base.apk out/aligned.apk
keydir=$(mktemp -d);trap 'rm -rf "$keydir"' EXIT
export STOREPASS="$(openssl rand -hex 32)"
keytool -genkeypair -alias seqtik-r10-qa -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=SEQTIK R10 QA" -keystore "$keydir/r10.p12" -storetype PKCS12 -storepass:env STOREPASS >/dev/null 2>&1
"$bt/apksigner" sign --ks "$keydir/r10.p12" --ks-pass env:STOREPASS --v4-signing-enabled false --out SEQTIK-STUDIO-GUI-R10-arm64.apk out/aligned.apk
"$bt/apksigner" verify --verbose --print-certs SEQTIK-STUDIO-GUI-R10-arm64.apk > evidence/signature.log
"$bt/zipalign" -c -P 16 4 SEQTIK-STUDIO-GUI-R10-arm64.apk
"$bt/aapt2" dump badging SEQTIK-STUDIO-GUI-R10-arm64.apk > evidence/badging.log
"$bt/aapt2" dump xmltree --file AndroidManifest.xml SEQTIK-STUDIO-GUI-R10-arm64.apk > evidence/manifest.log
sha256sum SEQTIK-STUDIO-GUI-R10-arm64.apk
python - <<'PY'
import zipfile,hashlib
a=zipfile.ZipFile('r9.apk');b=zipfile.ZipFile('SEQTIK-STUDIO-GUI-R10-arm64.apk');assert b.testzip() is None
protected=[n for n in a.namelist() if n.startswith(('assets/','lib/','res/'))]
for n in protected:
 assert a.read(n)==b.read(n),n
assert hashlib.sha256(b.read('lib/arm64-v8a/libns.so')).hexdigest()=='09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469'
print('PASS CRC',len(b.namelist()),'protected bytes',len(protected),'DSP/icon/resources unchanged')
PY
"$bt/aapt2" dump resources r9.apk > evidence/r9-resources.log
"$bt/aapt2" dump resources SEQTIK-STUDIO-GUI-R10-arm64.apk > evidence/r10-resources.log
diff -u <(sed 's/Package name=org.mwave.seqtik.nativestudio.r9 /Package name=org.mwave.seqtik.nativestudio.r10 /' evidence/r9-resources.log) evidence/r10-resources.log
