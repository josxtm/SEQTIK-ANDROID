#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
bt="$PWD/tools/android-15"
chmod +x "$bt"/{aapt2,d8,apksigner,zipalign,dexdump}
jar="$PWD/tools/android.jar"
mkdir -p out/dex
sed 's/\.r10"/.r11"/;s/versionCode="12"/versionCode="13"/;s/3.0-gui10/3.0-gui11/;s/Studio R10/Studio R11/' base/research/sqst-100-f00e/AndroidManifest.r10.xml > AndroidManifest.r11.xml
"$bt/d8" --min-api 31 --release --lib "$jar" --output out/dex out/stdlib.jar $(find classes -type f -name '*.class'|sort)
"$bt/aapt2" compile --dir base/research/ns-studio/res -o out/theme.zip
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.r11.xml -A out/assets -o out/base.apk out/theme.zip
(cd out; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
"$bt/zipalign" -f -P 16 4 out/base.apk out/aligned.apk
keydir=$(mktemp -d);trap 'rm -rf "$keydir"' EXIT
export STOREPASS="$(openssl rand -hex 32)"
keytool -genkeypair -alias seqtik-r11-qa -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=SEQTIK R11 QA" -keystore "$keydir/r11.p12" -storetype PKCS12 -storepass:env STOREPASS >/dev/null 2>&1
"$bt/apksigner" sign --ks "$keydir/r11.p12" --ks-pass env:STOREPASS --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out SEQTIK-STUDIO-GUI-R11-arm64.apk out/aligned.apk
"$bt/apksigner" verify --verbose --print-certs SEQTIK-STUDIO-GUI-R11-arm64.apk > evidence/signature.log
"$bt/zipalign" -c -P 16 4 SEQTIK-STUDIO-GUI-R11-arm64.apk
"$bt/aapt2" dump badging SEQTIK-STUDIO-GUI-R11-arm64.apk > evidence/badging.log
"$bt/aapt2" dump xmltree --file AndroidManifest.xml SEQTIK-STUDIO-GUI-R11-arm64.apk > evidence/manifest.log
"$bt/aapt2" dump resources r10.apk > evidence/r10-resources.log
"$bt/aapt2" dump resources SEQTIK-STUDIO-GUI-R11-arm64.apk > evidence/r11-resources.log
diff -u <(sed 's/Package name=org.mwave.seqtik.nativestudio.r10 /Package name=org.mwave.seqtik.nativestudio.r11 /' evidence/r10-resources.log) evidence/r11-resources.log
python - <<'PY'
import zipfile,hashlib,struct,os
a=zipfile.ZipFile('r10.apk');b=zipfile.ZipFile('SEQTIK-STUDIO-GUI-R11-arm64.apk');assert b.testzip() is None
protected=[n for n in a.namelist() if n.startswith(('assets/','lib/','res/'))]
for n in protected:assert a.read(n)==b.read(n),n
x=b.read('lib/arm64-v8a/libns.so');assert hashlib.sha256(x).hexdigest()=='09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469'
assert struct.unpack_from('<H',x,18)[0]==183
off=struct.unpack_from('<Q',x,32)[0];size,n=struct.unpack_from('<HH',x,54);loads=[]
for i in range(n):
 t=struct.unpack_from('<I',x,off+i*size)[0]
 if t==1:loads.append(struct.unpack_from('<Q',x,off+i*size+48)[0])
assert loads and min(loads)>=16384
assert 'uses-permission' not in open('evidence/manifest.log').read()
print('CRC',len(b.namelist()),'PASS; unchanged protected assets/res/lib',len(protected),'PASS; resource table semantic delta: package only; ARM64 PT_LOAD',loads,'; no INTERNET; zipalign 16KiB PASS')
p='SEQTIK-STUDIO-GUI-R11-arm64.apk';print(os.stat(p).st_size,hashlib.sha256(open(p,'rb').read()).hexdigest())
PY
