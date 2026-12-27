// SPDX-License-Identifier: GPL-3.0-only
// Compile-time tables and admission only. No boot, allocation of voices or DSP.
#include "host.c.gen"
int main(void){
    if(!ns_catalog_ok())return 2;
    if(NENG_SHOWN!=10)return 6;
    for(int k=0;k<10;k++)if(!eng_ok(eng_vis(k))||eng_rank(eng_vis(k))!=k)return 7;
    unsigned allowed=0;
    for(unsigned e=0;e<NENGINES;e++)for(unsigned i=0;i<ENGINES[e]->npresets;i++){
        if(!valid_engine(e,i))continue;
        if(!eng_ok(e))return 3;
        allowed++;
    }
    ns_state=1;
    for(unsigned e=0;e<=14;e++)if(e==1||e==4||e==8||e==13||e==14)
        for(unsigned i=0;i<256;i++)if(valid_engine(e,i)||ns_select(0,e,i)>=0)return 4;
    if(ENG_SAMPLE.render||ENG_GRAIN.render||NENGINES!=13)return 5;
    printf("Catalog names, IDs and E0..E7 OK. Eligible %u. 1280 invalid selections rejected. No boot/render.\n",allowed);
    return allowed!=62;
}
