/* SPDX-License-Identifier: GPL-3.0-only. No render; guard traps in all kernels. */
#include "track_bridge.h"
#include <assert.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>
static void *wrong(void *p){int64_t h=*(int64_t*)p;assert(dsp008_command(h,BASS,NOTE_ON,60,90)==OWNER);return NULL;}
int main(void){
 int count=0;
 int keys[]={BASS,DRUM,PROPHET_ID,CZ_ID};int64_t h[4];
 for(int i=0;i<4;i++){h[i]=dsp008_open(keys[i]);assert(h[i]>0);count++;}
 assert(dsp008_open(BASS)==BUSY);count++;
 pthread_t t;assert(!pthread_create(&t,NULL,wrong,&h[0]));assert(!pthread_join(t,NULL));count++;
 assert(dsp008_command(h[0],DRUM,NOTE_ON,60,96)==CLOSED);count++;
 for(int i=0;i<4;i++){
   assert(dsp008_command(h[i],keys[i],NOTE_ON,60,96)==OK);
   assert(dsp008_command(h[i],keys[i],NOTE_ON,60,96)==BAD);
   assert(dsp008_command(h[i],keys[i],NOTE_OFF,61,0)==BAD);
   assert(dsp008_command(h[i],keys[i],NOTE_OFF,60,0)==OK);
   assert(dsp008_command(h[i],keys[i],NOTE_OFF,60,0)==BAD);count+=5;
   float dst[128];for(int j=0;j<128;j++)dst[j]=77;
   assert(dsp008_render(h[i],keys[i],dst,sizeof dst,128)==SEALED);
   for(int j=0;j<128;j++){assert(dst[j]==0);}count+=129;
 }
 assert(dsp008_command(h[0],BASS,SET_E,5,2)==BAD);
 assert(dsp008_command(h[0],BASS,SET_E,5,1)==OK);
 assert(dsp008_command(h[1],DRUM,SET_E,0,-384)==OK);
 assert(dsp008_command(h[1],DRUM,SET_E,0,-385)==BAD);
 assert(dsp008_command(h[2],PROPHET_ID,SET_E,2,-24)==OK);
 assert(dsp008_command(h[2],PROPHET_ID,SET_E,2,-25)==BAD);
 assert(dsp008_command(h[3],CZ_ID,SET_E,0,0)==UNSUPPORTED);count+=7;
 for(int i=0;i<4;i++){assert(dsp008_command(h[i],keys[i],RELEASE,0,0)==OK);assert(dsp008_command(h[i],keys[i],CLOSE,0,0)==OK);assert(dsp008_command(h[i],keys[i],NOTE_ON,60,1)==CLOSED);count+=3;}
 int64_t a=dsp008_open(BASS),b=dsp008_open(BASS);assert(a>0&&b>0&&a!=b&&a!=h[0]);count++;
 assert(dsp008_command(a,BASS,NOTE_ON,60,90)==OK);
 assert(dsp008_command(b,BASS,NOTE_ON,60,90)==OK);
 assert(dsp008_command(a,BASS,NOTE_OFF,60,0)==OK);
 assert(dsp008_command(b,BASS,NOTE_OFF,60,0)==OK);
 assert(dsp008_command(a,BASS,CLOSE,0,0)==OK);
 assert(dsp008_command(b,BASS,CLOSE,0,0)==OK);count+=6;
 printf("PASS DSP008 control-only checks=%d; no DSP render called\n",count);
}
