#!/bin/bash
# STAGING ONLY; not executed in SQST-100-FINAL.
set -euo pipefail
[[ $# == 4 ]] || { echo 'usage: STAGE SDK_PLATFORM_JAR BUILD_TOOLS OUTPUT_NEW_DIR'; exit 2; }
[[ "${SQST_FINAL_AUTHORIZED:-}" == 'OWNER_CONFIRMED_SINGLE_APK_AND_SIGNER' ]] || { echo 'NO-GO: explicit owner approval required'; exit 1; }
: "${ECJ_JAR:?Mandatory pinned ECJ for DSP pin gate}"
S=$(realpath "$1"); J=$(realpath "$2"); B=$(realpath "$3"); O="$4"; E=$(realpath "$ECJ_JAR")
python3 "$S/tools/verify-final.py" stage "$S"
(cd "$S"; sha256sum -c SHA256SUMS)
echo "d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a  $J" | sha256sum -c -
mkdir "$O"; O=$(realpath "$O"); mkdir "$O/dex"
mapfile -t CLASSES < <(find "$S/classes" -name '*.class' | sort)
"$B/d8" --min-api 31 --release --lib "$J" --output "$O/dex" "$S/stdlib.jar" "${CLASSES[@]}"
"$B/aapt2" compile --dir "$S/res" -o "$O/res.zip"
"$B/aapt2" link -I "$J" --manifest "$S/AndroidManifest.xml" -A "$S/assets" -o "$O/base.apk" "$O/res.zip"
(cd "$S"; zip -q -0 "$O/base.apk" lib/arm64-v8a/libns.so lib/arm64-v8a/libsq_dsp008.so)
(cd "$O/dex"; zip -q "$O/base.apk" ./*.dex)
"$B/zipalign" -f -P 16 4 "$O/base.apk" "$O/aligned-UNSIGNED.apk"
"$B/zipalign" -c -P 16 4 "$O/aligned-UNSIGNED.apk"
python3 "$S/tools/verify-dsp-pins.py" "$O/aligned-UNSIGNED.apk" "$S" "$B" "$E" "$O/dex/classes.dex"
echo 'Unsigned validated package only; use the separately authorized signer. Do not install unsigned.'
