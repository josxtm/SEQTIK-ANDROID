// SPDX-License-Identifier: GPL-3.0-only
// Research control API (F04/F06), not APK permit bypass. Never call render.
#include "bench.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
static unsigned checks;
#define C(x) do{if(!(x)){fprintf(stderr,"FAIL line %d %s\n",__LINE__,#x);exit(1);}checks++;}while(0)
typedef struct {const lab_controls*api; void*state; unsigned note;int result;} T;
static void *job(void*a){T*t=a;t->result=t->api->note_on(t->state,t->note,90);return NULL;}
int main(void){
 const lab_controls* apis[]={bass_controls(),sq_slds_f04(),sq_melp5_f04(),sq_melcz_f04()};
 for(unsigned k=0;k<4;k++){
  const lab_controls*a=apis[k];C(a&&a->version==1&&a->bytes<=65536);
  void *p=calloc(1,a->bytes),*q=calloc(1,a->bytes);unsigned char *snap=malloc(a->bytes);C(p&&q&&snap);
  C(a->init(p,a->bytes,0)==OK&&a->init(q,a->bytes,0)==OK);
  memcpy(snap,q,a->bytes);C(a->init(p,a->bytes-1,0)!=OK);C(!memcmp(q,snap,a->bytes));
  int set=a->set_e(p,0,k==0?1:k==1?10:5);C(set==OK||set==UNSUPPORTED);
  C(!memcmp(q,snap,a->bytes));
  T x={a,p,36,-99}, y={a,q,38,-99};pthread_t t,u;
  C(pthread_create(&t,NULL,job,&x)==0);C(pthread_create(&u,NULL,job,&y)==0);
  C(pthread_join(t,NULL)==0);C(pthread_join(u,NULL)==0);C(x.result==OK&&y.result==OK);
  memcpy(snap,q,a->bytes);C(a->note_off(p,38)!=OK);C(a->note_off(p,36)==OK);C(!memcmp(q,snap,a->bytes));
  C(a->note_on(p,40,90)==OK);C(a->release(p)==OK);C(!memcmp(q,snap,a->bytes));C(a->close(p)==OK);C(!memcmp(q,snap,a->bytes));
  C(a->note_off(q,38)==OK);C(a->release(q)==OK);C(a->close(q)==OK);
  printf("key=%u context_bytes=%u alignment=%u voice_limit=%u same_provider_isolation=PASS\n",a->key,a->bytes,a->alignment,a->voices);
  free(p);free(q);free(snap);
 }
 printf("PASS %u real provider controls; no render\n",checks);
}
