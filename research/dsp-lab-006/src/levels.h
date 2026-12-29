/* SPDX-License-Identifier: GPL-3.0-only */
#pragma once
#include "bench.h"
#include <math.h>

/* Nominal full part, not a proven upper bound. Never boost sparse mixes. */
static inline float domain(unsigned key) {
    switch (key) {
    case BASS: return 1.0f;
    case DRUM: return 32768.0f*6;
    case PROPHET_ID: return 48000.0f*5;
    case CZ_ID: return 96000.0f*8;
    default: return 0;
    }
}
static inline int contribution(unsigned key,float raw,float *part) {
    float scale=domain(key);
    if (!scale || !isfinite(raw) || fabsf(raw)>4*scale) return FAULT;
    *part=(raw/scale)*0.125f;
    return OK;
}
static inline int safe_total(float total) {
    return isfinite(total) && fabsf(total)<=0.5f;
}
