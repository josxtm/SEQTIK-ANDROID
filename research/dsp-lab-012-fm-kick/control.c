/* SPDX-License-Identifier: MPL-2.0 */
/* DSP-LAB-012: original FM-KICK hit/control path; render not exported or invoked. */
#include <stdint.h>
#include "dsp.h"
#define API __attribute__((visibility("default")))
_Static_assert(KP_N==48 && KT_N==7,"wrong source");
typedef struct { kick_t k; kparm_t p; int ready; } slot_t;
static slot_t slots[2];
static int valid(unsigned s){return s<2 && slots[s].ready;}
API int initialize(int s,int unused){
    (void)unused;if((unsigned)s>=2)return -1;
    kdsp_init(&slots[s].k,0);
    for(int i=0;i<KP_N;i++)slots[s].p.p[i]=(float)kp_lo(i);
    slots[s].ready=1;return KP_N;
}
API int minimum(int i,int unused){(void)unused;return (unsigned)i<KP_N?kp_lo(i):-1;}
API int maximum(int i,int unused){(void)unused;return (unsigned)i<KP_N?kp_hi(i):-1;}
API int inspect(int s,int i){return valid((unsigned)s)&&(unsigned)i<KP_N?(int)slots[s].p.p[i]:-1;}
API int assign(int key,int v){
    unsigned s=(uint32_t)key>>16,i=(uint32_t)key&65535u;
    if(!valid(s)||i>=KP_N||v<kp_lo(i)||v>kp_hi(i))return -1;
    slots[s].p.p[i]=(float)v;return v;
}
API int digest(int s,int unused){
    (void)unused;if(!valid((unsigned)s))return -1;
    uint32_t h=slots[s].k.rng;
    for(int i=0;i<KP_N;i++)h=(h^(uint32_t)slots[s].p.p[i])*16777619u;
    return (int)(h&0x7fffffffu);
}
/* Packed hit: bits 0..6 MIDI note, 7..13 velocity 1..127, 14..16 original flags.
   The DAW owns note mapping. Original pitch = KP_TUNE + semitone offset.
   Reference MIDI 36 follows upstream sequencer MIDI output (36 + semis).
   This preserves TUNE; production keyboard mapping remains subject to review. */
API int hit(int s,int packet){
    uint32_t w=(uint32_t)packet;
    if(!valid((unsigned)s)||(w>>17))return -1;
    unsigned note=w&127u,vel=(w>>7)&127u,flags=(w>>14)&7u;
    if(!vel)return -1;
    slot_t *x=&slots[s];
    kdsp_hit(&x->k,&x->p,(float)((int)note-36),(float)vel/127.0f,(int)flags);
    return x->k.active?1:0;
}
API int panic(int s,int unused){
    (void)unused;if(!valid((unsigned)s))return -1;
    kdsp_init(&slots[s].k,0);return 0;
}
API int active(int s,int unused){(void)unused;return valid((unsigned)s)?!!slots[s].k.active:-1;}
