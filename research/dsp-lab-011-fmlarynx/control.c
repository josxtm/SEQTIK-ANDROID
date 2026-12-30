/* SPDX-License-Identifier: GPL-3.0-only */
/* Single-instance source extraction. No audio or note exports. */
#include "core.inc"
#define API __attribute__((visibility("default")))
enum { N=18 };
static const int low[N]={0,0,500,10,0,0,0,0,0,0,0,0,0,0,0,0,0,0};
static const int high[N]={1000,1000,2000,500,1000,1000,1000,1000,1000,1000,1000,1000,1000,1000,1000,4,1000,1000};
static const int defaults[N]={500,500,1000,80,0,1000,0,0,0,0,500,0,1000,1000,0,2,400,0};
static int32_t *field(int i){
    switch(i){
    case 0:return &par.x;case 1:return &par.y;case 2:return &par.size;case 3:return &par.resx10;
    case 4:return &par.voice;case 5:return &par.cutoff;case 6:return &par.lfoXRate;case 7:return &par.lfoXDepth;
    case 8:return &par.lfoYRate;case 9:return &par.lfoYDepth;case 10:return &par.decay;case 11:return &par.envmod;
    case 12:return &par.accent;case 13:return &par.ampdec;case 14:return &par.drive;case 15:return &par.dlydiv;
    case 16:return &par.dlyfb;case 17:return &par.dlymix;default:return 0;
    }
}
static int ready;
API int initialize(int slot,int unused){(void)unused;if(slot!=0)return -1;for(int i=0;i<N;i++)*field(i)=defaults[i];ready=1;return N;}
API int minimum(int i,int unused){(void)unused;return (unsigned)i<N?low[i]:-1;}
API int maximum(int i,int unused){(void)unused;return (unsigned)i<N?high[i]:-1;}
API int inspect(int slot,int i){return slot==0&&ready&&(unsigned)i<N?*field(i):-1;}
API int assign(int key,int v){if(!ready||(unsigned)key>=N||v<low[key]||v>high[key])return -1;*field(key)=v;return v;}
API int digest(int slot,int unused){(void)unused;if(slot||!ready)return -1;uint32_t h=2166136261u;for(int i=0;i<N;i++)h=(h^(uint32_t)*field(i))*16777619u;return (int)(h&0x7fffffffu);}
/* No calls to app_audio, play, stop or formant_update_coeffs. */
