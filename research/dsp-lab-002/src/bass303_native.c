/* SPDX-License-Identifier: GPL-3.0-only
 * Isolated Native Synth provider. One owner thread, no app registration. */
#include "native_contract.h"
#include "bass303.h"
#include <string.h>

enum { ENGINE_303 = 303, DEFAULT_PATCH = 0 };
_Static_assert(NS_SAMPLE_RATE == BASS303_SR && NS_PARTS == 4, "incompatible bus");
_Static_assert(BASS303_NPARAMS == 12 && BASS303_MAX_BLOCK == 256, "upstream drift");
_Static_assert(NS_CONTROL_FRAMES % BASS303_CTRL == 0, "control cadence");
_Static_assert(sizeof(float) == 4, "JNI sample width");

typedef struct {
    bass303_t synth;
    uint8_t selected;
    uint8_t current;  /* 0 is free: Native Synth accepts notes 1..127 */
    uint8_t held[128];
} Part;

static struct {
    enum { FRESH, ACTIVE, TERMINAL } state;
    Part parts[NS_PARTS];
    float mono[BASS303_MAX_BLOCK];
} provider;

int ns_boot(void) {
    if (provider.state != FRESH) return NS_CLOSED;
    provider.state = ACTIVE;
    return NS_OK;
}

int ns_select(unsigned p, unsigned engine, unsigned preset) {
    if (provider.state != ACTIVE) return NS_CLOSED;
    if (p >= NS_PARTS || engine != ENGINE_303 || preset != DEFAULT_PATCH) return NS_BAD;
    Part *part = &provider.parts[p];
    if (part->selected) {
        if (!part->synth.idle) return NS_BUSY;
        for (unsigned n = 1; n < 128; ++n)
            if (part->held[n]) return NS_BUSY;
    }
    bass303_init(&part->synth);
    part->selected = 1;
    return NS_OK;
}

int ns_ready(unsigned p) {
    if (provider.state != ACTIVE) return NS_CLOSED;
    if (p >= NS_PARTS) return NS_BAD;
    return provider.parts[p].selected ? NS_OK : NS_NOT_READY;
}

int ns_set_e(unsigned p, unsigned i, int value) {
    int status = ns_ready(p);
    if (status != NS_OK) return status;
    if (i >= BASS303_NPARAMS || value < 0 || value > bass303_param((int)i)->max)
        return NS_BAD;
    /* Use the original live pot setter, never edit derived coefficients here. */
    bass303_set(&provider.parts[p].synth, (int)i, value);
    return NS_OK;
}

int ns_note_on(unsigned p, unsigned note, unsigned velocity) {
    int status = ns_ready(p);
    if (status != NS_OK) return status;
    if (!note || note > 127 || !velocity || velocity > 127) return NS_BAD;
    Part *part = &provider.parts[p];
    if (part->held[note]) return NS_BUSY;
    bass303_note_on(&part->synth, (int)note, velocity >= 100, part->current != 0);
    part->held[note] = 1;
    part->current = (uint8_t)note;
    return NS_OK;
}

int ns_note_off(unsigned p, unsigned note) {
    int status = ns_ready(p);
    if (status != NS_OK) return status;
    Part *part = &provider.parts[p];
    if (!note || note > 127 || !part->held[note]) return NS_BAD;
    part->held[note] = 0;
    /* X0X MIDI last-note priority: no fallback to older notes. */
    if (part->current == note) {
        bass303_note_off(&part->synth);
        part->current = 0;
    }
    return NS_OK;
}

int ns_render(unsigned frames, float *out, unsigned capacity) {
    if (provider.state != ACTIVE) return NS_CLOSED;
    if (!frames || frames > NS_MAX_FRAMES || !out || capacity < 2 * frames)
        return NS_BAD;
    memset(out, 0, 2 * frames * sizeof(*out));
    for (unsigned p = 0; p < NS_PARTS; ++p) {
        Part *part = &provider.parts[p];
        if (!part->selected) continue;
        for (unsigned pos = 0; pos < frames; ) {
            unsigned n = frames - pos;
            if (n > BASS303_MAX_BLOCK) n = BASS303_MAX_BLOCK;
            bass303_render(&part->synth, provider.mono, (int)n);
            for (unsigned i = 0; i < n; ++i) {
                float v = provider.mono[i] / NS_PARTS;
                out[2 * (pos + i)] += v;
                out[2 * (pos + i) + 1] += v;
            }
            pos += n;
        }
    }
    return NS_OK;
}

int ns_release(void) {
    if (provider.state != ACTIVE) return NS_CLOSED;
    for (unsigned p = 0; p < NS_PARTS; ++p) {
        Part *part = &provider.parts[p];
        if (part->selected) bass303_all_off(&part->synth);
        memset(part->held, 0, sizeof part->held);
        part->current = 0;
    }
    return NS_OK;
}

int ns_close(void) {
    if (ns_release() != NS_OK) return NS_CLOSED;
    provider.state = TERMINAL;
    return NS_OK;
}
