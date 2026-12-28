#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
bt="$PWD/tools/android-15"; jar="$PWD/tools/android.jar"
sed 's/\.r12"/.r121"/;s/versionCode="14"/versionCode="15"/;s/3.0-gui12/3.0-gui12.1/;s/Studio R12/Studio R12.1/' base/research/sqst-100-f01c/AndroidManifest.r12.xml > AndroidManifest.r121.xml
"$bt/aapt2" compile --dir base/research/ns-studio/res -o out/theme.zip
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.r121.xml -A out/assets -o out/base.apk out/theme.zip
(cd out; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
"$bt/zipalign" -f -P 16 4 out/base.apk out/aligned.apk
keydir=$(mktemp -d);trap 'rm -rf "$keydir"' EXIT
export STOREPASS="$(openssl rand -hex 32)"
keytool -genkeypair -alias seqtik-r121-qa -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=SEQTIK R12.1 QA" -keystore "$keydir/r121.p12" -storetype PKCS12 -storepass:env STOREPASS >/dev/null 2>&1
apk=SEQTIK-STUDIO-GUI-R12.1-arm64.apk
"$bt/apksigner" sign --ks "$keydir/r121.p12" --ks-pass env:STOREPASS --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out "$apk" out/aligned.apk
"$bt/apksigner" verify --verbose --print-certs "$apk" > evidence/signature.log
"$bt/zipalign" -c -P 16 4 "$apk"
"$bt/aapt2" dump badging "$apk" > evidence/badging.log
"$bt/aapt2" dump xmltree --file AndroidManifest.xml "$apk" > evidence/manifest.log
"$bt/aapt2" dump resources r12.apk > evidence/r12-resources.log
"$bt/aapt2" dump resources "$apk" > evidence/r121-resources.log
diff -u <(sed 's/Package name=org.mwave.seqtik.nativestudio.r12 /Package name=org.mwave.seqtik.nativestudio.r121 /' evidence/r12-resources.log) evidence/r121-resources.log
python - <<'PY'
import zipfile,hashlib,struct,os
p='SEQTIK-STUDIO-GUI-R12.1-arm64.apk'
with zipfile.ZipFile('r12.apk') as a,zipfile.ZipFile(p) as b:
 assert b.testzip() is None
 protected=[n for n in a.namelist() if n.startswith(('assets/','lib/','res/'))]
 for n in protected:assert a.read(n)==b.read(n),n
 x=b.read('lib/arm64-v8a/libns.so')
 assert hashlib.sha256(x).hexdigest()=='09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469'
 assert struct.unpack_from('<H',x,18)[0]==183
 off=struct.unpack_from('<Q',x,32)[0];size,n=struct.unpack_from('<HH',x,54);loads=[]
 for i in range(n):
  t=struct.unpack_from('<I',x,off+i*size)[0]
  if t==1:loads.append(struct.unpack_from('<Q',x,off+i*size+48)[0])
 assert loads and min(loads)>=16384
 assert 'uses-permission' not in open('evidence/manifest.log').read()
 assert b.read('classes.dex')==open('out/dex/classes.dex','rb').read()
 print('CRC',len(b.namelist()),'PASS; unchanged protected assets/res/lib',len(protected),'PASS; ARM64 16KiB PT_LOAD',loads,'; no INTERNET; tested DEX exact; zipalign PASS')
print(os.stat(p).st_size,hashlib.sha256(open(p,'rb').read()).hexdigest())
PY
