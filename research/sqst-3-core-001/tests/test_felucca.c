// SPDX-License-Identifier: GPL-3.0-only
#define _GNU_SOURCE
#include <dlfcn.h>
#include <link.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <pthread.h>
#include <string.h>
typedef struct {
 void *so; int (*boot)(void),(*fixture)(void),(*release)(void),(*close)(void),(*voices)(void);
 int (*ready)(unsigned),(*engine)(unsigned),(*preset)(unsigned);
 int (*param)(unsigned,unsigned),(*held)(unsigned,unsigned),(*gate)(unsigned,unsigned),(*set)(unsigned,unsigned,int);
 int (*on)(unsigned,unsigned,unsigned),(*off)(unsigned,unsigned);
 uintptr_t (*tracks_addr)(void),(*fx_addr)(void),(*rng_addr)(void);
 unsigned (*zero_render)(void),(*parts)(void),(*voice_limit)(void);size_t (*track_bytes)(void),(*fx_bytes)(void);
} H;
#define C(x) do{if(!(x)){fprintf(stderr,"FAIL line %d: %s\n",__LINE__,#x);exit(1);} count++;}while(0)
static unsigned count=0;
static H open_ctx(const char*path){
 H h={0};h.so=dlmopen(LM_ID_NEWLM,path,RTLD_NOW|RTLD_LOCAL);C(h.so!=NULL);
 #define S(name,sym) do{h.name=dlsym(h.so,"probe_" #sym);C(h.name!=NULL);}while(0)
 S(boot,boot);S(fixture,control_fixture);S(ready,ready);S(engine,engine);S(preset,preset);S(param,param);S(set,set);S(on,on);S(off,off);S(release,release);S(close,close);S(held,held);S(gate,gate);S(voices,voices);S(tracks_addr,tracks_addr);S(fx_addr,fx_addr);S(rng_addr,rng_addr);S(zero_render,zero_render);S(parts,parts);S(voice_limit,voice_limit);S(track_bytes,track_bytes);S(fx_bytes,fx_bytes);
 return h;
}
typedef struct {H*h;unsigned note;int result;} T;
static void *job(void*a){T*t=a;t->result=t->h->on(0,t->note,88);return NULL;}
int main(int argc,char**argv){
 C(argc==2);H a=open_ctx(argv[1]), b=open_ctx(argv[1]);
 C(a.tracks_addr()!=b.tracks_addr());C(a.fx_addr()!=b.fx_addr());C(a.rng_addr()!=b.rng_addr());
 C(a.parts()==4&&b.parts()==4&&a.voice_limit()==8&&b.voice_limit()==8);
 C(a.boot()==0);C(a.boot()!=0);C(b.ready(0)!=0);C(b.boot()==0);
 C(a.ready(0)!=0&&b.ready(0)!=0);C(a.fixture()==0&&b.fixture()==0);
 C(a.ready(0)==0&&b.ready(0)==0);
 printf("initial engine=%d preset=%d track_bytes=%zu fx_buffer_subset_bytes=%zu\n",a.engine(0),a.preset(0),a.track_bytes(),a.fx_bytes());
 for(unsigned p=0;p<4;p++){C(a.engine(p)==b.engine(p));C(a.preset(p)==b.preset(p));for(unsigned i=0;i<8;i++)C(a.param(p,i)==b.param(p,i));}
 int orig=b.param(0,0), other=-1;
 for(int x=0;x<=127;x++)if(x!=orig&&a.set(0,0,x)==0){other=x;break;}
 C(other>=0);C(a.param(0,0)==other);C(b.param(0,0)==orig);C(a.set(0,0,9999)!=0);C(a.param(0,0)==other);
 C(a.on(4,60,90)!=0);C(a.on(0,0,90)!=0);C(a.on(0,60,128)!=0);
 C(a.set(0,0,orig)==0);
 // Separate namespaces, one owner per context during concurrent dispatch.
 T x={&a,60,-99}, y={&b,67,-99};pthread_t t,u;
 C(pthread_create(&t,NULL,job,&x)==0);C(pthread_create(&u,NULL,job,&y)==0);
 C(pthread_join(t,NULL)==0);C(pthread_join(u,NULL)==0);
 C(x.result==0&&y.result==0);C(a.held(0,60)==1&&a.gate(0,60)>0);C(b.held(0,67)==1&&b.gate(0,67)>0);
 C(!a.held(0,67)&&!b.held(0,60));C(a.on(0,60,88)!=0);
 C(a.set(0,0,other)!=0);C(a.off(0,67)!=0);C(a.held(0,60)==1);
 C(a.release()==0);C(!a.held(0,60)&&!a.gate(0,60));C(b.held(0,67)==1&&b.gate(0,67)>0);
 C(a.release()==0);C(a.close()==0);C(a.close()!=0);C(a.boot()!=0);C(a.on(0,62,90)!=0);C(b.held(0,67)==1);
 C(b.off(0,67)==0);C(!b.held(0,67)&&!b.gate(0,67));C(b.off(0,67)!=0);
 C(a.zero_render()&&b.zero_render());C(b.close()==0);
 C(dlclose(a.so)==0);C(dlclose(b.so)==0);
 printf("PASS %u controls; two actual source-derived Felucca namespaces; NO render\n",count);
}
