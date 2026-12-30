/* SPDX-License-Identifier: MPL-2.0 */
/* Include adapter in same TU to inspect actual private state in lab only. */
#include <assert.h>
#include <math.h>
#include <stdio.h>
#include <string.h>
#include "control.c"
static int pkt(int note,int vel,int flags){return note|(vel<<7)|(flags<<14);}
int main(void){
    unsigned cases=0;
    for(int model=0;model<KT_N;model++){
        for(int tune=12;tune<=72;tune++){
            assert(initialize(0,0)==48&&initialize(1,0)==48);
            assert(assign(KP_TYPE,model)==model);
            assert(assign(KP_TUNE,tune)==tune);
            slot_t b;
            memcpy(&b,&slots[1],sizeof b);
            assert(hit(0,pkt(36,127,0))==1);
            assert(slots[0].k.note==(float)tune);
            assert(hit(0,pkt(48,64,KH_SLIDE))==1);
            assert(slots[0].k.note==(float)(tune+12));
            assert(slots[0].k.note_from==(float)tune);
            assert(slots[0].k.glide_t==0.0f);
            /* Mark progress in state synthetically; no rendering. */
            slots[0].k.t=0.1f;
            slots[0].k.amp=0.3f;
            slots[0].k.stage=1;
            uint32_t rng=slots[0].k.rng;
            assert(hit(0,pkt(24,127,KH_SLIDE|KH_ACC))==1);
            assert(slots[0].k.note==(float)(tune-12));
            assert(slots[0].k.t==0.1f&&slots[0].k.amp==0.3f&&slots[0].k.stage==1);
            assert(slots[0].k.rng==rng);
            assert(memcmp(&b,&slots[1],sizeof b)==0);
            assert(panic(0,0)==0&&active(0,0)==0);
            assert(inspect(0,KP_TUNE)==tune);
            assert(hit(0,pkt(36,0,0))==-1);
            assert(active(0,0)==0);
            cases++;
        }
    }
    printf("PASS %u tune/model/slide state scenarios; no render\n",cases);
}
