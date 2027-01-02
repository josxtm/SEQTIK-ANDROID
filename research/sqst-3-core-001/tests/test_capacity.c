// SPDX-License-Identifier: GPL-3.0-only
#define _GNU_SOURCE
#include <dlfcn.h>
#include <link.h>
#include <stdio.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
// Real loader handles; no copies of library. Not an Android runtime.
typedef struct {void *so; uint64_t id; int (*boot)(void),(*fixture)(void),(*close)(void),(*release)(void); int (*on)(unsigned,unsigned,unsigned),(*held)(unsigned,unsigned); unsigned (*zero)(void);} S;
typedef struct {S slots[16];uint64_t serial;} Bank;
static unsigned checks;
#define C(x) do{if(!(x)){fprintf(stderr,"FAIL %d %s\n",__LINE__,#x);exit(1);}checks++;}while(0)
static long rss(void){
 FILE*f=fopen("/proc/self/smaps_rollup","r");if(!f)return -1;
 char line[256];long v=-1;while(fgets(line,sizeof line,f))if(sscanf(line,"Pss: %ld kB",&v)==1)break;fclose(f);return v;
}
static S* find(Bank*b,uint64_t id){for(int i=0;i<16;i++)if(id&&b->slots[i].id==id)return &b->slots[i];return NULL;}
static uint64_t admit(Bank*b,const char*path){
 if(b->serial==UINT64_MAX)return 0;
 int i=0;while(i<16&&b->slots[i].id)i++;if(i==16)return 0;
 S x={0};x.so=dlmopen(LM_ID_NEWLM,path,RTLD_NOW|RTLD_LOCAL);if(!x.so){fprintf(stderr,"loader refusal: %s\n",dlerror());return 0;}
 #define GET(member,name) x.member=dlsym(x.so,"probe_" #name); if(!x.member)goto fail
 GET(boot,boot);GET(fixture,control_fixture);GET(close,close);GET(release,release);GET(on,on);GET(held,held);GET(zero,zero_render);
 if(x.boot()!=0||x.fixture()!=0||!x.zero())goto fail;
 x.id=++b->serial;b->slots[i]=x;return x.id;
 fail:dlclose(x.so);return 0;
}
static int close_id(Bank*b,uint64_t id){S*s=find(b,id);if(!s)return -1;int r=s->release();r|=s->close();r|=dlclose(s->so);memset(s,0,sizeof *s);return r;}
int main(int argc,char**argv){
 C(argc==3);int target=atoi(argv[2]);C(target>0&&target<=16);
 Bank b={0};long before=rss();uint64_t ids[16]={0};int n=0;
 for(;n<target;n++){ids[n]=admit(&b,argv[1]);if(!ids[n])break;C(find(&b,ids[n])!=NULL);}
 long admitted=rss();
 for(int i=0;i<n;i++){S*s=find(&b,ids[i]);C(s->on(0,40+i,90)==0);C(s->held(0,40+i)==1);}
 for(int i=0;i<n;i++){S*s=find(&b,ids[i]);for(int j=0;j<n;j++)C(s->held(0,40+j)==(i==j));C(s->zero());}
 uint64_t serial=b.serial;C(admit(&b,"/nonexistent/core001-fail.so")==0);C(b.serial==serial);
 if(n){C(close_id(&b,ids[0])==0);C(!find(&b,ids[0]));C(close_id(&b,ids[0])<0);for(int i=1;i<n;i++)C(find(&b,ids[i])->held(0,40+i)==1);}
 for(int i=1;i<n;i++)C(close_id(&b,ids[i])==0);
 C(!find(&b,0));
 uint64_t fresh=admit(&b,argv[1]);if(fresh){C(fresh>serial);C(!find(&b,ids[0]));C(find(&b,fresh)->held(0,40)==0);C(find(&b,fresh)->zero());C(close_id(&b,fresh)==0);}
 printf("reopen=%s target=%d admitted=%d PSS_base_KiB=%ld PSS_admitted_KiB=%ld PSS_after_close_KiB=%ld checks=%u no_render=1\n",fresh?"PASS":"REFUSED",target,n,before,admitted,rss(),checks);
 return 0;
}
