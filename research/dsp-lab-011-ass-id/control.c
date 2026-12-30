/* SPDX-License-Identifier: GPL-3.0-or-later */
/* B01 control-only, original ASS ID DSP plus candidate fastmath. */
#include <stdint.h>
#include "drum_voice.h"
_Static_assert(DR_NPARTS==8 && DR_NPAR==3 && DR_NKITS==3,"wrong upstream");
#define N 26
static dr_machine_t slots[2];
static unsigned ready[2];
static int valid(int s){return (unsigned)s<2 && ready[s];}
__attribute__((visibility("default"))) int initialize(int s,int unused){
    (void)unused;
    if((unsigned)s>=2)return -1;
    slots[s]=(dr_machine_t){0};
    dr_init(&slots[s],44100.0f);
    ready[s]=1;return N;
}
__attribute__((visibility("default"))) int minimum(int i,int unused){
    (void)unused;return (unsigned)i<N?0:-1;
}
__attribute__((visibility("default"))) int maximum(int i,int unused){
    (void)unused;return (unsigned)i<N?(i==24?2:1000):-1;
}
__attribute__((visibility("default"))) int inspect(int s,int i){
    if(!valid(s)||(unsigned)i>=N)return -1;
    const dr_machine_t *d=&slots[s];
    if(i==24)return d->kit;
    float f=i==25?d->acc_amt:i%3==0?d->p[i/3].level:i%3==1?d->p[i/3].tune:d->p[i/3].decay;
    return (int)(f*1000.0f+0.5f);
}
__attribute__((visibility("default"))) int assign(int key,int v){
    unsigned s=(uint32_t)key>>16,i=(uint32_t)key&65535u;
    if(!valid(s)||i>=N||v<0||v>maximum(i,0))return -1;
    if(i==24)dr_kit(&slots[s],v);
    else if(i==25)dr_accamt(&slots[s],v/1000.0f);
    else dr_set(&slots[s],i/3,i%3,v/1000.0f);
    return inspect(s,i);
}
__attribute__((visibility("default"))) int digest(int s,int unused){
    (void)unused;if(!valid(s))return -1;
    uint32_t h=2166136261u;
    for(int i=0;i<N;i++)h=(h^(uint32_t)inspect(s,i))*16777619u;
    return (int)(h&0x7fffffffu);
}
