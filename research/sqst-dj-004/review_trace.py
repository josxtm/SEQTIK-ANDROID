"""Review a private block trace, never play or synthesise samples."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import struct
from fractions import Fraction


def require(condition):
    if not condition:
        raise ValueError('invalid trace field, sequence or budget')


def integer(x):
    require(type(x) is int and 0 <= x < (1 << 63))
    return x


def quantiles(data):
    ordered = sorted(data)
    return {f'p{p}': ordered[math.ceil(p * len(ordered) / 100) - 1] for p in (50, 95, 99)}


def analyze(records, rate, block, pcm=None):
    """One generation per trace, after warmup. PCM contains ONLY valid interleaved frames."""
    require(8000 <= integer(rate) <= 192000 and block in (128, 256, 512, 1024))
    require(0 < len(records) <= rate * 15 // block)
    generation = integer(records[0]['generation'])
    require(generation > 0)
    expected = valid = underruns = previous_end = gaps = 0
    durations, jitter, late = [], [], 0
    for row in records:
        require(integer(row['generation']) == generation and integer(row['frame']) == expected)
        n = integer(row['valid'])
        require(n <= block)
        start, end = integer(row['start_ns']), integer(row['end_ns'])
        require(previous_end <= start <= end)
        if previous_end:
            interval = start - previous_start
            jitter.append(abs(interval - Fraction(block * 10**9, rate)))
        previous_end, previous_start = end, start
        durations.append(end - start)
        late += (end - start) * rate > block * 10**9
        expected += block
        valid += n
        gaps += integer(row['discontinuities'])
        underruns += integer(row['underruns'])
    result = dict(generation=generation, requested=expected, valid=valid, missing=expected-valid,
                  nominal_hz=rate, render_ns=quantiles(durations), over_budget=late,
                  discontinuities=gaps, underruns=underruns, effective_hz=None,
                  dispatch_deviation_ns=quantiles([round(x) for x in jitter]) if jitter else None)
    if pcm is not None:
        require(len(pcm) == valid * 8 and valid > 0)
        power, peak, rail, clipping = 0.0, 0.0, 0, 0
        for (x,) in struct.iter_unpack('<f', pcm):
            require(math.isfinite(x))
            peak = max(peak, abs(x))
            power += x * x
            rail += abs(x) >= 1
            clipping += abs(x) > 1
        result.update(rms=math.sqrt(power / (valid * 2)), peak=peak, full_scale=rail,
                      outside_unit=clipping, pcm_sha256=hashlib.sha256(pcm).hexdigest())
    return result


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('trace', type=Path)
    p.add_argument('rate', type=int)
    p.add_argument('frames', type=int)
    p.add_argument('--pcm', type=Path)
    a = p.parse_args()
    require(a.trace.stat().st_size <= 8 << 20)
    if a.pcm:
        require(a.pcm.stat().st_size <= 192000 * 15 * 8)
    rows = [json.loads(line) for line in a.trace.read_text().splitlines()]
    print(json.dumps(analyze(rows, a.rate, a.frames, a.pcm.read_bytes() if a.pcm else None),
                     allow_nan=False, indent=2))
