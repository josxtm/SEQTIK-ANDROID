/* DSP-LAB-004, 2026-12-29: extracted for Android. Context-local state, serial DSP. */
/* SPDX-License-Identifier: GPL-3.0-only
 * Copyright (C) 2026 Kerem Kilic (Ellic Studio) */
/* Prophet prototype: native patches and five (experimental dual-core: eight) voices, with two provisional
 * filter characters. Stored engine ID 19 is independent of legacy ANALOG.
 * MELODEE_PROPHET_PROTOTYPE additionally aliases ID 0 for measurement rigs. */
#include "fastmath.h"
#include "prophet_patch.h"
#if MELODEE_DUAL_CORE
#define P5_POLY 8u
#else
#define P5_POLY 5u
#endif
static uint32_t p5_poly(void)
{
#if MELODEE_DUAL_CORE
    if (audio_worker_online) return P5_POLY;
#endif
    return 5u;
}
typedef struct { float value; uint8_t stage; } p5_env_t;
typedef struct {
    uint32_t phase[2];
    float z[4], triangle, sync_tail;
    int32_t noise;
    int32_t drift, filter_drift, amp_drift, env_drift;
    float filter_prev, amp_prev;
    int32_t glide_pitch, last_pcm;
    float coeff_cut, coeff_k, coeff_g[4], coeff_inv;
    uint32_t coeff_valid;
    p5_env_t filter, amp;
} p5_voice_t;
typedef struct {
    float f0,a0,f1,a1,cut,k,filter_gain,filter_velocity,amp_velocity,env_amount;
    float pa_env,pa_b,pf_env,pf_b,pw_env,pw_b,pwm_a,pwm_b,la,lb,ln;
    uint32_t ia,ib;
    const float *wheel,*wheel_pitch;
} p5_render_params_t;
typedef struct { p5_voice_t voice[P5_POLY]; uint32_t lfo; int32_t lfo_value, last_pitch, mod_noise, dc_x1, dc_y1; float wheel[CTL * P5_OVERSAMPLE], wheel_pitch[CTL * P5_OVERSAMPLE]; uint8_t value[56],input_key[56],base_valid; int16_t base_e[8]; int32_t coarse_a,coarse_b,fixed_b,fine_b; p5_render_params_t base; } p5_part_t;
