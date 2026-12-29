/* SPDX-License-Identifier: GPL-3.0-only
 * Copyright (C) 2026 Kerem Kilic (Ellic Studio) */
/* Rev-4 wire patches. Sequential's 2025 v1.03 files use ID 0x32 and
 * 19 full packed groups (133 raw bytes). The 1.4 MIDI guide instead says
 * ID 0x31 and 128 raw bytes. Keep both explicit layouts, including every
 * opaque byte; interpreting a parameter never modifies its stored value. */
#define P5_RAW_MAX 133u
#define P5_FRAME_MAX 159u
enum {
    P5_FREQ_A, P5_FREQ_B, P5_FINE_B, P5_SAW_A, P5_PULSE_A,
    P5_SAW_B, P5_TRI_B, P5_PULSE_B, P5_PW_A, P5_PW_B,
    P5_SYNC, P5_LOW_B, P5_KEY_B, P5_GLIDE, P5_LEVEL_A, P5_LEVEL_B,
    P5_NOISE, P5_CUTOFF, P5_RESONANCE, P5_KEY_FILTER, P5_FILTER_REV,
    P5_LFO_RATE, P5_LFO_INITIAL, P5_LFO_SAW, P5_LFO_TRI, P5_LFO_PULSE,
    P5_WHEEL_MIX, P5_WHEEL_FREQ_A, P5_WHEEL_FREQ_B, P5_WHEEL_PW_A,
    P5_WHEEL_PW_B, P5_WHEEL_FILTER, P5_POLY_ENV, P5_POLY_B,
    P5_POLY_FREQ, P5_POLY_PW, P5_POLY_FILTER, P5_VINTAGE,
    P5_PRESS_FILTER, P5_PRESS_LFO, P5_ENV_FILTER, P5_VEL_FILTER,
    P5_VEL_AMP, P5_ATTACK_FILTER, P5_ATTACK_AMP, P5_DECAY_FILTER,
    P5_DECAY_AMP, P5_SUSTAIN_FILTER, P5_SUSTAIN_AMP, P5_RELEASE_FILTER,
    P5_RELEASE_AMP, P5_RELEASE_ON, P5_UNISON, P5_UNISON_COUNT,
    P5_UNISON_DETUNE,
    P5_NAME = 65, P5_NAME_LEN = 20, P5_BEND = 86, P5_RETRIGGER = 87
};
typedef struct {
    uint8_t raw[P5_RAW_MAX];
    uint8_t size, model, command, group, program;
} p5_patch_t;

static void p5_patch_init(p5_patch_t *p)
{
    memset(p, 0, sizeof *p);
    p->size = P5_RAW_MAX; p->model = 0x32; p->command = 3;
    p->raw[P5_FREQ_A] = p->raw[P5_FREQ_B] = 24;
    p->raw[P5_FINE_B] = 0;
    p->raw[P5_VINTAGE] = 0;    /* 0: stable Rev 4 .. 127: Rev 1 */
    p->raw[P5_SAW_A] = p->raw[P5_KEY_B] = 1;
    p->raw[P5_PW_A] = p->raw[P5_PW_B] = 64;
    p->raw[P5_LEVEL_A] = p->raw[P5_CUTOFF] = 127;
    p->raw[P5_FILTER_REV] = 1; /* 0: Rev1/2 (SSI); 1: Rev3 (Curtis) */
    p->raw[P5_DECAY_FILTER] = p->raw[P5_DECAY_AMP] = 60;
    p->raw[P5_SUSTAIN_FILTER] = p->raw[P5_SUSTAIN_AMP] = 127;
    p->raw[P5_RELEASE_FILTER] = p->raw[P5_RELEASE_AMP] = 35;
    p->raw[P5_RELEASE_ON] = 1;
    p->raw[P5_BEND] = 0;
    p->raw[P5_UNISON_COUNT] = 5;
    memset(p->raw + P5_NAME, ' ', P5_NAME_LEN);
    memcpy(p->raw + P5_NAME, "INIT PROPHET", 12);
}
