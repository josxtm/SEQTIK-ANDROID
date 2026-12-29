"""Evaluate counters from a future authorized run. No PCM or device access. GPL-3.0-only."""
import csv
from pathlib import Path
import sys

FIELDS = ("frames","parts","repeat","elapsed_ms","blocks","dsp_p99_ns","total_p99_ns",
          "max_ns","misses","underruns","drops","rejects","nonfinite","clips",
          "crashes","stuck","pss_start_kib","pss_end_kib","thermal_max","route_changes")
CASES = [(f,p,r) for f in (128,256) for p in (1,4) for r in (1,2,3)]


def assess(rows):
    results = {}
    for row in rows:
        if set(row) != set(FIELDS) or any(not v or not v.isascii() or not v.isdecimal()
                                          for v in row.values()):
            raise ValueError("missing, invalid or unmeasured field")
        d = {k:int(v) for k,v in row.items()}
        key = f,p,r = (d["frames"],d["parts"],d["repeat"])
        if key not in CASES or key in results:
            raise ValueError("unexpected or repeated run")
        if not (0 < d["dsp_p99_ns"] <= d["total_p99_ns"] <= d["max_ns"]):
            raise ValueError("inconsistent timings")
        if (d["elapsed_ms"] < 600000 or d["blocks"] * f < 600 * 44100 or
            min(d["pss_start_kib"],d["pss_end_kib"]) <= 0):
            raise ValueError("short run or missing PSS")
        reasons = [k for k in ("misses","underruns","drops","rejects","nonfinite","clips",
                                "crashes","stuck","route_changes") if d[k]]
        if d["total_p99_ns"] * 2 * 44100 > f * 10**9:
            reasons.append("p99")
        if d["max_ns"] * 44100 > f * 10**9:
            reasons.append("deadline")
        if d["thermal_max"] > 2:
            reasons.append("thermal")
        if d["pss_end_kib"] > d["pss_start_kib"] + 8192:
            reasons.append("PSS")
        results[key] = reasons
    if set(results) != set(CASES):
        raise ValueError("incomplete matrix")
    return results


if __name__ == "__main__":
    with Path(sys.argv[1]).open(newline="", encoding="utf-8") as src:
        data = csv.DictReader(src)
        if tuple(data.fieldnames or ()) != FIELDS:
            raise SystemExit("HOLD: header")
        try:
            verdicts = assess(data)
        except ValueError as exc:
            raise SystemExit("HOLD: " + str(exc))
    for key, reasons in verdicts.items():
        print(key, reasons or "within proposed counter limits")
    if any(verdicts.values()):
        raise SystemExit("HOLD")
    print("Human review required. No runtime admission.")
