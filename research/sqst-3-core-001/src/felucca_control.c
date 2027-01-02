// SPDX-License-Identifier: GPL-3.0-only
// Research-only host. Uses the pinned generated Felucca translation unit;
// NO audio renderer exported, invoked or persisted. Linux namespace experiment.
#include "host.c.gen"
#include <stdint.h>
#define API __attribute__((visibility("default")))
API int probe_boot(void){return ns_boot();}
API int probe_ready(unsigned part){return ns_ready(part);}
// Fixture explicitly settles ONLY the boot-time gate without advancing any DSP
// clocks. This is not a production lifecycle or a claim about audio readiness.
API int probe_control_fixture(void){
 if(ns_state!=1 || !web_boot_ms || ring_w||ring_r) return NS_BAD;
 web_boot_ms=0;
 for(unsigned p=0;p<NPART;p++){
   ns_chosen[p]=1;ns_expected_e[p]=trk[p].engine;ns_expected_p[p]=trk[p].preset;
 }
 return NS_OK;
}
API int probe_engine(unsigned p){return valid_part(p)?trk[p].engine:-1;}
API int probe_preset(unsigned p){return valid_part(p)?trk[p].preset:-1;}
API int probe_param(unsigned p,unsigned i){return valid_part(p)&&i<8?trk[p].p[P_E0+i]:-32768;}
API int probe_set(unsigned p,unsigned i,int val){return ns_set_e(p,i,val);}
API int probe_on(unsigned p,unsigned n,unsigned v){return ns_note_on(p,n,v);}
API int probe_off(unsigned p,unsigned n){return ns_note_off(p,n);}
API int probe_release(void){return ns_release();}
API int probe_close(void){return ns_close();}
API int probe_held(unsigned p,unsigned n){return valid_part(p)&&n<128?ns_held[p][n]:-1;}
API int probe_gate(unsigned p,unsigned n){
 if(!valid_part(p)||n>=128)return -1;
 int a=0;for(unsigned i=0;i<NVOICE;i++)a+=trk[p].v[i].gate&&trk[p].v[i].note==n;
 return a;
}
API int probe_voices(void){int c=0;for(unsigned p=0;p<NPART;p++)for(unsigned i=0;i<NVOICE;i++)c+=!!trk[p].v[i].active;return c;}
API uintptr_t probe_tracks_addr(void){return (uintptr_t)trk;}
API uintptr_t probe_fx_addr(void){return (uintptr_t)dly_buf;}
API uintptr_t probe_rng_addr(void){return (uintptr_t)&mod_seed;}
API unsigned probe_zero_render(void){return ring_w==0&&ring_r==0&&web_samples_due==0;}
API unsigned probe_parts(void){return NPART;}
API unsigned probe_voice_limit(void){return NVOICE;}
API size_t probe_track_bytes(void){return sizeof(trk);}
API size_t probe_fx_bytes(void){return sizeof(dly_buf)+sizeof(cho_buf)+sizeof(rev_comb);}
