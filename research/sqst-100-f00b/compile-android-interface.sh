#!/bin/bash
# Java interface compile only; no Kotlin generation, APK, JNI, audio or device.
set -eu
cd "$(dirname "$0")"
jar=$(realpath "${1:?provide verified Android API 36 android.jar}")
src="${SOURCE_DIR:-../ns-studio/src}"
native="${NATIVE_SOURCE:-../sqst-ns-001/src/NativeSynth.java}"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
sed '/private NativeSynth()/a\    public static native int mixPart(int part,int volume,int pan,boolean mute);\n    public static native int partPeak(int part);\n    public static native int liveControl(int part,int param,int value);\n    public static native int control(int part,int slot,int value);\n    public static native int voices();\n    public static native String parameter(int part,int index);' "$native" > "$out/NativeSynth.java"
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
if command -v javac >/dev/null;then compiler=(javac --release 17);else compiler+=(-source 17 -target 17);fi
"${compiler[@]}" -cp "$jar" -d "$out" "$src"/*.java compile-contract/KotlinApi.java "$out/NativeSynth.java"
"${compiler[@]}" -cp "$out:$jar" -d "$out" tests/{TestProjectBackup,TestProductionValidator}.java
java -cp "$out:$jar" org.mwave.seqtik.soundlab.TestProductionValidator
