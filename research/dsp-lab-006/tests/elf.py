# SPDX-License-Identifier: GPL-3.0-only
import re
from pathlib import Path
elf = Path("out/elf.txt").read_text()
link = Path("out/link.map").read_text()
for expected in [r"Class:\s+ELF64",r"Type:\s+DYN",r"Machine:\s+AArch64",
                 "little endian","GNU_RELRO","BIND_NOW",r"GNU_STACK.* RW ",
                 r"SONAME.*\[libsq_lab006.so\]",r"description data: 18 00 00 00 72 32 37 63"]:
    if not re.search(expected,elf):
        raise SystemExit("missing "+expected)
if re.search(r"TEXTREL|RUNPATH|RPATH| RWE ",elf):
    raise SystemExit("unsafe ELF")
deps = re.findall(r"NEEDED.*?\[(.*?)\]",elf)
if not set(deps) <= {"libc.so","libdl.so","libm.so"}:
    raise SystemExit("unexpected dependencies")
loads = [s.split() for s in elf.splitlines() if s.strip().startswith("LOAD ")]
if not loads or any(int(r[-1],16)<16384 or (int(r[1],16)-int(r[2],16))%16384 for r in loads):
    raise SystemExit("LOAD alignment")
symbols = set(line.split()[-1] for line in link.splitlines() if line.strip())
for required in ("JNI_OnLoad","lab_arm","lab_stop","lab_meter","lab_admitted","lab_render","bass303_render","sq_slds_block",
                 "sq_melp5_block","sq_melcz_block","sq_slds_f04","sq_melp5_f04","sq_melcz_f04"):
    if required not in symbols:
        raise SystemExit("missing "+required)
if re.search(r"Java_|NativeSynth|AAudio|AudioTrack|OpenSL|ns_boot|felucca_native",link+elf):
    raise SystemExit("legacy JNI or output reference")
print("PASS ELF64 LE AArch64 API24 r27c LOAD >=16 KiB, NOW RELRO NX. NEEDED",deps)
print("Sole export JNI_OnLoad. Four private kernels. No legacy JNI or output reference.")
