// SPDX-License-Identifier: GPL-3.0-only
// One R2 host. Same track descriptors and parameter slots as Felucca params.c.
#include "host.c"
#include <stdlib.h>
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
/* G16: LEVEL and PAN are the original track mixer fields. 100% preserves
 * Felucca's stock track level (TP[P_LEVEL].def). Volume is quantised to its
 * existing 0.5dB table; zero is exactly off. Do not set P_MUTE: the native
 * NoteOn guard rejects P_MUTE, whereas a mix mute must preserve note owners.
 * The existing chorus/delay/reverb buses are shared and keep their tails. */
static int mix_level(int volume,int mute){
    if(volume<0||volume>100)return -1;
    if(mute||volume==0)return 0;
    unsigned base=TP[P_LEVEL].def, target=((unsigned)LEVEL_Q12[base]*volume+50)/100;
    unsigned best=0;
    for(unsigned i=1;i<=base;i++){
        int d=(int)LEVEL_Q12[i]-(int)target;
        int b=(int)LEVEL_Q12[best]-(int)target;
        if(abs(d)<abs(b))best=i;
    }
    return (int)best;
}
static int mix_part_fields(unsigned part,int volume,int pan,int mute){
    if(ns_ready(part)!=NS_OK || pan<-64||pan>63||(mute!=0&&mute!=1))return -1;
    int lvl=mix_level(volume,mute);
    if(lvl<0)return -1;
    trk[part].p[P_LEVEL]=(int16_t)lvl;
    trk[part].p[P_PAN]=(int16_t)pan;
    return lvl;
}
JNIEXPORT jint JNICALL JNI(mixPart)(JNIEnv *env,jclass owner,jint part,jint volume,jint pan,jboolean mute){
    return mix_part_fields(part,volume,pan,mute);
}
/* Raw stock Q15 mono part peak (before pan, master and shared wet sum).
 * Same accumulator as Felucca's original mixer meter; never a reconstructed
 * stem. Reading on the render owner prevents cross-thread races. */
static int part_peak(unsigned part){
    if(ns_ready(part)!=NS_OK)return -1;
    int p=trk[part].peak;trk[part].peak=0;return p<0?0:p;
}
JNIEXPORT jint JNICALL JNI(partPeak)(JNIEnv *env,jclass owner,jint part){
    return part_peak(part);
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
    if(mix_level(100,0)!=TP[P_LEVEL].def||mix_level(0,0)!=0||mix_level(100,1)!=0||
       mix_level(-1,0)>=0||mix_level(101,0)>=0)return 10;
    if(mix_part_fields(0,50,-64,0)<0||trk[0].p[P_PAN]!=-64||trk[0].p[P_MUTE]||!ns_held[0][60])return 11;
    if(mix_part_fields(1,100,63,1)!=0||trk[1].p[P_PAN]!=63||trk[0].p[P_PAN]!=-64)return 12;
    if(mix_part_fields(0,100,0,0)!=TP[P_LEVEL].def||mix_part_fields(0,100,64,0)>=0||mix_part_fields(4,100,0,0)>=0)return 13;
    trk[0].peak=16384;
    if(part_peak(0)!=16384||part_peak(0)!=0||part_peak(4)>=0)return 14;
    puts("PASS G16 Felucca level table, pan, mute ownership, separate part and stock peak readback; no render");
    puts("PASS active-note live write, no reset, part isolation, rejected unsupported indices/ranges");
    puts("PASS 4 parts x 8 descriptors, readback, range, held guard, part isolation, DRUM oneshot; no boot or render");
}
#endif
