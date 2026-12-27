#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
base=${R7_CLASSES_ROOT:-out}
mkdir -p out/check
java -m jdk.compiler/com.sun.tools.javac.Main --release 17 -cp "$SDK/platforms/android-36/android.jar:$base/classes:$base/stdlib.jar" -d out/check \
 src/{Lab,Worker,Policy,FirmwareDiscovery}.java out/DiscoveryPin.java discovery/DiscoveryTest.java
java -cp "out/check:$base/classes:$ROBO_SDK/android-all-16-robolectric-13921718.jar" org.mwave.seqtik.soundlab.DiscoveryTest discovery/felucca-1.8.4.json "$1"
grep -q AArch64 out/discovery.txt
test "$(grep -o 'Java_[[:alnum:]_]*' out/discovery.txt |sort |paste -sd,)" = Java_org_mwave_seqtik_soundlab_Engine_preset,Java_org_mwave_seqtik_soundlab_FirmwareDiscovery_probe
grep -q GNU_RELRO out/discovery.txt
grep -q NOW out/discovery.txt
awk '/ LOAD /{n++;if ($NF!="0x4000" || /RWE/)exit 1}END{if(!n)exit 1}' out/discovery.txt
echo "PASS Android 36 Java, ARM64 ELF, two JNI exports, RELRO, NOW, LOAD 16 KiB"
sha256sum out/lib/arm64-v8a/libdiscovery.so
