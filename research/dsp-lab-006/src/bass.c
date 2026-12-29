/* SPDX-License-Identifier: GPL-3.0-only
 * Adapted from DSP-LAB-002 bass303_native.c, 2026-12-29.
 * One caller-owned voice per context. No legacy singleton or JNI. */
#include "bench.h"
#include "bass303.h"
#include <string.h>

typedef struct {
    bass303_t core;
    uint8_t held[128], current;
} Bass;
_Static_assert(BASS303_SR==RATE && BASS303_MAX_BLOCK==256 && BASS303_NPARAMS==12,
               "BASS303 drift");
static int init(void *mem, size_t bytes, unsigned preset) {
    if (!mem || (uintptr_t)mem % _Alignof(Bass) || bytes<sizeof(Bass) || preset) return BAD;
    memset(mem,0,sizeof(Bass));
    bass303_init(&((Bass*)mem)->core);
    return OK;
}
static int set(void *mem,unsigned i,int val) {
    if (i>=BASS303_NPARAMS || val<0 || val>bass303_param((int)i)->max) return BAD;
    bass303_set(&((Bass*)mem)->core,(int)i,val);
    return OK;
}
static int on(void *mem,unsigned note,unsigned vel) {
    Bass *s=mem;
    if (!note || note>127 || !vel || vel>127) return BAD;
    if (s->held[note]) return BUSY;
    bass303_note_on(&s->core,(int)note,vel>=100,s->current!=0);
    s->held[note]=1;
    s->current=(uint8_t)note;
    return OK;
}
static int off(void *mem,unsigned note) {
    Bass *s=mem;
    if (!note || note>127 || !s->held[note]) return BAD;
    s->held[note]=0;
    if (note==s->current) {
        bass303_note_off(&s->core);
        s->current=0;
    }
    return OK;
}
static int release(void *mem) {
    Bass *s=mem;
    bass303_all_off(&s->core);
    memset(s->held,0,sizeof s->held);
    s->current=0;
    return OK;
}
static int close_bass(void *mem) {
    memset(mem,0,sizeof(Bass));
    return OK;
}
const lab_controls *bass_controls(void) {
    static const lab_controls api={1,BASS,1,sizeof(Bass),_Alignof(Bass),
                                   init,set,on,off,release,close_bass};
    return &api;
}
void bass_float(void *ctx,float *out,unsigned n) {
    bass303_render(&((Bass*)ctx)->core,out,(int)n);
}
