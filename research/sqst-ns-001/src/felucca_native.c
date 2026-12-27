/* SPDX-License-Identifier: GPL-3.0-only
 * Prototype around the unchanged v1.8.4 host. Single translation unit by upstream design.
 * PRIVATE tablet-only runtime admission remains a prerequisite. Compile-only in laboratory.
 */
#include "native_contract.h"
#include "web/emu/felucca_web.c"
#include <stddef.h>
_Static_assert(NPART==NS_PARTS,"part count drift");
_Static_assert(FS==NS_SAMPLE_RATE && CTL==NS_CONTROL_FRAMES,"rate/block drift");
#ifdef NS_DECLARATIONS_ONLY
/* Intentionally undefined. No runnable build can link the placeholder. */
extern int ns_compile_only_never_link(void);
#endif
static unsigned ns_state; /* 0 unbooted, 1 active, 2 terminal */
static uint8_t ns_held[NS_PARTS][128];
static unsigned ns_chosen[NS_PARTS];
static unsigned ns_expected_e[NS_PARTS], ns_expected_p[NS_PARTS];
static int valid_part(unsigned p){return p<NPART && p<NS_PARTS;}
static unsigned held_count(unsigned p){unsigned n=0;for(unsigned k=0;k<128;k++)n+=ns_held[p][k]!=0;return n;}
static int valid_engine(unsigned e,unsigned p){
 return e<NENGINES && e!=ENGI_DIGITAL && e!=ENGI_ADPCM &&
   p<ENGINES[e]->npresets && !(e==4 && p==1);
}
int ns_boot(void){
 if(ns_state)return NS_CLOSED;
 #ifdef NS_DECLARATIONS_ONLY
 if(ns_compile_only_never_link()!=1)return NS_UNSUPPORTED;
 #endif
 web_nor_erase();web_boot();ns_state=1;return NS_OK;
}
int ns_select(unsigned part,unsigned e,unsigned p){
 if(ns_state!=1)return NS_CLOSED;
 if(!valid_part(part)||!valid_engine(e,p))return NS_BAD;
 /* Missing resources must never silently become upstream NO SAMPLE sine fallback. */
 if(e==4||e==8||e==13)return NS_UNSUPPORTED;
 if(web_boot_ms || song.playing || held_count(part))return NS_BUSY;
 /* Firmware uses one async renderer; state change must settle before notes. */
 for(unsigned k=0;k<NVOICE;k++)if(trk[part].v[k].active)return NS_BUSY;
 set_engine_of(&trk[part],e);apply_preset_to(&trk[part],p);
 ns_expected_e[part]=e;ns_expected_p[part]=p;ns_chosen[part]=1;return NS_OK;
}
int ns_ready(unsigned part){
 if(ns_state!=1)return NS_CLOSED;
 if(!valid_part(part))return NS_BAD;
 if(!ns_chosen[part]||web_boot_ms||trk[part].engine!=ns_expected_e[part]||
    trk[part].eng_req!=ns_expected_e[part]||trk[part].xf_on||trk[part].preset!=ns_expected_p[part])
   return NS_NOT_READY;
 return NS_OK;
}
int ns_set_e(unsigned part,unsigned index,int value){
 int r=ns_ready(part);if(r!=NS_OK)return r;
 if(index>=8)return NS_BAD;
 /* Scope limited to E0..E7. FM6 patch and advanced setters require their own verified API.
    Do not bypass linked SLOT/load semantics. */
 unsigned e=trk[part].engine;
 if(e!=0 && e!=2 && e!=3 && e!=6 && e!=7 && e!=11)return NS_UNSUPPORTED;
 const param_desc_t *d=track_desc(&trk[part],P_E0+index);
 if(!d||value<d->min||value>d->max||param_fit(d,value)!=value||enum_orig(d,value)!=value)return NS_BAD;
 if(held_count(part))return NS_BUSY;
 for(unsigned k=0;k<NVOICE;k++)if(trk[part].v[k].active)return NS_BUSY;
 /* Same direct idle edit as ui_input.c edit_param, limited to six MIT engines.
    No motion recording/learn; no FM6 SLOT or sample-resource changes. */
 trk[part].p[P_E0+index]=(int16_t)value;
 return NS_OK;
}
int ns_note_on(unsigned part,unsigned note,unsigned vel){
 int r=ns_ready(part);if(r!=NS_OK)return r;
 if(note<1||note>=128||vel<1||vel>127)return NS_BAD;
 if(song.playing || trk[part].p[P_MUTE] || held_count(part)>=NVOICE)return NS_BUSY;
 if(ns_held[part][note])return NS_BUSY; /* overlap same pitch not represented */
 trk_note_on(&trk[part],note,vel);ns_held[part][note]=1;return NS_OK;
}
int ns_note_off(unsigned part,unsigned note){
 if(ns_state!=1)return NS_CLOSED;
 if(!valid_part(part)||note<1||note>=128||!ns_held[part][note])return NS_BAD;
 trk_note_off(&trk[part],note);ns_held[part][note]=0;return NS_OK;
}
int ns_render(unsigned n,float*out,unsigned cap){
 #ifdef NS_DECLARATIONS_ONLY
 if(ns_compile_only_never_link()!=1)return NS_UNSUPPORTED;
 #endif
 if(ns_state!=1)return NS_CLOSED;
 if(n<1||n>NS_MAX_FRAMES||!out||cap<n*2u)return NS_BAD;
 web_render(n);
 const float *l=web_out_l(),*r=web_out_r();
 for(unsigned i=0;i<n;i++){out[2*i]=l[i];out[2*i+1]=r[i];}
 return NS_OK;
}
int ns_release(void){
 if(ns_state!=1)return NS_CLOSED;
 for(unsigned p=0;p<NS_PARTS;p++){trk_all_off(&trk[p]);memset(ns_held[p],0,sizeof ns_held[p]);}
 return NS_OK;
}
int ns_close(void){if(ns_state!=1)return NS_CLOSED;ns_release();ns_state=2;return NS_OK;}
