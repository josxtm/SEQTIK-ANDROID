# SPDX-License-Identifier: GPL-3.0-only
import re
from pathlib import Path

elf = Path("out/elf.txt").read_text()
for pattern in [r"Class:\s+ELF64", r"Machine:\s+AArch64", r"Type:\s+DYN",
                r"Data:.*little endian", "GNU_RELRO", "BIND_NOW",
                r"SONAME.*\[libns_bass303.so\]", r"GNU_STACK.* RW "]:
    if not re.search(pattern, elf):
        raise SystemExit(f"missing {pattern}")
if re.search("TEXTREL|RPATH|RUNPATH| RWE ", elf):
    raise SystemExit("unsafe ELF")
loads = [line.split() for line in elf.splitlines() if line.strip().startswith("LOAD ")]
if not loads or any(int(row[-1],16) < 16384 or (int(row[1],16)-int(row[2],16))%16384 for row in loads):
    raise SystemExit("LOAD alignment")
deps = re.findall(r"NEEDED.*?\[(.*?)\]", elf)
if set(deps) - {"libc.so", "libm.so", "libdl.so"}:
    raise SystemExit(f"unexpected deps {deps}")
print(f"PASS ELF64 AArch64 DYN LE, {len(loads)} LOAD >=16 KiB, RELRO NOW NX, deps {deps}")
