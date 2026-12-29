/* Production controls of the real, pinned provider sources. No render. */
#include "track_bridge.h"
#include <assert.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
void __wrap_bass_float(void *c,float *o,unsigned n){(void)c;(void)o;(void)n;abort();}
static int64_t h[4];
static void *foreign(void *p){(void)p;assert(dsp008_music_open(BASS)==OWNER);assert(dsp008_command(h[0],BASS,NOTE_ON,70,100)==OWNER);return NULL;}
int main(void){
 int keys[]={BASS,DRUM,PROPHET_ID,CZ_ID},voices[]={1,6,5,8};
 for(int i=0;i<4;i++){assert(dsp008_open(keys[i])==SEALED);h[i]=dsp008_music_open(keys[i]);assert(h[i]>0);}
 assert(dsp008_music_open(BASS)==BUSY);assert(dsp008_qa_open(BASS)==BUSY);
 pthread_t t;assert(!pthread_create(&t,NULL,foreign,NULL));assert(!pthread_join(t,NULL));
 for(int i=0;i<4;i++){
   for(int n=0;n<voices[i];n++)assert(dsp008_command(h[i],keys[i],NOTE_ON,48+n,127)==OK);
   assert(dsp008_command(h[i],keys[i],NOTE_ON,70,64)==BUSY);
   assert(dsp008_command(h[i],keys[i],NOTE_ON,48,64)==BAD);
   for(int n=0;n<voices[i];n++)assert(dsp008_command(h[i],keys[i],NOTE_OFF,48+n,0)==OK);
   assert(dsp008_command(h[i],keys[i],NOTE_OFF,48,0)==BAD);
   assert(dsp008_command(h[i],keys[i],RELEASE,0,0)==OK);
   assert(dsp008_command(h[i],keys[i],CLOSE,0,0)==OK);
   assert(dsp008_command(h[i],keys[i],NOTE_ON,48,127)==CLOSED);
   printf("PASS real provider key=%d capacity=%d, MIDI velocity 127, quota, release and stale handle\n",keys[i],voices[i]);
 }
 int64_t qa=dsp008_qa_open(BASS);assert(qa>0);assert(dsp008_music_open(DRUM)==BUSY);assert(dsp008_command(qa,BASS,NOTE_ON,48,91)==BAD);assert(dsp008_command(qa,BASS,CLOSE,0,0)==OK);
 int64_t again=dsp008_music_open(BASS);assert(again>0&&again!=h[0]);assert(dsp008_command(again,BASS,CLOSE,0,0)==OK);
 puts("PASS 4 concurrent contexts same owner; fifth rejected; foreign thread rejected; QA isolation preserved; reopen. No native render.");
}
