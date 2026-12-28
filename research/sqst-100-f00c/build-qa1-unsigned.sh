#!/bin/bash
# Requires the exact F00B checkout plus this directory, approved custody and offline build tools.
# Never sign here. No workflow activation or secret input. No audio render/inference.
set -euo pipefail
: "${SDK:?verified SDK required}" "${KLIB:?verified Kotlin distribution required}" "${QA_CERT_SHA256:?registered public pin required}" "${QA_CUSTODY_RECEIPT:?public receipt required}" "${QA_CERT_DER:?public certificate required}"
[ "${QA_ZERO_COST_ADMITTED:-}" = YES ] || { echo 'NO GO: zero-cost execution not admitted'; exit 1; }
here="$(cd "$(dirname "$0")" && pwd)"
export PATH="$SDK/build-tools/35.0.0:$PATH"
python3 - "$here" <<'PY'
import os,sys,json,pathlib
sys.path.insert(0,sys.argv[1]);import qa_release as q
q.verify_receipt(json.loads(pathlib.Path(os.environ['QA_CUSTODY_RECEIPT']).read_text()),os.environ['QA_CERT_SHA256'])
q.require(q.sha(os.environ['QA_CERT_DER'])==os.environ['QA_CERT_SHA256'],'Public certificate mismatch')
PY
# Preserve original and never overwrite a signed APK. Caller must verify checkout and exact dependency pins.
cd "$here/../ns-studio"
[ ! -e out ] || { echo 'NO GO: use a clean checkout, not stale build output'; exit 1; }
[ ! -e "$here/SEQTIK-STUDIO-1.0-QA1-unsigned-arm64.apk" ] || exit 1
# Existing source-only class path, including F00B; no signing, no native DSP rebuild.
bash build-r7.sh --classes
jar="$SDK/platforms/android-36/android.jar"
d8 --min-api 31 --release --lib "$jar" --output out/dex out/stdlib.jar $(find out/classes -name '*.class'|sort)
python3 verify-icon-r5.py
aapt2 compile --dir res -o out/theme.zip
aapt2 link -I "$jar" --manifest "$here/AndroidManifest.qa1.xml" -A out/assets -o out/qa1-base.apk out/theme.zip
(cd out; zip -q qa1-base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../qa1-base.apk classes.dex)
zipalign -f -P 16 4 out/qa1-base.apk out/qa1-aligned.apk
zipalign -c -P 16 4 out/qa1-aligned.apk
python3 - "$here" <<'PY'
import sys,pathlib,subprocess
sys.path.insert(0,sys.argv[1]);import qa_release as q
apk=pathlib.Path('out/qa1-aligned.apk')
q.verify_badging(subprocess.check_output(['aapt','dump','badging',apk],text=True),10000,'1.0-qa.1',9999)
q.apk_contents(apk,pathlib.Path('SEQTIK-STUDIO-GUI-R7-arm64.apk'))
PY
cp -n out/qa1-aligned.apk "$here/SEQTIK-STUDIO-1.0-QA1-unsigned-arm64.apk"
sha256sum "$here/SEQTIK-STUDIO-1.0-QA1-unsigned-arm64.apk"
echo 'UNSIGNED ONLY: requires owner-held stable key, signing, verification and Android QA.'
