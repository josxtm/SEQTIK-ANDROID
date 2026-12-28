// SPDX-License-Identifier: GPL-3.0-only
// One R2 host. Same track descriptors and parameter slots as Felucca params.c.
#include "host.c"
static int field(unsigned part,unsigned slot,int value,int write){
    static const unsigned params[]={P_ATK,P_DEC,P_SUS,P_REL,P_DIST,P_CHOR,P_DLY,P_REV};
    if(ns_ready(part)!=NS_OK || slot>=8)return -1;
    track_t *t=&trk[part];
    if(slot<4&&ENGINES[t->engine]->oneshot)return -1;
    unsigned id=params[slot];
    const param_desc_t *d=track_desc(t,id);
    if(!d)return -1;
    if(write){
        if(held_count(part)||value<d->min||value>d->max||param_fit(d,value)!=value)return -1;
        for(unsigned i=0;i<NVOICE;i++)if(t->v[i].active)return -1;
        t->p[id]=(int16_t)value;
    }
    return (d->max<<16)|(d->min<<8)|t->p[id];
}
JNIEXPORT jint JNICALL JNI(control)(JNIEnv *env,jclass owner,jint part,jint slot,jint value){
    return field(part,slot,value,value!=-1);
}
/* R2: owner-thread block boundary only. Exact direct-edit fields used by the
 * original UI. Do not remove the idle guard from the general parameter API. */
static int live_field(unsigned part,unsigned index,int value){
    if(ns_ready(part)!=NS_OK || index>=16 || value<0 || value>127)return -1;
    track_t *t=&trk[part]; unsigned id;
    static const unsigned fx[]={P_ATK,P_DEC,P_SUS,P_REL,P_DIST,P_CHOR,P_DLY,P_REV};
    if(index>=8){
        if(index!=9 && index<12)return -1;
        if(index==9 && ENGINES[t->engine]->oneshot)return -1;
        id=fx[index-8];
    }else{
        unsigned e=t->engine;
        if(!((e==0&&(index==4||index==5))||(e==6&&(index==5||index==6))||
             (e==11&&(index==2||index==3))||(e==10&&index==3)))return -1;
        id=P_E0+index;
    }
    const param_desc_t *d=track_desc(t,id);
    if(!d||d->min!=0||d->max!=127||param_fit(d,value)!=value||enum_orig(d,value)!=value)return -1;
    t->p[id]=(int16_t)value;
    return t->p[id];
}
JNIEXPORT jint JNICALL JNI(liveControl)(JNIEnv *env,jclass owner,jint part,jint index,jint value){
    return live_field(part,index,value);
}
#ifdef GUI_METADATA
int main(void){
    if(!ns_catalog_ok())return 1;
    ns_state=1;
    for(int p=0;p<4;p++){
        ns_chosen[p]=1;
        for(int i=0;i<8;i++){
            int v=30+p+i;
            if(field(p,i,v,1)<0||(field(p,i,0,0)&255)!=v||field(p,i,128,1)>=0)return 2;
        }
    }
    if(trk[1].p[P_DLY]!=37||trk[0].p[P_DEC]!=31||field(4,0,0,1)>=0||field(0,8,1,1)>=0)return 3;
    ns_held[0][60]=1;
    if(field(0,4,50,1)>=0)return 4;
    trk[2].engine=trk[2].eng_req=ns_expected_e[2]=10;
    if(field(2,1,40,1)>=0||field(2,7,40,1)<0)return 5;
    /* Active note and voice remain intact; no boot, rendering or audio. */
    trk[0].v[0].active=1;
    if(live_field(0,4,91)!=91||trk[0].p[P_E4]!=91||!trk[0].v[0].active||!ns_held[0][60])return 6;
    if(live_field(0,14,100)!=100||trk[0].p[P_DLY]!=100||trk[1].p[P_DLY]!=37)return 7;
    if(live_field(0,0,1)>=0||live_field(0,14,128)>=0||live_field(4,14,50)>=0||live_field(2,9,10)>=0)return 8;
    if(live_field(2,3,44)!=44||trk[2].p[P_E3]!=44)return 9;
    puts("PASS active-note live write, no reset, part isolation, rejected unsupported indices/ranges");
    puts("PASS 4 parts x 8 descriptors, readback, range, held guard, part isolation, DRUM oneshot; no boot or render");
}
#endif
