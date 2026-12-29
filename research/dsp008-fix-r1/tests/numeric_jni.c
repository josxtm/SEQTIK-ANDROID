/* Fake provider emits exactly one sentinel value per block, NOT an instrument.
 * JNI/ABI numerical geometry test only. No engine kernels or output devices. */
#include "track_bridge.h"
#include <string.h>
static int init(void *mem,size_t bytes,unsigned p){memset(mem,0,bytes);return p?BAD:OK;}
static int set(void *m,unsigned i,int v){(void)m;(void)i;(void)v;return OK;}
static int on(void *m,unsigned i,unsigned v){(void)m;(void)i;(void)v;return OK;}
static int off(void *m,unsigned i){(void)m;(void)i;return OK;}
static int close(void *m){(void)m;return OK;}
#define API(name,id) const lab_controls *name(void){static const lab_controls a={1,id,1,16,8,init,set,on,off,close,close};return &a;}
API(bass_controls,BASS) API(sq_slds_f04,DRUM) API(sq_melp5_f04,PROPHET_ID) API(sq_melcz_f04,CZ_ID)
void bass_float(void *m,float *v,unsigned n){(void)m;memset(v,0,n*sizeof(float));v[0]=.25f;}
static void sentinel(void *m,int32_t *v,int32_t x){(void)m;memset(v,0,32*sizeof(int32_t));v[0]=x;}
void sloop_i32(void *m,int32_t *v){sentinel(m,v,8192);}
void prophet_i32(void *m,int32_t *v){sentinel(m,v,12000);}
void cz_i32(void *m,int32_t *v){sentinel(m,v,24000);}
