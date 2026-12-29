/* SPDX-License-Identifier: GPL-3.0-only */
#include "model.h"
#ifdef PROPHET
#include "prophet.inc"
#elif defined(CZ)
#include "cz.inc"
#endif

#define TAG (0x4c340000u + KEY)
static int valid(const track_t *t) {
    return t && (uintptr_t)t % _Alignof(track_t) == 0 && t->tag == TAG;
}

static int init(void *mem, size_t bytes, unsigned preset) {
    if (!mem || (uintptr_t)mem % _Alignof(track_t) || bytes < sizeof(track_t) || preset)
        return BAD;
    track_t *t = mem;
    memset(t,0,sizeof *t);
#ifdef SLOOP
    /* Original neutral lab descriptors, no upstream kit/bank. */
    t->seed = 0x1234567u;
    t->decay = 4;
    for (unsigned i=0; i<DS_LANES; ++i) {
        dsnd_t *d = &t->kit[i];
        d->wave = i % 6;
        d->src = i % 5;
        d->pitch = 36 + i;
        d->tlev = 80;
        d->nlev = 40;
        d->level = 128;
        d->flt = DF_LP | DF_ALL;
        d->fcut = 90;
        d->decay = 40;
        d->ndec = 24;
        d->chip = 80;
        if (!d->wave && !d->src) d->wave = DW_SINE;
    }
#elif defined(PROPHET)
    p5_patch_init(&t->patch);
    p5_track_accept(t);
    if (p5_cap(t) != NVOICE) return BAD;
    p5_cache_update(t,&t->dsp,t->patch.raw);
#else
    cz_patch_init(t->patch.raw);
    if (!cz_patch_valid(t->patch.raw)) return BAD;
    cz_native_block(t);
#endif
    t->tag = TAG;
    return OK;
}

static int set_e(void *mem,unsigned index,int value) {
    track_t *t = mem;
    if (!valid(t)) return CLOSED;
#ifdef SLOOP
    switch (index) {
    case 0:
        if (value < -384 || value > 384) return BAD;
        t->tune16 = value;
        break;
    case 1:
        if (value < 0 || value > 7) return BAD;
        t->decay = value;
        break;
    case 2:
        if (value < 0 || value > 255) return BAD;
        t->crush = value;
        break;
    default: return BAD;
    }
#elif defined(PROPHET)
    if (index >= 8) return BAD;
    int limit = index==2 || index==3 ? 24 : 63;
    if (value < -limit || value > limit) return BAD;
    t->p[index] = (int16_t)value;
    p5_cache_update(t,&t->dsp,t->patch.raw);
#else
    (void)value;
    return index < 8 ? UNSUPPORTED : BAD;
#endif
    return OK;
}

/* As in drums.c, prefer a free slot, then the oldest. Use unsigned age
 * differences so a wrap of the hit counter does not reverse normal order. */
static unsigned slot(track_t *t, unsigned note) {
    unsigned best = 0;
    for (unsigned i=0; i<NVOICE; ++i) {
        voice_t *v = &t->v[i];
#ifdef SLOOP
        if ((note==42 || note==44) && v->note==46) v->active = v->gate = 0;
#else
        if (v->active && v->note==note) return i;
#endif
    }
    for (unsigned i=0; i<NVOICE; ++i) {
        if (!t->v[i].active) return i;
        if (t->age-t->v[i].age > t->age-t->v[best].age) best=i;
    }
    return best;
}

static int note_on(void *mem,unsigned note,unsigned vel) {
    track_t *t = mem;
    if (!valid(t)) return CLOSED;
    if (!note || note>127 || !vel || vel>127) return BAD;
    unsigned i = slot(t,note);
    voice_t *v = &t->v[i];
#ifndef SLOOP
    t->was = v->active && v->note==note;
#ifdef PROPHET
    int legato = t->was && v->gate;
#endif
    if (!t->was) memset(v,0,sizeof *v);
#endif
    v->active = v->gate = 1;
    v->age = ++t->age;
    v->note = note;
    v->pitch16 = v->pitch_cur = (int32_t)note*16;
    v->vel = v->mvel = vel;
#ifdef SLOOP
    ds_on(&t->seed,&t->ds[i],t->kit,t->crush,note,vel,t->tune16,t->decay);
#elif defined(PROPHET)
    if (legato) p5_legato(t,v);
    else p5_note_on(t,v);
#else
    cz_native_note_on(t,v);
#endif
    return OK;
}

static int note_off(void *mem,unsigned note) {
    track_t *t = mem;
    if (!valid(t)) return CLOSED;
    if (!note || note>127) return BAD;
    int result = BAD;
    for (unsigned i=0; i<NVOICE; ++i) {
        voice_t *v = &t->v[i];
        if (v->active && v->gate && v->note==note) {
            v->gate = 0;
            result = OK;
        }
    }
    return result;
}

static int release(void *mem) {
    track_t *t = mem;
    if (!valid(t)) return CLOSED;
    for (unsigned i=0; i<NVOICE; ++i) t->v[i].gate = 0;
    return OK;
}
static int close_part(void *mem) {
    if (!valid(mem)) return CLOSED;
    memset(mem,0,sizeof(track_t));
    return OK;
}

/* Keep the original kernels linked, private and unreachable from F04.
 * Future, untested single control quantum. No audio endpoint. */
#if defined(__clang__)
__attribute__((used,retain,noinline))
#else
__attribute__((used,noinline))
#endif
static void private_block32(track_t *t, int32_t *out) {
    DSP_GUARD();
    memset(out,0,CTL*sizeof *out);
#ifdef PROPHET
    unsigned count = 0;
    p5_block(t);
#elif defined(CZ)
    cz_native_block(t);
#endif
    for (unsigned i=0; i<NVOICE; ++i) {
        voice_t *v = &t->v[i];
        if (!v->active) continue;
#ifdef SLOOP
        int32_t tmp[CTL];
        v->active = ds_render(&t->ds[i],tmp,CTL);
        for (unsigned j=0; j<CTL; ++j) out[j] += tmp[j];
#else
        vmod_t m = {.pitch16=v->pitch16, .shape=64<<8, .amp0=32767, .amp1=32767};
#ifdef PROPHET
        p5_render(t,v,out,CTL,&m);
        v->active = !p5_done(t,v);
        ++count;
#else
        cz_native_render(t,v,out,CTL,&m);
        v->active = !cz_native_done(t,v);
#endif
#endif
    }
#ifdef PROPHET
    p5_post(t,out,CTL,count);
#endif
}

EXPORTED const lab_controls *ENTRY(void) {
    static const lab_controls api = {
        1, KEY, NVOICE, sizeof(track_t), _Alignof(track_t),
        init, set_e, note_on, note_off, release, close_part
    };
    return &api;
}
