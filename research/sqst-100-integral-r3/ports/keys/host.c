/* SPDX-License-Identifier: GPL-3.0-only */
/* Original KEYS DSP headers and presets, Joakim Eriksson, Plaits MIT.
 * Single voice, preallocated state per handle. Native KEYS rate 44117.647 Hz;
 * R3 adds original single-part soundboard/limiter and exact rate adapter. No acoustic equivalence is claimed. */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include "keys_dsp.h"
#include "presets.h"
#include "../rate_cursor.h"
#define LIM_T 26000.0f
static const float SB_F[3]={95.0f,240.0f,720.0f},SB_Q[3]={1.6f,1.8f,1.4f},SB_G[3]={0.9f,0.7f,0.45f};
typedef struct KeysHost {pthread_t owner;int preset,active,gate,note;kd_par_t par;float gain,pk;km_svf_t sb[3];km_dc_t dc;float sb_lvl,sh_x,sh_y,out_now,lim_env;RateCursor rate;int primed;float a,b;float dry[132],piano[132],raw[132];float delay[2][KD_LEN];union{kd_clav_t c;kd_ep_t e;kd_piano_t p;} voice;} KeysHost;
static void reset_host(KeysHost *h){memset(h->sb,0,sizeof h->sb);memset(&h->dc,0,sizeof h->dc);for(unsigned i=0;i<3;i++)km_svf_set(&h->sb[i],SB_F[i]/KD_SR,SB_Q[i]);km_dc_init(&h->dc,1.0f-20.0f/KD_SR);h->sb_lvl=h->sh_x=h->sh_y=h->out_now=h->lim_env=0;h->rate.phase=0;h->primed=0;h->a=h->b=0;}
static int owns(KeysHost *h){return h&&pthread_equal(h->owner,pthread_self());}
int keys_host_preset(KeysHost *h,unsigned index){
 if(!owns(h)||index>=sizeof PRESETS/sizeof PRESETS[0]||h->active)return -1;
 const preset_t *p=&PRESETS[index];h->preset=(int)index;h->par.tone=p->k[0]*(1.0f/127.0f);h->par.decay=p->k[1]*(1.0f/127.0f);h->par.pick=p->k[2]*(1.0f/127.0f);float v=p->k[3]*(1.0f/96.0f);h->par.vol=v*v;memcpy(h->par.x,p->x,sizeof h->par.x);h->gain=p->gain;return 0;
}
KeysHost *keys_host_create(void){KeysHost *h=calloc(1,sizeof *h);if(h){h->owner=pthread_self();keys_host_preset(h,0);reset_host(h);}return h;}
int keys_host_note(KeysHost *h,int pitch,int velocity){
 if(!owns(h)||pitch<1||pitch>127||velocity<0||velocity>127)return -1;
 if(!velocity){if(h->active&&h->note==pitch)h->gate=0;return 0;}
 if(h->active&&h->gate&&h->note!=pitch)return -1; /* no voice stealing or hidden polyphony */
 int fresh=!h->active||h->note!=pitch;float vn=velocity*(1.0f/127.0f),f0=440.0f*kd_exp2((pitch-69)*(1.0f/12.0f));
 h->note=pitch;h->gate=1;h->active=1;h->pk=1.0f;
 switch(PRESETS[h->preset].fam){
 case FAM_CLAV:h->voice.c.s.d=h->delay[0];kd_clav_on(&h->voice.c,f0,vn,(float)pitch,&h->par,fresh);break;
 case FAM_EP:kd_ep_on(&h->voice.e,f0,vn,&h->par,fresh);break;
 default:h->voice.p.s[0].d=h->delay[0];h->voice.p.s[1].d=h->delay[1];kd_piano_on(&h->voice.p,f0,vn,(float)pitch,&h->par,fresh);break;}
 return 0;
}
int keys_host_release(KeysHost *h){if(!owns(h))return -1;h->gate=0;return 0;}
int keys_host_cut(KeysHost *h){if(!owns(h))return -1;h->gate=h->active=0;memset(&h->voice,0,sizeof h->voice);memset(h->delay,0,sizeof h->delay);h->pk=0;reset_host(h);return 0;}
int keys_host_render(KeysHost *h,float *mono,unsigned frames){if(!owns(h)||!mono||frames<1||frames>128)return -1;memset(mono,0,frames*sizeof *mono);if(!h->active)return 0;switch(PRESETS[h->preset].fam){case FAM_CLAV:kd_clav_run(&h->voice.c,h->gate,h->gain,mono,frames);break;case FAM_EP:kd_ep_run(&h->voice.e,h->gate,h->gain,mono,frames);break;default:kd_piano_run(&h->voice.p,h->gate,h->gain,mono,frames);break;}return 0;}
int keys_host_destroy(KeysHost *h){if(!owns(h))return -1;free(h);return 0;}
size_t keys_host_size(void){return sizeof(KeysHost);}
float keys_host_rate(void){return KD_SR;}

