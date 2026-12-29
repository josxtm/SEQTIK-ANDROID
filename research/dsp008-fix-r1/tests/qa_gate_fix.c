/* Control-only fake providers: no audio synthesis. */
#include "track_bridge.h"
#include <assert.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
static int initialized, released, closed, notes, rendered;
static int init(void *p,size_t n,unsigned preset){assert(n==16&&preset==0);memset(p,0,n);initialized++;return OK;}
static int set(void *p,unsigned k,int v){(void)p;return k<12&&v>=-384&&v<=384?OK:BAD;}
static int on(void *p,unsigned k,unsigned v){(void)p;(void)k;(void)v;if(k==63)return BAD;notes++;return OK;}
static int off(void *p,unsigned k){(void)p;(void)k;notes--;return OK;}
static int release(void *p){(void)p;released++;notes=0;return OK;}
static int close(void *p){(void)p;closed++;return OK;}
#define API(name, id) const lab_controls *name(void){static const lab_controls a={1,id,1,16,8,init,set,on,off,release,close};return &a;}
API(bass_controls,BASS) API(sq_slds_f04,DRUM) API(sq_melp5_f04,PROPHET_ID) API(sq_melcz_f04,CZ_ID)
void bass_float(void *p,float *o,unsigned n){(void)p;rendered++;(void)o;(void)n;abort();}
void sloop_i32(void *p,int32_t *o){(void)p;rendered++;(void)o;abort();}
void prophet_i32(void *p,int32_t *o){sloop_i32(p,o);}
void cz_i32(void *p,int32_t *o){sloop_i32(p,o);}
#ifndef FAKE_JNI
static int64_t h;
static void *foreign(void *p){(void)p;assert(dsp008_qa_open(DRUM)==OWNER);assert(dsp008_command(h,BASS,NOTE_ON,60,64)==OWNER);return NULL;}
int main(void){
 float buffer[FRAMES+1]; memset(buffer,1,sizeof buffer);
 assert(dsp008_admitted()==0);assert(dsp008_open(BASS)==SEALED);assert(initialized==0);
 assert(dsp008_render(1,BASS,buffer,sizeof buffer,FRAMES)!=OK&&rendered==0);for(int i=0;i<FRAMES+1;i++)assert(buffer[i]==0);
 assert(dsp008_qa_open(99)==BAD);h=dsp008_qa_open(BASS);assert(h>0&&initialized==1);
 assert(dsp008_qa_open(DRUM)==BUSY);assert(dsp008_open(BASS)==SEALED);
 pthread_t t;assert(!pthread_create(&t,NULL,foreign,NULL));assert(!pthread_join(t,NULL));
 assert(dsp008_command(h,DRUM,NOTE_ON,60,64)==CLOSED);
 assert(dsp008_command(h,BASS,SET_E,0,64)==OK);
 assert(dsp008_command(h,BASS,NOTE_ON,60,91)==BAD);
 assert(dsp008_command(h,BASS,NOTE_ON,60,64)==OK);
 assert(dsp008_command(h,BASS,NOTE_ON,61,64)==BUSY);
 assert(dsp008_command(h,BASS,NOTE_OFF,60,0)==OK&&notes==0);
 assert(dsp008_command(h,BASS,RELEASE,0,0)==OK);
 assert(dsp008_command(h,BASS,CLOSE,0,0)==OK);assert(closed==1&&released>=1&&notes==0);
 assert(dsp008_command(h,BASS,NOTE_ON,60,64)==CLOSED);
 for(int k=PROPHET_ID;k<=DRUM;k++){int64_t j=dsp008_qa_open(k);assert(j>0&&j!=h);assert(dsp008_command(j,k,CLOSE,0,0)==OK);}
 assert(dsp008_open(DRUM)==SEALED&&initialized==4&&closed==4&&rendered==0);
 int64_t timeout=dsp008_qa_open(BASS);assert(timeout>0);
 assert(dsp008_command(timeout,BASS,NOTE_ON,60,64)==OK);
 struct timespec delay={8,100000000};assert(!nanosleep(&delay,NULL));
 assert(dsp008_command(timeout,BASS,SET_E,0,64)==FAULT);
 assert(dsp008_command(timeout,BASS,NOTE_OFF,60,0)==OK);
 assert(dsp008_command(timeout,BASS,RELEASE,0,0)==OK);
 assert(dsp008_command(timeout,BASS,CLOSE,0,0)==OK);
 puts("PASS native wall deadline and cleanup after expiry");
 puts("PASS native control gate: SEALED, wrong provider, exclusivity, foreign thread, bounded note/velocity, cleanup, stale handle, 4 providers; render callbacks NOT EXECUTED.");
}

#endif
