/* Scalar boundary vectors only. No original render function is linked, no PCM is retained. */
#include "track_bridge.h"
#include <assert.h>
#include <math.h>
#include <stdio.h>
#include <string.h>
static float raw;
static int calls;
static int init(void *mem,size_t bytes,unsigned p){(void)mem;(void)bytes;return p?BAD:OK;}
static int set(void *m,unsigned i,int v){(void)m;(void)i;(void)v;return OK;}
static int on(void *m,unsigned i,unsigned v){(void)m;(void)i;(void)v;return OK;}
static int off(void *m,unsigned i){(void)m;(void)i;return OK;}
static int close(void *m){(void)m;return OK;}
#define API(name,id) const lab_controls *name(void){static const lab_controls a={1,id,1,16,8,init,set,on,off,close,close};return &a;}
API(bass_controls,BASS) API(sq_slds_f04,DRUM) API(sq_melp5_f04,PROPHET_ID) API(sq_melcz_f04,CZ_ID)
void bass_float(void *m,float *v,unsigned n){(void)m;++calls;memset(v,0,n*sizeof(float));v[0]=raw;}
void sloop_i32(void *m,int32_t *v){(void)m;++calls;memset(v,0,32*sizeof(int32_t));v[0]=(int32_t)raw;}
void prophet_i32(void *m,int32_t *v){sloop_i32(m,v);}
void cz_i32(void *m,int32_t *v){sloop_i32(m,v);}
int main(void){
 const int keys[]={BASS,DRUM,PROPHET_ID,CZ_ID};
 const float nominal[]={1,32768,48000,96000};
 float out[FRAMES+1];int failed=0;
 for(int k=0;k<4;k++){
   int64_t h=dsp008_qa_open(keys[k]);assert(h>0);
   assert(dsp008_command(h,keys[k],NOTE_ON,60,64)==OK);
   raw=nominal[k]/4; memset(out,0,sizeof out);
   assert(dsp008_render(h,keys[k],out,sizeof out,FRAMES)==OK);
   printf("key=%d raw=%.5f bridge=%.9f raw_peak=%.5f expected=.25\n",keys[k],raw,out[0],out[FRAMES]);
   if(fabsf(out[0]-.25f)>1e-6f||out[FRAMES]!=raw)failed++;
   assert(dsp008_command(h,keys[k],NOTE_OFF,60,0)==OK);
   assert(dsp008_command(h,keys[k],CLOSE,0,0)==OK);
 }
 if(failed){printf("FAIL %d/4 normalization and measured raw peak\n",failed);return 1;}
 for(int k=0;k<4;k++){
   int64_t h=dsp008_qa_open(keys[k]);assert(h>0);
   int before=calls;assert(dsp008_render(h,keys[k],out,4*FRAMES,FRAMES)==BAD&&calls==before);
   raw=-nominal[k]*4;assert(dsp008_render(h,keys[k],out,sizeof out,FRAMES)==OK&&out[0]==-4&&out[FRAMES]==-raw);
   raw=nominal[k]*4+1;assert(dsp008_render(h,keys[k],out,sizeof out,FRAMES)==FAULT);
   for(int i=0;i<FRAMES+1;i++)assert(out[i]==0);
   assert(dsp008_command(h,keys[k],CLOSE,0,0)==OK);
 }
 int64_t h=dsp008_qa_open(BASS);assert(h>0);
 raw=NAN;assert(dsp008_render(h,BASS,out,sizeof out,FRAMES)==FAULT);
 for(int i=0;i<FRAMES+1;i++)assert(out[i]==0);
 assert(dsp008_command(h,BASS,CLOSE,0,0)==OK);
 assert(dsp008_admitted()==0&&dsp008_open(BASS)==SEALED);
 puts("PASS 4/4 scale, 4/4 signed boundary, 4/4 overscale zero/fault, geometry, NaN, recovery, sealed");
 return 0;
}
