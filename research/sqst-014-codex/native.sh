#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
base=../sqst-013b-djos
(cd "$base"; sha256sum --quiet -c SHA256SUMS)
pin=6aa022580b3f264b58ff60a73896436c0775c5e8
w=out/native
src=$w/crates/sqst-bridge/src
dj=../sqst-dj-003/jni
rm -rf out/native/crates
mkdir -p "$src" out/lib/arm64-v8a
git -C "$EMU" archive "$pin" crates/{fm1-core,fm1-isa,fm1-soc} LICENSE | tar -x -C "$w"
cp "$dj/Cargo.lock" "$w"
cp "$dj/Cargo.workspace.toml" "$w/Cargo.toml"
cp "$dj/Cargo.bridge.toml" "$src/.."/Cargo.toml
echo 'fn main(){println!("cargo::rustc-check-cfg=cfg(native_jit)");}' > "$w/crates/fm1-core/build.rs"
if [[ ${1:-} != --discovery-only ]]; then
cp "$base/native/offline.rs" "$src/"
patch --fuzz=0 "$src/offline.rs" <route.patch
cp engine.rs "$src/lib.rs"
(cd "$w"; cargo build --locked --offline --release -p sqst-bridge --lib --target aarch64-linux-android)
bin=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
lib=out/lib/arm64-v8a/librouted.so
echo '{ global: Java_org_mwave_seqtik_soundlab_Engine_routed; local: *; };' >out/exports
"$bin/aarch64-linux-android31-clang" -shared -fPIC -Wall -Wextra -Werror -O2 bridge.c \
 "$w/target/aarch64-linux-android/release/libsqst_bridge.a" -ldl -llog -lm \
 -Wl,--version-script=out/exports,-soname,librouted.so,--gc-sections,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384 -o "$lib"
"$bin/llvm-strip" --strip-unneeded "$lib"
"$bin/llvm-readelf" -hdl --dyn-syms "$lib" >out/routed.txt
echo "package org.mwave.seqtik.soundlab; final class RoutePin { static final String LIB=\"$(sha256sum "$lib"|cut -d' ' -f1)\"; }" >out/RoutePin.java

fi
cp discovery/probe.rs "$src/lib.rs"
(cd "$w"; cargo build --locked --offline --release -p sqst-bridge --lib --target aarch64-linux-android)
bin=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
lib=out/lib/arm64-v8a/libdiscovery.so
echo '{ global: Java_org_mwave_seqtik_soundlab_FirmwareDiscovery_probe; local: *; };' >out/exports
"$bin/aarch64-linux-android31-clang" -shared -fPIC -Wall -Wextra -Werror -O2 discovery/probe.c \
 "$w/target/aarch64-linux-android/release/libsqst_bridge.a" -ldl -llog -lm \
 -Wl,--version-script=out/exports,-soname,libdiscovery.so,--gc-sections,-z,defs,-z,relro,-z,now,-z,noexecstack,-z,max-page-size=16384 -o "$lib"
"$bin/llvm-strip" --strip-unneeded "$lib"
"$bin/llvm-readelf" -hdl --dyn-syms "$lib" >out/discovery.txt
echo "package org.mwave.seqtik.soundlab; final class DiscoveryPin { static final String LIB=\"$(sha256sum "$lib"|cut -d' ' -f1)\"; }" >out/DiscoveryPin.java
