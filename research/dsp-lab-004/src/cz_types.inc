/* DSP-LAB-004, 2026-12-29: extracted for Android. Context-local state, serial DSP. */
/* SPDX-License-Identifier: GPL-3.0-only
 * Copyright (C) 2026 Kerem Kilic (Ellic Studio)
 * Portions Copyright (C) 2026 Leo Kuroshita (@kurogedelic), Hügelton Instruments */
typedef struct { uint32_t rate[8]; int32_t level[8]; uint8_t sustain, end; } cz_env_def_t;
typedef struct { int32_t level; uint8_t stage, gate; } cz_env_t;
typedef struct { float level; uint8_t stage, gate; } cz_native_env_t;
typedef struct { float note[2];int32_t fine[2];uint32_t a4[2],inc[2],valid; } cz_native_freq_t;
typedef struct {
    union { cz_env_t eg[2][3]; cz_native_env_t native_eg[2][3]; };
    uint32_t vib_phase, vib_ticks, noise;
    float native_dc[2];
    cz_native_freq_t native_freq;
} cz_voice_t;
typedef struct { float rate[8], level[8]; uint8_t sustain, end; } cz_native_def_t;
typedef struct {
    cz_voice_t v[NPOLY];
    cz_native_def_t native_def[2][3];
    uint8_t native_raw[128], native_valid;
} cz_part_t;
