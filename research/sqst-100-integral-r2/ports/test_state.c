/* Candidate ownership/resources only; no note, DSP render, wave generation. */
#include <assert.h>
#include <stdio.h>
#include <stddef.h>
#include <pthread.h>
extern void *sc_host_create(void);
extern int sc_host_destroy(void *);
extern int sc_host_note(void *,int,int);
extern size_t sc_host_size(void);
extern void *keys_host_create(void);
extern int keys_host_destroy(void *);
extern int keys_host_preset(void *,unsigned);
extern int keys_host_cut(void *);
extern size_t keys_host_size(void);
extern float keys_host_rate(void);
static void *cross(void *p){assert(keys_host_preset(p,0)==-1);return 0;}
int main(void){
 void *a=sc_host_create(),*b=sc_host_create();assert(a&&b&&a!=b);assert(sc_host_note(a,60,90)==-1);assert(!sc_host_destroy(a));assert(!sc_host_destroy(b));printf("PASS SCINTILLA separate state %zu B, unconfigured notes denied\n",sc_host_size());
 void *x=keys_host_create(),*y=keys_host_create();assert(x&&y&&x!=y);assert(keys_host_preset(x,9)==0);assert(keys_host_preset(y,10)==-1);pthread_t t;assert(!pthread_create(&t,0,cross,x));assert(!pthread_join(t,0));assert(!keys_host_cut(x));assert(!keys_host_destroy(x));assert(!keys_host_destroy(y));printf("PASS KEYS separate state %zu B; preset bounds, owner, cut; native rate %.3f\n",keys_host_size(),keys_host_rate());
}
