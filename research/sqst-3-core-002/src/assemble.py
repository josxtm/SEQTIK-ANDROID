#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
from pathlib import Path
import argparse,csv
p=argparse.ArgumentParser();p.add_argument("--tu",required=True);p.add_argument("--inventory");p.add_argument("--out",required=True);p.add_argument("--reference",action="store_true");a=p.parse_args()
root=Path(__file__).parent
src=Path(a.tu).read_text()
# Header already preprocessed system types in pinned translation unit; omit its
# includes to avoid redefinition. Static diagnostics are appended to same TU.
header="\n".join(x for x in (root/"context_abi.h").read_text().splitlines() if not x.startswith("#include"))
if a.reference:
 macros="#define C2VAR(x) (x)\n"
 end="""
__attribute__((visibility("default"))) void c2_reference_info(c2_info *out){c2_snapshot(out);}
__attribute__((visibility("default"))) int c2_reference_config(unsigned p,unsigned e,unsigned s){return ns_select(p,e,s);}
__attribute__((visibility("default"))) void c2_reference_fx(int16_t v){c2_write_sentinel(v);}
__attribute__((visibility("default"))) uint32_t c2_reference_rng(void){return rng();}
"""
else:
 rows={r["object"]:r for r in csv.DictReader(open(a.inventory)) if r["scope"]=="TU" and r["classification"]=="context"}
 names="trk ns_held ns_chosen ns_state rng_state mod_seed formant_nz phys_nz dly_buf cho_buf rev_comb lim_env panic_req mpc_io ml_io ml_tab ui favorites".split()
 macros="\n".join(f"#define C2_VAR_{n} (*((__typeof__({n}) *)(void *)(c2_active+{rows[n]['arena_offset']}ULL)))" for n in names)
 macros+="\n#define C2VAR(x) C2_VAR_##x\n"
 end=(root/"context_api.inc").read_text()
Path(a.out).write_text(src+"\n"+header+"\n"+macros+(root/"diagnostic.inc").read_text()+"\n"+end)
