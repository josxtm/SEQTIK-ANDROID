#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# Copyright (C) 2026 Kerem Kilic (Ellic Studio)
# Portions Copyright (C) 2026 Leo Kuroshita (@kurogedelic), Hügelton Instruments

# DSP-LAB-004, 2026-12-29. Only the arithmetic tables used by these cores.
# SLOOP tools/gen_tables.py and MELODEE tools/gen_tables.py (see NOTICE.md).
import math, struct
from pathlib import Path
FS, CTL = 44100, 32
def arr(name, ctype, vals, per=12, ram=False):
    """a table in flash (XIP, through the cache); ram: in RAM (.data), for lookups every sample"""
    out = [f"static {'TABLE_RAM ' if ram else 'const '}{ctype} {name}[{len(vals)}] = {{"]
    for i in range(0, len(vals), per):
        out.append("    " + ", ".join(str(v) for v in vals[i:i + per]) + ",")
    out.append("};")
    return out
def f32(x):
    """x rounded to an IEEE single, as C stores a float"""
    return struct.unpack("f", struct.pack("f", x))[0]

def sloop():
    L = []
    # (1025 points: SINE[i + 1] needs no wrap: FM6's operators; the others mask)
    L += arr("SINE", "int16_t", [int(round(32767 * math.sin(2 * math.pi * i / 1024))) for i in range(1025)])
    # phase increment for pitch in 1/16 semitone, MIDI 0..127
    inc = []
    for p in range(128 * 16):
        f = 440.0 * 2 ** ((p / 16 - 69) / 12)
        inc.append(min(int(f / FS * 2 ** 32), 0x7FFFFFFF))
    # (SLOOP 2.5: only the top octave is stored, 192 entries instead of 2048: 7.4 KiB of flash. Exact: each
    # entry is floor(f / FS * 2^32), and floor(floor(x) / 2^k) = floor(x / 2^k): every golden render is unchanged)
    L += arr("PITCH_OCT", "uint32_t", inc[2048 - 192:], 8)
    L += ["/* phase increment of pitch p, 1/16 semitone 0..2047: the top octave's entry, k octaves down */",
          "static inline uint32_t pitch_inc(uint32_t p)",
          "{",
          "    uint32_t k;",
          "    if (p > 2047u)",
          "        p = 2047u;",
          "    k = (2047u - p) / 192u;",
          "    return PITCH_OCT[p + 192u * k - (2048u - 192u)] >> k;",
          "}"]
    # filter cutoff 30 Hz .. 16 kHz
    fc = [30.0 * ((16000 / 30) ** (v / 127)) for v in range(128)]
    L += arr("SVF_G", "uint16_t", [int(4096 * math.tan(math.pi * min(f, 0.45 * FS) / FS)) for f in fc])
    # per-sample exponential decay for drum voices: 5 ms .. 4 s to -60 dB, Q16
    dms = [5.0 * (800 ** (v / 127)) for v in range(128)]
    L += arr("DECAY_K", "uint16_t", [min(65535, int(65536 * math.exp(-6.9 / (m / 1000 * FS)))) for m in dms])
    # soft clip curve for |x| in 0..2 (Q12 in, Q15 out): tanh
    L += arr("TANH_Q15", "int16_t", [int(32767 * math.tanh(i / 256 * 2)) for i in range(257)])

    return L

