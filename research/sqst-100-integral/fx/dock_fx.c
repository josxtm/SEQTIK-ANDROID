/* SPDX-License-Identifier: GPL-3.0-only */
/* Copyright (C) 2026 Joakim Eriksson, fm1-dock v1.2.0
 * Host state isolation/admission adapter by DOTJOS, SQST-100 F04.
 * Exact original arithmetic, except reviewed CRUSH signed-shift UB fix.
 * Owner thread only. No live integration or render performed here. */
#include "dock_fx.h"
#include <string.h>
#define STAGES 4
#define SW_FRAMES 512u

static int crush_init(Crush *q) { q->held[0] = q->held[1] = 0; q->count = 0; return 0; }

static void crush_set(Crush *q, uint32_t k, int32_t v)          /* the main loop's */
{
    if (k < 3u) q->val[k] = v;
    q->shift = 16 - q->val[0];
    q->hold = q->val[1];
    q->wet = q->val[2] * 65536 / 100;
}

static void crush_run(Crush *q, int32_t *lr, uint32_t n)        /* the audio interrupt's */
{
    int32_t s = q->shift, h = q->hold, w = q->wet, c = q->count;
    uint32_t i;
    for (i = 0; i < n; i++) {
        int32_t l = lr[2 * i], r = lr[2 * i + 1];
        if (c == 0) {                           /* a new value: the nearest step (zero is one: no DC when idle) */
            q->held[0] = ((l + ((1 << s) >> 1)) >> s) * (1 << s);
            q->held[1] = ((r + ((1 << s) >> 1)) >> s) * (1 << s);
        }
        if (++c >= h) c = 0;
        l += (int32_t)(((int64_t)(q->held[0] - l) * w) >> 16);
        r += (int32_t)(((int64_t)(q->held[1] - r) * w) >> 16);
        lr[2 * i] = l > 32767 ? 32767 : l < -32767 ? -32767 : l;
        lr[2 * i + 1] = r > 32767 ? 32767 : r < -32767 ? -32767 : r;
    }
    q->count = c;
}


#define CENTRE 22282                            /* Q15 0.68 */

static int phaser_init(Phaser *q)
{
    int c, s;
    for (c = 0; c < 2; c++) { q->last[c] = 0; for (s = 0; s < STAGES; s++) q->zs[c][s] = 0; }
    q->ph = 0;
    return 0;
}

static void phaser_set(Phaser *q, uint32_t k, int32_t v)          /* the main loop's */
{
    uint32_t m16, nrm;
    if (k < 4u) q->val[k] = v;
    q->inc = (uint32_t)(5 + 495 * q->val[0] * q->val[0] / 10000) * 974u;     /* 0.05 .. 5 Hz, slow at the bottom */
    q->half = q->val[1] * 8847 / 100;                                     /* 0.27 of the range at 100 % */
    q->fb = q->val[2] * 27853 / 100;                                      /* up to 0.85 */
    m16 = (uint32_t)q->val[3] * 65536u / 100u;
    nrm = (0x80000000u / (65536u + m16)) << 1;                      /* 65536 / (1 + m): the sum keeps its level */
    q->dryg = (int32_t)nrm;
    q->wetg = (int32_t)(((uint64_t)nrm * m16) >> 16);
}

static void phaser_run(Phaser *q, int32_t *lr, uint32_t n)        /* the audio interrupt's */
{
    int32_t f = q->fb, dg = q->dryg, wg = q->wetg, hf = q->half;
    uint32_t i, p = q->ph;
    for (i = 0; i < n; i++, p += q->inc) {
        int c;
        for (c = 0; c < 2; c++) {
            uint32_t t = (p + (c ? 0x40000000u : 0u)) >> 15;
            int32_t x = lr[2 * i + c], y, a, s;
            if (t > 65535u) t = 131071u - t;                        /* a triangle, 0..65535 */
            a = -(CENTRE + (int32_t)(((int64_t)hf * ((int32_t)t - 32768)) >> 15));   /* (the products below are rounded, not floored: a floor leaves a DC in the loop) */
            y = x + (int32_t)(((int64_t)f * q->last[c] + 16384) >> 15);
            if (y > 65535) y = 65535;
            if (y < -65535) y = -65535;
            for (s = 0; s < STAGES; s++) {          /* y = a x + z;  z = x - a y */
                int32_t o = (int32_t)(((int64_t)a * y + 16384) >> 15) + q->zs[c][s];
                q->zs[c][s] = y - (int32_t)(((int64_t)a * o + 16384) >> 15);
                y = o;
            }
            q->last[c] = y;
            y = (int32_t)(((int64_t)x * dg + (int64_t)y * wg + 32768) >> 16);
            lr[2 * i + c] = y;                      /* (not clamped: the host does, after MASTER) */
        }
    }
    q->ph = p;
}


static int tremolo_init(Tremolo *q) { return 0; }

static void tremolo_set(Tremolo *q, uint32_t k, int32_t v)          /* the main loop's: a value turned (or kept from before) */
{
    if (k == 0) q->inc = (uint32_t)v * 9739u;      /* v / 10 Hz: 2^32 / 44100 a Hz */
    else q->depth = v * 65536 / 100;
}

static void tremolo_run(Tremolo *q, int32_t *lr, uint32_t n)        /* the audio interrupt's: n frames, L R, in place */
{
    uint32_t i;
    for (i = 0; i < n; i++, q->ph += q->inc) {
        uint32_t t = q->ph >> 15;
        int32_t g;
        if (t > 65535u) t = 131071u - t;        /* a triangle, 0..65535 */
        g = 65536 - (int32_t)(((int64_t)q->depth * (int32_t)t) >> 16);
        lr[2 * i] = (int32_t)(((int64_t)lr[2 * i] * g) >> 16);
        lr[2 * i + 1] = (int32_t)(((int64_t)lr[2 * i + 1] * g) >> 16);
    }
}


