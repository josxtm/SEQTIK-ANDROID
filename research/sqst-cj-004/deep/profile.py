"""Sample only the warmed Machine.run loop. Resolve PCs using DWARF inline frames."""
import collections, json, os, re, subprocess, sys
from pathlib import Path
from compare import cases, exe

symbolizer = Path(os.environ["ANDROID_NDK_HOME"])/"toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-symbolizer"
mode = sys.argv[1]
for case in sys.argv[2:] or cases:
    pcs=[]
    for _ in range(10):
        batch=subprocess.check_output([exe(mode),case,"profile"],text=True).splitlines()
        assert len(batch)<8192
        pcs.extend(batch)
        if len(pcs)>=400: break
    assert len(pcs)>=400, (case,len(pcs))
    raw = subprocess.check_output([symbolizer,"--output-style=JSON","--inlines","--obj",exe(mode)],
                                  input="\n".join(pcs)+"\n",text=True)
    leaves,lines,stacks = (collections.Counter() for _ in range(3))
    for row in raw.splitlines():
        frames = json.loads(row)["Symbol"]
        functions = []
        for f in frames:
            fn=re.sub(r"::h[0-9a-f]{16}$","",f["FunctionName"])
            if fn.startswith(("fm1_", "<fm1_")):
                functions.append(fn.split("::<")[0].split("::")[-1])
                if len(functions)==1:
                    lines[(functions[0],Path(f["FileName"]).name,f["Line"])] += 1
        leaves[functions[0] if functions else "other"] += 1
        stacks.update(set(functions))
    assert sum(leaves.values())==len(pcs)
    print(case, len(pcs), "leaf", leaves.most_common(10), "inclusive", stacks.most_common(6), "lines", lines.most_common(6),flush=True)
