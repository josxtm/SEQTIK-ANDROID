// SPDX-License-Identifier: GPL-3.0-only
// Compile-time tables and admission only. No boot, allocation of voices or DSP.
#include "host.c.gen"
int main(void){
    if(!ns_catalog_ok())return 2;
    unsigned allowed=0,locked=0;
    for(unsigned e=0;e<NENGINES;e++)for(unsigned i=0;i<ENGINES[e]->npresets;i++){
        if(!valid_engine(e,i))continue;
        if(e==4||e==8||e==13){
            ns_state=1;
            if(ns_select(0,e,i)!=NS_UNSUPPORTED)return 3;
            ns_state=0;locked++;
        }else allowed++;
    }
    printf("Catalog names, IDs and E0..E7 OK. Eligible %u, resource locked %u. No boot/render.\n",allowed,locked);
    return allowed!=62||locked!=9||valid_engine(4,1)||valid_engine(1,0)||valid_engine(14,0);
}
