// SPDX-License-Identifier: GPL-3.0-only
#define C2_HOST_DIAGNOSTIC
#include "../src/context_abi.h"
#include <stdio.h>
#include <stdlib.h>
#include <pthread.h>
#include <stdatomic.h>
#include <unistd.h>
#include <string.h>
#include <time.h>
// Real single original source reference, linked separately; no dlmopen.
extern int probe_boot(void),probe_control_fixture(void),probe_ready(unsigned),probe_engine(unsigned),probe_preset(unsigned),probe_set(unsigned,unsigned,int),probe_on(unsigned,unsigned,unsigned),probe_off(unsigned,unsigned),probe_release(void),probe_close(void);
extern void c2_reference_info(c2_info*);
extern void c2_reference_fx(int16_t);
extern uint32_t c2_reference_rng(void);
extern int c2_reference_config(unsigned,unsigned,unsigned);
static unsigned checks;
#define CHECK(x) do{if(!(x)){fprintf(stderr,"FAIL line %d: %s\n",__LINE__,#x);exit(1);}checks++;}while(0)
static c2_info info(c2_handle h){c2_info s;CHECK(c2_inspect(h,&s)==0);CHECK(s.zero_render==1&&s.rebased==3&&s.parts==4&&s.voice_limit==8);return s;}
static void same(c2_handle h){
 c2_info a=info(h), b;c2_reference_info(&b);
 if(a.controls!=b.controls){fprintf(stderr,"state fingerprint mismatch %016llx vs %016llx; voices %u/%u held %u/%u rng %u/%u mod_rng %u/%u\n",(unsigned long long)a.controls,(unsigned long long)b.controls,a.voices,b.voices,a.held,b.held,a.rng,b.rng,a.mod_rng,b.mod_rng);}
 CHECK(a.controls==b.controls);CHECK(a.rng==b.rng&&a.mod_rng==b.mod_rng);CHECK(a.held==b.held&&a.voices==b.voices);CHECK(a.delay==b.delay&&a.chorus==b.chorus&&a.reverb==b.reverb&&b.zero_render==1&&b.rebased==3);
}
static long pss(void){FILE*f=fopen("/proc/self/smaps_rollup","r");if(!f)return -1;char line[256];long v=-1;while(fgets(line,sizeof line,f))if(sscanf(line,"Pss: %ld kB",&v)==1)break;fclose(f);return v;}
typedef struct {c2_handle h;_Atomic int go;_Atomic int ready;int status;unsigned note;} Job;
static void *job(void*a){
 Job*j=a;j->h=c2_create();if(!j->h||c2_init(j->h)!=0){j->status=-1;atomic_store(&j->ready,1);return NULL;}
 atomic_store(&j->ready,1);
 while(!atomic_load(&j->go)){struct timespec t={0,100000};nanosleep(&t,NULL);}
 for(unsigned k=0;k<8;k++){
  c2_info s;if(c2_note_on(j->h,0,j->note+k,90)!=0||c2_inspect(j->h,&s)!=0||s.held!=1||!s.zero_render||s.rebased!=3||c2_note_off(j->h,0,j->note+k)!=0||c2_release(j->h)!=0){j->status=-2;break;}
  c2_handle fresh;if(c2_reset(j->h,&fresh)!=0||!fresh||c2_ready(j->h,0)!=C2_STALE){j->status=-3;break;}j->h=fresh;
 }
 int z=c2_close(j->h);if(z)j->status=-4;return NULL;
}
int main(void){
 CHECK(c2_abi_version()==1);CHECK(c2_arena_bytes()>1000000&&c2_arena_bytes()<2*1024*1024);
 CHECK(c2_init(0)==C2_STALE);CHECK(c2_close(0)==C2_STALE);
 c2_handle a=c2_create(),b=c2_create();CHECK(a&&b&&a!=b);
 CHECK(c2_note_on(a,0,60,90)==C2_LIFECYCLE);CHECK(c2_init(a)==0&&c2_init(b)==0);CHECK(c2_init(a)==C2_LIFECYCLE);
 CHECK(probe_boot()==0&&probe_control_fixture()==0);
 same(a);c2_info initial=info(a), b0=info(b);CHECK(initial.controls==b0.controls);
 for(unsigned p=0;p<4;p++){CHECK(c2_ready(a,p)==probe_ready(p));}
 // Use exact original parameter API and compare every status and resulting
 // actual control state, including rejected values and engine/preset.
 CHECK(c2_config(a,0,0,4)==c2_reference_config(0,0,4));same(a);
 for(unsigned i=0;i<8;i++){for(int v=-1;v<130;v+=13){CHECK(c2_param(a,0,i,v)==probe_set(0,i,v));same(a);}}
 CHECK(c2_param(a,4,0,10)==probe_set(4,0,10));same(a);
 CHECK(c2_config(a,0,255,255)==c2_reference_config(0,255,255));same(a);
 // Exact original RNG progression, independent across contexts.
 for(int i=0;i<32;i++){uint32_t x;CHECK(c2_rng_step(a,&x)==0);CHECK(x==c2_reference_rng());same(a);}
 // FX diagnostic sentinel only, not a render or synthesized sample.
 CHECK(c2_fx_sentinel(a,1234)==0);c2_reference_fx(1234);same(a);CHECK(info(b).arena==b0.arena);
 CHECK(c2_fx_sentinel(a,0)==0);c2_reference_fx(0);same(a);
 for(unsigned p=0;p<4;p++){for(unsigned i=0;i<2;i++){unsigned n=48+12*p+i;CHECK(c2_note_on(a,p,n,90)==probe_on(p,n,90));same(a);}}
 CHECK(c2_note_on(a,0,48,90)==probe_on(0,48,90));same(a);
 CHECK(c2_note_on(a,4,64,90)==probe_on(4,64,90));same(a);
 CHECK(c2_note_off(a,0,99)==probe_off(0,99));same(a);
 for(unsigned p=0;p<4;p++){for(unsigned i=0;i<2;i++){unsigned n=48+12*p+i;CHECK(c2_note_off(a,p,n)==probe_off(p,n));same(a);}}
 CHECK(c2_release(a)==probe_release());same(a);CHECK(info(a).held==0);
 CHECK(info(b).arena==b0.arena); // compares EVERY byte of the untouched arena.
 CHECK(c2_note_on(b,0,67,90)==0);c2_info held=info(b);CHECK(held.held==1);
 CHECK(c2_close(a)==probe_close());CHECK(c2_close(a)==C2_STALE);CHECK(info(b).arena==held.arena);
 c2_handle fresh=0;CHECK(c2_reset(b,&fresh)==0&&fresh&&fresh!=b);
 CHECK(c2_ready(b,0)==C2_STALE);CHECK(c2_close(b)==C2_STALE);CHECK(info(fresh).controls==initial.controls);
 CHECK(c2_reset(fresh,NULL)==C2_INVALID);CHECK(c2_close(fresh)==0);
 // Failures deliberately injected in wrapper (not stock DSP) to verify
 // reservation rollback and no stale handle on init/reset failure.
 CHECK(c2_fail_next(1)==0&&!c2_create());CHECK(c2_fail_next(2)==0&&!c2_create());
 a=c2_create();CHECK(a&&c2_fail_next(3)==0&&c2_init(a)==C2_RESOURCE);CHECK(c2_close(a)==C2_STALE);
 a=c2_create();CHECK(a&&c2_init(a)==0&&c2_fail_next(4)==0);fresh=1;
 CHECK(c2_reset(a,&fresh)==C2_RESOURCE&&fresh==0);CHECK(c2_close(a)==C2_STALE);
 CHECK(c2_fail_next(5)==C2_INVALID);
 // Different engine selection respects original asynchronous ready guard;
 // do NOT advance clocks/render to artificially complete the switch.
 a=c2_create();CHECK(a&&c2_init(a)==0);int cfg=c2_config(a,0,6,0);
 CHECK(cfg==0);CHECK(c2_ready(a,0)!=0);CHECK(c2_note_on(a,0,60,90)!=0);CHECK(info(a).zero_render);CHECK(c2_close(a)==0);
 printf("reference/control equivalence and two-context isolation PASS\n");
 // Immutable initial state reset, registry capacity and measured committed PSS.
 const unsigned targets[]={1,2,4,8,16,32,64};
 for(unsigned t=0;t<sizeof(targets)/sizeof(targets[0]);t++){
  unsigned n=targets[t];c2_handle h[64]={0};long before=pss();
  for(unsigned i=0;i<n;i++){h[i]=c2_create();CHECK(h[i]&&c2_init(h[i])==0);CHECK(info(h[i]).controls==initial.controls);}
  long admitted=pss();
  for(unsigned i=0;i<n;i++){CHECK(c2_note_on(h[i],0,36+i,90)==0);CHECK(c2_fx_sentinel(h[i],(int16_t)(i+1))==0);}
  for(unsigned i=0;i<n;i++){c2_info s=info(h[i]);CHECK(s.held==1&&s.delay==(int)i+1&&s.chorus==(int)i+1&&s.reverb==(int)i+1);}
  if(n==64){CHECK(!c2_create());c2_info last=info(h[n-1]);CHECK(last.held==1&&last.delay==64);}
  for(unsigned i=0;i<n;i++){CHECK(c2_close(h[i])==0);CHECK(c2_ready(h[i],0)==C2_STALE);}
  printf("contexts=%u arena_total_B=%zu PSS_base_KiB=%ld PSS_admitted_KiB=%ld PSS_after_close_KiB=%ld\n",n,n*c2_arena_bytes(),before,admitted,pss());
 }
 // Four concurrent persistent owners, rejected foreign control and teardown.
 Job j[4]={0};pthread_t th[4];
 for(unsigned i=0;i<4;i++){j[i].note=40+i*12;CHECK(!pthread_create(&th[i],NULL,job,&j[i]));}
 for(unsigned i=0;i<4;i++){unsigned spin=0;while(!atomic_load(&j[i].ready)&&spin++<30000){struct timespec t={0,100000};nanosleep(&t,NULL);}CHECK(atomic_load(&j[i].ready)&&j[i].status==0);CHECK(c2_note_on(j[i].h,0,60,90)==C2_OWNER);CHECK(c2_close(j[i].h)==C2_OWNER);}
 for(unsigned i=0;i<4;i++)atomic_store(&j[i].go,1);
 for(unsigned i=0;i<4;i++){CHECK(!pthread_join(th[i],NULL));CHECK(j[i].status==0);CHECK(c2_ready(j[i].h,0)==C2_STALE);}
 printf("PASS %u assertions, no audio render, four concurrent owners, context memory=%zu B\n",checks,c2_arena_bytes());return 0;
}