static inline int32_t sw_sat(int32_t v) { return v > 32767 ? 32767 : v < -32767 ? -32767 : v; }
static inline int32_t sw_q16(int32_t a, int32_t b) { return (int32_t)(((int64_t)a * b) >> 16); }
/* a rate in mHz as the phase a sample: Hz 2^32 / 44100 */
static inline uint32_t sw_inc(uint32_t mhz) { return mhz * 97u + mhz * 39u / 100u; }

static void flanger_run(Flanger *q, int32_t *o, uint32_t n)
{
    int16_t *b = q->sw_buf;
    uint32_t i, w = q->sw_w, ph = q->sw_ph, inc;
    int32_t base, depth, fb, wet, dry;
    if (q->sw_new) {
        q->sw_c = q->sw_next;
        q->sw_new = 0;
    }
    inc = q->sw_c.inc; base = q->sw_c.base; depth = q->sw_c.depth; fb = q->sw_c.fb; wet = q->sw_c.wet; dry = q->sw_c.dry;
    for (i = 0; i < n; i++, w++) {
        uint32_t c;
        for (c = 0; c < 2u; c++) {              /* left, then right a quarter turn on */
            uint32_t p = ph + (c << 30), t = p >> 15, di, a;
            int32_t d, s0, s1, y, x = o[2 * i + c];
            if (t > 65535u) t = 131071u - t;    /* the triangle, 0..65535 */
            d = base + (int32_t)(((int64_t)depth * (int32_t)t) >> 16);
            di = (uint32_t)d >> 8;
            a = (uint32_t)d & 255u;
            s0 = b[(((w - di) & (SW_FRAMES - 1u)) << 1) | c];
            s1 = b[(((w - di - 1u) & (SW_FRAMES - 1u)) << 1) | c];
            y = s0 + (((s1 - s0) * (int32_t)a) >> 8);
            b[((w & (SW_FRAMES - 1u)) << 1) | c] = (int16_t)sw_sat(x + sw_q16(y, fb));
            o[2 * i + c] = sw_q16(x, dry) + sw_q16(y, wet);   /* (not clamped: the host does, after MASTER) */
        }
        ph += inc;
    }
    q->sw_w = w;
    q->sw_ph = ph;
}

static void flanger_set(Flanger *q, uint32_t k, int32_t v)
{
    sw_coef_t *c = &q->sw_next;
    if (k < 4u) q->val[k] = v;
    c->inc = sw_inc(50u + 1950u * (uint32_t)q->val[0] / 100u);
    c->base = 22 << 8;
    c->depth = (int32_t)(220u * (uint32_t)q->val[1] / 100u) << 8;
    c->fb = q->val[2] * 65536 / 100;
    c->wet = q->val[3] * 65536 / 100;
    c->dry = 65536 - c->wet / 4;
    __asm__ volatile("" ::: "memory");
    q->sw_new = 1;
}
static int flanger_init(Flanger *q) { return 0; }



static const int ranges[4][4][3]={
 {{2,16,8},{1,40,4},{0,100,100}},
 {{0,100,25},{0,100,70},{0,100,40},{0,100,50}},
 {{1,100,40},{0,100,60}},
 {{0,100,20},{0,100,60},{0,90,55},{0,100,50}}
};
static const unsigned counts[]={3,4,2,4};
int dockfx_set(DockFx *s,unsigned key,int value){
 if(!s||s->kind>=4||key>=counts[s->kind]||value<ranges[s->kind][key][0]||value>ranges[s->kind][key][1])return -1;
 switch(s->kind){case 0:crush_set(&s->state.crush,key,value);break;case 1:phaser_set(&s->state.phaser,key,value);break;case 2:tremolo_set(&s->state.tremolo,key,value);break;case 3:flanger_set(&s->state.flanger,key,value);break;}
 s->params[key]=value;return 0;
}
int dockfx_init(DockFx *s,unsigned kind){
 if(!s||kind>=4)return -1;
 memset(s,0,sizeof(*s));s->kind=kind;
 switch(kind){case 0:crush_init(&s->state.crush);break;case 1:phaser_init(&s->state.phaser);break;case 2:tremolo_init(&s->state.tremolo);break;case 3:flanger_init(&s->state.flanger);break;}
 for(unsigned i=0;i<counts[kind];i++)if(dockfx_set(s,i,ranges[kind][i][2]))return -1;
 return 0;
}
/* Candidate only: caller must be sole owner. The pinned upstream contract
 * expects signed 16-bit domain and stereo interleaved at 44100 Hz.
 * Caller owns downstream master saturation; do not silently chain out-of-range.
 * No processing outside the admitted tablet. */
int dockfx_process(DockFx *s,int32_t *lr,unsigned n){
 if(!s||s->kind>=4||!lr||n==0||n>128)return -1;
 for(unsigned i=0;i<2*n;i++)if(lr[i]<-32767||lr[i]>32767)return -1;
 switch(s->kind){case 0:crush_run(&s->state.crush,lr,n);break;case 1:phaser_run(&s->state.phaser,lr,n);break;case 2:tremolo_run(&s->state.tremolo,lr,n);break;case 3:flanger_run(&s->state.flanger,lr,n);break;}
 return 0;
}
