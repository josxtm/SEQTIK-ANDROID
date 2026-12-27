#!/system/bin/sh
# SPDX-License-Identifier: GPL-3.0-only
set -eu
cd "$(dirname "$0")"
[ "$(getprop ro.product.name)" = T60_Pro_EEA ] || exit 2
[ "$(getprop ro.product.cpu.abi)" = arm64-v8a ] || exit 2
umask 077
ulimit -c 0
sha256sum -c SHA256SUMS >/dev/null
dir=$(mktemp -d ./private.XXXXXXXX)
trap 'rm -rf "$dir"' EXIT
./fe_host >"$dir/actual"
cmp "$dir/actual" engines.txt >/dev/null || { echo "FAIL Engines"; exit 1; }
echo "PASS Engines 122"
unset GOLDEN_UPDATE BUDGET_UPDATE VERBOSE
grep -Ev '^preset/(SAMPLE|GRAIN|SLICE)/' golden.txt >"$dir/scope"
[ "$(grep -vc '^#' "$dir/scope")" -eq 88 ]
JOBS=1 ./regress "$dir/scope" cpu_baseline.txt >"$dir/local" 2>&1 || { grep -E '^regress: .*golden renders' "$dir/local" || :; echo "FAIL Felucca"; exit 1; }
grep -q '88 golden renders' "$dir/local" || exit 1
echo "PASS Felucca 88"
