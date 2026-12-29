#pragma once
/* SPDX-License-Identifier: GPL-3.0-only
 * DSP-LAB-004, 2026-12-29. Isolated control surface, one translation unit per engine. */
#include "control.h"
#include <string.h>
#ifdef CONTROL_TEST
#include <stdlib.h>
#define DSP_GUARD() abort()
#else
#define DSP_GUARD() ((void)0)
#endif
#define FS 44100
#define CTL 32
#define VOICE_FS 24000
#define MELODEE_DUAL_CORE 0
#define P5_OVERSAMPLE 1
#define NPOLY 8
#define tuning_a4 440u

#if (defined(SLOOP) + defined(PROPHET) + defined(CZ)) != 1
#error "Choose exactly one engine"
#endif
#if defined(SLOOP)
#define ENTRY sq_slds_f04
#define KEY 5
#define NVOICE 6
#include "sloop_tables.h"
#include "sloop.inc"
#elif defined(PROPHET)
#define ENTRY sq_melp5_f04
#define KEY 3
#define NVOICE 5
#include "prophet_tables.h"
#include "prophet_types.inc"
_Static_assert(NVOICE == P5_POLY, "serial Prophet");
#else
#define ENTRY sq_melcz_f04
#define KEY 4
#define NVOICE NPOLY
#include "cz_tables.h"
#include "cz_patch.h"
#include "cz_types.inc"
#endif

typedef struct {
    uint32_t ph[3], age;
    int32_t s[5], pitch16, pitch_cur;
    uint8_t active, gate, note, vel, mvel;
} voice_t;
typedef struct { int32_t pitch16, fine, cutoff, shape, amp0, amp1; } vmod_t;
enum { P_E0,P_E1,P_E2,P_E3,P_E4,P_E5,P_E6,P_E7,P_VOICE,P_PRIO,P_DETUNE,P_ALLOC };
enum { V_POLY,V_UNISON };
typedef struct {
    uint32_t tag, age;
    voice_t v[NVOICE];
#ifdef SLOOP
    uint32_t seed;
    int tune16, decay, crush;
    dsnd_t kit[DS_LANES];
    dsv_t ds[NVOICE];
#else
    int was;
#ifdef PROPHET
    int16_t p[12];
    int32_t bend_raw, bend_target, mw, at;
    p5_patch_t patch;
    p5_part_t dsp;
#else
    cz_patch_t patch;
    cz_part_t dsp;
#endif
#endif
} track_t;
