# SPDX-License-Identifier: GPL-3.0-only
# Sourced by build.sh. Cached F04 objects are optional. Never execute F04 tests here.
lab2=../dsp-lab-002
lab4=../dsp-lab-004
(cd "$lab2"; sha256sum -c sources.sha256 >/dev/null)
(cd "$lab4"; sha256sum -c SHA256SUMS >/dev/null)
cmp "$lab2/licenses/GPL-3.0.txt" "$lab4/licenses/GPL-3.0.txt"
sha256sum -c prior.sha256
mkdir -p out/bass
cp "$lab2"/upstream/{bass303.c,bass303.h,x0x_param.h} out/bass/
sed 's/b.i += n << 23;/b.u += (uint32_t)n << 23;/' "$lab2/upstream/fastmath.h" >out/bass/fastmath.h
python3 "$lab4/src/tables.py"
previous() {
    local m=$1 cache=$2 log=$3 original=$4
    local expected
    expected=$(awk -v obj="$original" '$2==obj {print $1}' "$log")
    if [[ -f "$cache" && $(sha256sum "$cache" | cut -d' ' -f1) = "$expected" ]]; then
        cp "$cache" "out/$m.o"
        echo "$m: reused F04 object"
    else
        if [[ $m == core ]]; then
            "$cc" -std=c11 -O2 -Wall -Wextra -Werror -fno-fast-math -ffp-contract=off -fvisibility=hidden \
              -Iout/bass -fPIC -c out/bass/bass303.c -o out/core.o
        else
            "$cc" -std=c11 -O2 -Wall -Wextra -Werror -fvisibility=hidden -fPIC -ffp-contract=off -fno-fast-math \
              -fstack-protector-strong -I"$lab4/src" -Iout "-D${m^^}" -c "$lab4/src/provider.c" -o "out/$m.o"
        fi
        echo "$m: rebuilt from F04 source"
    fi
    echo "$expected  out/$m.o" | sha256sum -c -
    sha256sum "out/$m.o"
}
previous core "$lab2/out/core.o" "$lab2/evidence/verification.txt" out/core.o
for m in sloop prophet cz; do
    log="$lab4/evidence/$m.log"
    grep "  out/${m}_tables.h$" "$log" | sha256sum -c -
    previous "$m" "$lab4/out/$m.o" "$log" "out/$m.o"
    case "$m" in
        sloop) sym=sq_slds_block ;;
        prophet) sym=sq_melp5_block ;;
        cz) sym=sq_melcz_block ;;
    esac
    "$bin/llvm-objcopy" --globalize-symbol private_block32 --redefine-sym "private_block32=$sym" \
      "out/$m.o" "out/$m.link.o"
    python3 tests/sections.py "out/$m.o" "out/$m.link.o"
done
