from pathlib import Path
cases="branch alu ram fpu mixed gpio rep rep32 irq repirq near alias".split()
def exe(mode):
    return Path(f"generated/deep-{mode}/target/release/examples/lab")

if __name__=="__main__":
    import hashlib, statistics, subprocess, sys
    modes=sys.argv[1:] or ["stock","base","map","dispatch"]
    assert modes[:2]==["stock","base"]
    def run(mode, case, action):
        return subprocess.check_output([exe(mode),case,action])
    for case in cases:
        trace=run("stock",case,"trace")
        assert len(trace.splitlines())==256
        for mode in modes[1:]:
            actual=run(mode,case,"trace")
            if actual!=trace:
                raise RuntimeError((mode,case,next(i for i,(a,b) in enumerate(zip(trace.splitlines(),actual.splitlines())) if a!=b)))
        print("PASS",case,hashlib.sha256(trace).hexdigest(),flush=True)
    for case in cases:
        data={m:[] for m in modes}
        counts=set()
        for i in range(2*len(modes)):
            for mode in modes[i%len(modes):]+modes[:i%len(modes)]:
                ns,calls,retired,isrs=map(int,run(mode,case,"bench").split())
                counts.add((calls,retired,isrs))
                data[mode].append(ns)
        assert len(counts)==1
        print(case,counts.pop())
        for mode,ns in data.items():
            med=statistics.median(ns)
            print(mode,round(med/1e6,4),round(statistics.median(data["base"])/med,3),ns,flush=True)
