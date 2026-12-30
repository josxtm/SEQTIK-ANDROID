/* SPDX-License-Identifier: GPL-3.0-or-later */
/* Tests control state transitions, no call to dr_render. */
#include <assert.h>
#include <math.h>
#include <stdio.h>
#include <string.h>
#include "drum_voice.h"
int main(void){
    unsigned n=0;
    for(int kit=0;kit<DR_NKITS;kit++)for(int part=0;part<DR_NPARTS;part++)for(int accent=0;accent<2;accent++){
        dr_machine_t a={0},b={0},snapshot;
        dr_init(&a,44100.0f);dr_init(&b,44100.0f);
        memcpy(&snapshot,&b,sizeof b);
        dr_kit(&a,kit);dr_accamt(&a,0.5f);
        dr_trigger(&a,part,accent);
        assert(a.p[part].on==1 && a.p[part].kit==kit);
        assert(isfinite(a.p[part].env_c) && a.p[part].env_c>0 && a.p[part].env_c<=1);
        assert(fabsf(a.p[part].hit_acc-(accent?1.6f:1.0f))<0.00001f);
        for(int p=0;p<DR_NPARTS;p++)if(p!=part)assert(a.p[p].on==0);
        assert(memcmp(&b,&snapshot,sizeof b)==0);
        dr_panic(&a);
        for(int p=0;p<DR_NPARTS;p++)assert(a.p[p].on==0);
        n++;
    }
    for(int kit=0;kit<DR_NKITS;kit++){
        dr_machine_t a={0};dr_init(&a,44100.0f);dr_kit(&a,kit);
        dr_trigger(&a,DR_OHH,0);float old=a.p[DR_OHH].env_c;
        dr_trigger(&a,DR_CHH,0);
        assert(a.p[DR_OHH].on&&a.p[DR_CHH].on&&a.p[DR_OHH].env_c<old);
        n++;
    }
    printf("PASS %u state scenarios; 48 trigger/panic + 3 hat choke; no render\n",n);
}
