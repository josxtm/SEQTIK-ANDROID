/* SPDX-License-Identifier: GPL-3.0-only */
/* Copyright (C) 2026 Joakim Eriksson; exact module preset data. */
typedef struct {
    const char *name;
    uint8_t fam, k[4];
    float x[4], gain;
} preset_t;
/* CLAV x: second pickup (+1 in phase, -1 out of phase), resonance, envelope depth (octaves), band-pass;
 * E.PIANO x: bell, hammer hardness, bark, the tone bar's beat (Hz); PIANO x: detune (cents), stiffness.
 * PIANO's knobs: TONE what the string's high partials lose, DECAY the bridge's weight (a heavy one takes less),
 * HARDNESS the felt's; GRAND's values are the model's own, the other two move from them */
static const preset_t PRESETS[] = {
    {"CLAV BRIGHT", FAM_CLAV, {92, 64, 30, 96}, {-0.5f, 0.05f, 1.0f, 0.0f}, 1.4f},
    {"CLAV MELLOW", FAM_CLAV, {54, 64, 92, 96}, {0.0f, 0.10f, 0.6f, 0.0f}, 1.75f},
    {"CLAV MUTED", FAM_CLAV, {60, 8, 46, 100}, {1.0f, 0.15f, 0.8f, 0.0f}, 1.15f},
    {"CLAV WAH", FAM_CLAV, {64, 50, 40, 96}, {-1.0f, 0.60f, 2.5f, 1.0f}, 1.3f},
    {"EP SOFT", FAM_EP, {40, 80, 30, 96}, {0.3f, 0.2f, 0.2f, 0.25f}, 1.5f},
    {"EP BARK", FAM_EP, {70, 70, 100, 96}, {0.6f, 0.6f, 0.9f, 0.35f}, 1.3f},
    {"EP BELL", FAM_EP, {90, 90, 44, 96}, {1.0f, 0.9f, 0.3f, 0.5f}, 1.3f},
    {"GRAND", FAM_PIANO, {70, 76, 60, 96}, {0.6f, 0.5f, 0.0f, 0.0f}, 0.85f},
    {"UPRIGHT", FAM_PIANO, {48, 52, 40, 96}, {1.5f, 0.7f, 0.0f, 0.0f}, 1.1f},
    {"HONKY", FAM_PIANO, {84, 60, 90, 96}, {9.0f, 0.6f, 0.0f, 0.0f}, 0.95f},
};