def prophet():
    L = []
    # phase increment for pitch in 1/16 semitone, MIDI 0..127
    inc = []
    for p in range(128 * 16):
        f = 440.0 * 2 ** ((p / 16 - 69) / 12)
        inc.append(min(int(f / FS * 2 ** 32), 0x7FFFFFFF))
    # stored as its top octave (1856..2047) shifted down: floor(floor(x) / 2^k) = floor(x / 2^k), so
    # pitch_inc(p) equals the 2048-entry table bit for bit (checked here); 7.4 KB less flash
    oct_ = inc[1856:2048]
    assert all(inc[q] == oct_[(q + 64) % 192] >> (10 - (q + 64) // 192) for q in range(2048))
    assert all((q + 64) * 21846 >> 22 == (q + 64) // 192 for q in range(2048))
    L += arr("PITCH_OCT", "uint32_t", oct_, 8)
    L += ["/* phase increment of pitch p in 1/16 semitone, 0..2047 (MIDI 0..127): 440 Hz * 2^((p / 16 - 69) / 12) */",
          "static inline uint32_t pitch_inc(uint32_t p)",
          "{",
          "    uint32_t i = p + 64u, o = (i * 21846u) >> 22;     /* i / 192: the octave above PITCH_OCT's - 10 */",
          "    return PITCH_OCT[i - o * 192u] >> (10u - o);",
          "}"]
    # times 1 ms .. 10 s (exponential), env in Q24 (1.0 = 1<<24)
    ms = [1.0 * (10000 ** (v / 127)) for v in range(128)]
    L += arr("ENV_LIN", "uint32_t", [max(1, int((1 << 24) * CTL / (m * FS / 1000))) for m in ms], 8)
    # filter cutoff 30 Hz .. 16 kHz
    fc = [30.0 * ((16000 / 30) ** (v / 127)) for v in range(128)]
    L += [f"#define P5_KEYTRACK_HALF_Q7 {round(128 * 256 * 127 * math.log(2) / (2 * 192 * math.log(fc[-1] / fc[0])))}"]
    # LFO rate, raw 0..127. Measured on a Rev-4 factory demo (rates 74..97 -> 2.4..8.4 Hz,
    # within 2 %): ln Hz = -3.1005 + 0.05387 raw, bent at the ends to the documented .022 / 500 Hz.
    def p5_lfo_hz(v):
        x = -3.1005 + 0.05387 * v
        if v > 100:
            x += (math.log(500) - (-3.1005 + 0.05387 * 127)) * ((v - 100) / 27) ** 2
        if v < 20:
            x -= (-3.1005 - math.log(.022)) * ((20 - v) / 20) ** 2
        return math.exp(x)
    L += arr("P5_LFO_INC", "uint32_t", [int(p5_lfo_hz(v) / FS * 2**32) for v in range(128)], 8)
    # LFO amount response (initial + wheel + pressure), normalized. Rev-4 vibrato depth measured at
    # 18..55 fits 0.0519 * raw^1.737 cents; the full scale (235 cents) lives in the engine.
    L += arr("P5_AMOUNT", "float", [f"{(v / 127) ** 1.737:.9e}f" for v in range(128)])
    # Keep the calibrated times, without quantizing rates to Q24/Q16.
    p5ms = [10000 ** (v / 127) for v in range(128)]
    L += arr("P5_ENV_ATK", "float", [f"{CTL / (m * FS / 1000):.9e}f" for m in p5ms])
    L += arr("P5_ENV_EXP", "float", [f"{1 - math.exp(-CTL / (m / 1000 * FS)):.9e}f" for m in p5ms])
    L += arr("P5_ENV_SSM", "float", [f"{CTL / (3.6 * m * FS / 1000):.9e}f" for m in p5ms])
    # TPT coefficients at the selected oversampling rate. Keep this small
    # RAM table for audio-rate Poly-Mod; feedback division and tanh use fp32.
    for os in (2, 1):
        L += ["#if P5_OVERSAMPLE == 2" if os == 2 else "#else"]
        vals = [math.tan(math.pi * f / (os * FS)) / (1 + math.tan(math.pi * f / (os * FS))) for f in fc]
        g = arr("P5_TPT_G", "float", [f"{v:.9e}f" for v in vals])
        L += g
    L += ["#endif"]  # oversampling
    tanh = arr("P5_TANH", "float", [f"{math.tanh(i / 128):.9e}f" for i in range(1025)])
    L += tanh
    exp2 = arr("P5_EXP2", "float", [f"{2 ** (i / 512):.9e}f" for i in range(514)])
    L += exp2

    return L

def cz():
    # MSFA Q30 rotation, Q24 output, Apache-2.0. Freeze before linking.
    # from the rotation's two constants, half of each log and the exponents' steps: 8.6 KB less flash, bit for bit
    c = math.floor(math.cos(2 * math.pi / 1024) * (1 << 30) + 0.5)
    s = math.floor(math.sin(2 * math.pi / 1024) * (1 << 30) + 0.5)
    u, v, sin_t = 1 << 30, 0, [0] * 1025
    for i in range(512):
        sin_t[i] = (v + 32) >> 6
        sin_t[i + 512] = -((v + 32) >> 6)
        u, v = (u * c - v * s + (1 << 29)) >> 30, (u * s + v * c + (1 << 29)) >> 30
    assert all(abs(x) <= 1 << 24 and f32(x / 2**24) == x / 2**24 for x in sin_t)   # (float)x * 2^-24 is exact

    return arr("FM6_SIN","float",[float(x/2**24).hex()+"f" for x in sin_t])

for name, fn in (("sloop",sloop),("prophet",prophet),("cz",cz)):
    Path("out",name+"_tables.h").write_text(chr(10).join(fn())+chr(10))
