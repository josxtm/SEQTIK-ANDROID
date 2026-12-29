# SPDX-License-Identifier: GPL-3.0-only
import sys
import re
from pathlib import Path
engine, soname, symbol = sys.argv[1:]
def require(condition, label):
    if not condition:
        raise SystemExit("FAIL: "+label)
elf = Path(f"out/{engine}.elf").read_text()
link = Path(f"out/{engine}.map").read_text()
for expected in [r"Class:\s+ELF64",r"Type:\s+DYN",r"Machine:\s+AArch64",
                 "little endian","GNU_RELRO","BIND_NOW",r"GNU_STACK.* RW ",
                 r"SONAME.*\["+re.escape(soname)+r"\]",r"description data: 18 00 00 00 72 32 37 63"]:
    require(re.search(expected,elf), expected)
require(not re.search(r"TEXTREL|RUNPATH|RPATH| RWE ",elf),"permissions")
deps = re.findall(r"NEEDED.*?\[(.*?)\]",elf)
require(set(deps) <= {"libc.so","libdl.so","libm.so"},"deps")
loads = [s.split() for s in elf.splitlines() if s.strip().startswith("LOAD ")]
require(loads and all(int(row[-1],16)>=16384 and
        (int(row[1],16)-int(row[2],16))%16384==0 for row in loads),"16KiB")
require("private_block32" in link and symbol in link, "entry or private DSP missing")
for excluded in ["Java_","JNI_OnLoad","CZ_DICT","CZ_LZ","P5_FPACK","DS_KITS",
                 "SMP_ZONES","AudioTrack","OpenSL","AAudio","dsu_bank","p5_factory","cz_factory"]:
    require(excluded not in link+elf, excluded)
print("PASS: AArch64 DYN LE API24 r27c, LOAD >=16 KiB, NOW RELRO NX, private DSP linked")
print("sole export",symbol,"needed",deps)
