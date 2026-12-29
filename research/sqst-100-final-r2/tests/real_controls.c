/* Real upstream control paths only. Rendering is fatal if accidentally invoked. */
#include "track_bridge.h"
#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
void __wrap_bass_float(void *c,float *o,unsigned n){(void)c;(void)o;(void)n;abort();}
int main(void){
 static const int keys[]={BASS,DRUM,PROPHET_ID,CZ_ID},sizes[]={12,3,8,0};
 static const int low[][12]={{0,0,0,0,0,0,0,0,0,0,0,0},{-384,0,0},{-63,-63,-24,-24,-63,-63,-63,-63},{0}};
 static const int high[][12]={{127,127,127,127,127,1,127,127,127,2,127,127},{384,7,255},{63,63,24,24,63,63,63,63},{0}};
 int count=0;
 for(unsigned i=0;i<4;i++){
  int k=keys[i];assert(dsp008_open(k)==SEALED);int64_t h=dsp008_qa_open(k);assert(h>0);
  assert(dsp008_qa_open(k)==BUSY);
  for(int j=0;j<sizes[i];j++){
   assert(dsp008_command(h,k,SET_E,j,low[i][j])==OK);
   assert(dsp008_command(h,k,SET_E,j,high[i][j])==OK);
   assert(dsp008_command(h,k,SET_E,j,low[i][j]-1)!=OK);
   assert(dsp008_command(h,k,SET_E,j,high[i][j]+1)!=OK);count+=4;
  }
  assert(dsp008_command(h,k,SET_E,sizes[i],0)!=OK);count++;
  assert(dsp008_command(h,k,NOTE_ON,48,64)==OK);
  assert(dsp008_command(h,k,NOTE_OFF,48,0)==OK);
  assert(dsp008_command(h,k,RELEASE,0,0)==OK);
  assert(dsp008_command(h,k,CLOSE,0,0)==OK);
  assert(dsp008_open(k)==SEALED);
  printf("PASS provider %d (%d parameters), init, bounds, note on/off, release/close; no render\n",k,sizes[i]);
 }
 printf("PASS %d parameter boundary checks, four real source controls\n",count);
}
