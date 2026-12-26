"""Interleaved release runs. Compare every digest, including warm-up."""
from pathlib import Path
import statistics, subprocess

modes = ['ref','lto','perf']
expected = None
rows = {}
for offset in range(3):
    for mode in modes[offset:]+modes[:offset]:
        result = subprocess.check_output([Path('generated')/mode/'target/release/probe'], text=True)
        checks = []
        for line in result.splitlines():
            task, n, checksum, ns = line.split()
            checks.append((task,n,checksum))
            if n != '0':
                rows.setdefault((mode,task), []).append(int(ns))
        assert len(checks)==18
        if expected is None:
            expected=checks
            print('reference digests',checks)
        assert checks == expected, mode
print('9 x 18 matching digests incl warm-up; ns per 400 x 20,000 guest budget')
for key, data in rows.items():
    assert len(data)==15
    print(*key,statistics.median(data),data)
