#!/bin/bash
set -euo pipefail
: "${KLIB:?Gradle 8.11.1 lib directory required}"
cp "$KLIB/kotlin-stdlib-2.0.20.jar" out/stdlib.jar
java -cp "$KLIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
 -classpath "out/stdlib.jar:$SDK/platforms/android-36/android.jar" music/*.kt -d out/classes
echo "package org.mwave.seqtik.soundlab; final class CodePin { static final String SHA=\"$(sha256sum src/Sampler.java|cut -d' ' -f1)\"; }" >out/CodePin.java