/* Original keys_module.c part_block processing ported to the isolated one-voice
 * host. Original constants/ordering; no worker, no panel, no extra voices.
 * Native chunks <=132, not an assertion of blockwise equivalence to BLK256. */
static void keys_native_host(KeysHost*h,unsigned n){
 memset(h->dry,0,n*sizeof(float));memset(h->piano,0,n*sizeof(float));
 if(h->active&&h->pk<2e-5f)h->active=0;
 if(h->active)switch(PRESETS[h->preset].fam){
 case FAM_CLAV:h->pk=kd_clav_run(&h->voice.c,h->gate,h->gain,h->dry,n);break;
 case FAM_EP:h->pk=kd_ep_run(&h->voice.e,h->gate,h->gain,h->dry,n);break;
 default:h->pk=kd_piano_run(&h->voice.p,h->gate,h->gain,h->piano,n);break;}
 float pk=0.0f;for(unsigned i=0;i<n;i++){float x=h->piano[i];float a=x<0?-x:x;if(a>pk)pk=a;}
 if(pk>1e-5f||h->sb_lvl>1e-5f)for(unsigned i=0;i<n;i++){
  float x=h->piano[i],y=x-0.97f*h->sh_x+0.75f*h->sh_y,lp,bp;h->sh_x=x;h->sh_y=y;x=y;
  for(unsigned k=0;k<3;k++){km_svf_lp_bp(&h->sb[k],x,&lp,&bp);y+=SB_G[k]*bp;}h->dry[i]+=y;
 }
 h->sb_lvl=pk;float to=h->par.vol*12000.0f,step=(to-h->out_now)/(float)n;
 for(unsigned i=0;i<n;i++){h->out_now+=step;h->dry[i]=km_dc(&h->dc,h->dry[i])*h->out_now;}h->out_now=to;
 for(unsigned i=0;i<n;i++){float x=h->dry[i],a=x<0?-x:x;
  if(a>h->lim_env)h->lim_env+=(a-h->lim_env)*0.25f;else if(h->lim_env>LIM_T)h->lim_env-=(h->lim_env-LIM_T)*(1.0f/4096.0f)+1.0f;
  if(h->lim_env>LIM_T)a*=LIM_T/h->lim_env;
  if(a>24576.0f){float d=a-24576.0f;a=24576.0f+d*8190.0f/(d+8190.0f);}
  int32_t q=(int32_t)a;h->raw[i]=(x<0?-q:q)*(1.0f/32768.0f);
 }
}
/* 44100 output without retuning the original DSP. Interpolation retains one
 * source lookahead; at event boundaries at most two prior-source samples
 * remain queued. This delay and aliasing require tablet measurement. */
int keys_host_render_44100(KeysHost*h,float*mono,unsigned frames){
 if(!owns(h)||!mono||frames<1||frames>128)return -1;
 RateCursor temp=h->rate;unsigned need=h->primed?0:2;
 for(unsigned i=0;i<frames;i++)need+=rate_next(&temp);
 if(need>132)return -1;keys_native_host(h,need);unsigned pos=0;
 if(!h->primed){h->a=h->raw[pos++];h->b=h->raw[pos++];h->primed=1;}
 for(unsigned i=0;i<frames;i++){float t=h->rate.phase*(1.0f/2499.0f);mono[i]=h->a+(h->b-h->a)*t;unsigned advance=rate_next(&h->rate);while(advance--){h->a=h->b;h->b=h->raw[pos++];}}
 return pos==need?0:-1;
}
unsigned keys_host_rate_out(KeysHost*h){return owns(h)?44100u:0u;}
int keys_host_state(KeysHost*h,unsigned*preset,unsigned*phase){if(!owns(h)||!preset||!phase)return -1;*preset=h->preset;*phase=h->rate.phase;return 0;}
