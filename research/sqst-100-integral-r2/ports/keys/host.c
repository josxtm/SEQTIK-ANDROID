/* SPDX-License-Identifier: GPL-3.0-only */
/* Original KEYS DSP headers and presets, Joakim Eriksson, Plaits MIT.
 * Single voice, preallocated state per handle. Native KEYS rate 44117.647 Hz;
 * no resampler or soundboard/limiter from the DOCK host is claimed. */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include "keys_dsp.h"
#include "presets.h"
typedef struct {pthread_t owner;int preset,active,gate,note;kd_par_t par;float gain;float delay[2][KD_LEN];union{kd_clav_t c;kd_ep_t e;kd_piano_t p;} voice;} KeysHost;
static int owns(KeysHost *h){return h&&pthread_equal(h->owner,pthread_self());}
int keys_host_preset(KeysHost *h,unsigned index){
 if(!owns(h)||index>=sizeof PRESETS/sizeof PRESETS[0]||h->active)return -1;
 const preset_t *p=&PRESETS[index];h->preset=(int)index;h->par.tone=p->k[0]*(1.0f/127.0f);h->par.decay=p->k[1]*(1.0f/127.0f);h->par.pick=p->k[2]*(1.0f/127.0f);float v=p->k[3]*(1.0f/96.0f);h->par.vol=v*v;memcpy(h->par.x,p->x,sizeof h->par.x);h->gain=p->gain;return 0;
}
KeysHost *keys_host_create(void){KeysHost *h=calloc(1,sizeof *h);if(h){h->owner=pthread_self();keys_host_preset(h,0);}return h;}
int keys_host_note(KeysHost *h,int pitch,int velocity){
 if(!owns(h)||pitch<1||pitch>127||velocity<0||velocity>127)return -1;
 if(!velocity){if(h->active&&h->note==pitch)h->gate=0;return 0;}
 if(h->active&&h->gate&&h->note!=pitch)return -1; /* no voice stealing or hidden polyphony */
 int fresh=!h->active||h->note!=pitch;float vn=velocity*(1.0f/127.0f),f0=440.0f*kd_exp2((pitch-69)*(1.0f/12.0f));
 h->note=pitch;h->gate=1;h->active=1;
 switch(PRESETS[h->preset].fam){
 case FAM_CLAV:h->voice.c.s.d=h->delay[0];kd_clav_on(&h->voice.c,f0,vn,(float)pitch,&h->par,fresh);break;
 case FAM_EP:kd_ep_on(&h->voice.e,f0,vn,&h->par,fresh);break;
 default:h->voice.p.s[0].d=h->delay[0];h->voice.p.s[1].d=h->delay[1];kd_piano_on(&h->voice.p,f0,vn,(float)pitch,&h->par,fresh);break;}
 return 0;
}
int keys_host_release(KeysHost *h){if(!owns(h))return -1;h->gate=0;return 0;}
int keys_host_cut(KeysHost *h){if(!owns(h))return -1;h->gate=h->active=0;memset(&h->voice,0,sizeof h->voice);memset(h->delay,0,sizeof h->delay);return 0;}
int keys_host_render(KeysHost *h,float *mono,unsigned frames){if(!owns(h)||!mono||frames<1||frames>128)return -1;memset(mono,0,frames*sizeof *mono);if(!h->active)return 0;switch(PRESETS[h->preset].fam){case FAM_CLAV:kd_clav_run(&h->voice.c,h->gate,h->gain,mono,frames);break;case FAM_EP:kd_ep_run(&h->voice.e,h->gate,h->gain,mono,frames);break;default:kd_piano_run(&h->voice.p,h->gate,h->gain,mono,frames);break;}return 0;}
int keys_host_destroy(KeysHost *h){if(!owns(h))return -1;free(h);return 0;}
size_t keys_host_size(void){return sizeof(KeysHost);}
float keys_host_rate(void){return KD_SR;}
