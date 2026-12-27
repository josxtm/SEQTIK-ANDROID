// SPDX-License-Identifier: GPL-3.0-only
// Static factory data only, same send encoding as ui.c apply_preset_to.
#include "host.c.gen"
int main(void){
    if(!ns_catalog_ok())return 1;
    unsigned count=0;
    puts("package org.mwave.seqtik.soundlab; final class Factory { static final int[][] values=new int[3328][];static{");
    const unsigned def[]={0,24,28,36};
    for(unsigned e=0;e<NENGINES;e++)if(eng_ok(e))
        for(unsigned j=0;j<ENGINES[e]->npresets;j++){
            const preset_t *p=&ENGINES[e]->presets[j];
            printf("values[%u]=new int[]{",256*e+j);
            for(int i=0;i<8;i++)printf("%d,",p->e[i]);
            for(int i=0;i<4;i++)printf("%u,",p->env[i]);
            for(int i=0;i<4;i++)printf("%u,",p->fx[i]?p->fx[i]-1:def[i]);
            puts("};");count++;
        }
    puts("}}");
    return count!=62;
}
