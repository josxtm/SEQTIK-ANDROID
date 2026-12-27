/* SPDX-License-Identifier: GPL-3.0-only
 * Native JNI boundary with neutral stub. Not the synthesis engine; never writes PCM.
 */
#include <jni.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "native_contract.h"
#define F Java_org_mwave_seqtik_nativeprobe_NativeSynth_render0
extern jint F(JNIEnv*,jclass,jobject,jint);
static _Alignas(float) unsigned char storage[8192];
static void *addr=storage;
static jlong capacity=sizeof storage;
static unsigned calls;
static void *get_addr(JNIEnv*e,jobject b){(void)e;(void)b;return addr;}
static jlong get_cap(JNIEnv*e,jobject b){(void)e;(void)b;return capacity;}
static struct JNINativeInterface table={.GetDirectBufferAddress=get_addr,.GetDirectBufferCapacity=get_cap};
int ns_render(unsigned n,float*p,unsigned cap){if(p!=(float*)storage||cap!=n*2u)abort();calls++;return NS_OK;}
int ns_boot(void){return NS_UNSUPPORTED;}
int ns_select(unsigned p,unsigned e,unsigned s){(void)p;(void)e;(void)s;return NS_UNSUPPORTED;}
int ns_ready(unsigned p){(void)p;return NS_UNSUPPORTED;}
int ns_set_e(unsigned p,unsigned i,int v){(void)p;(void)i;(void)v;return NS_UNSUPPORTED;}
int ns_note_on(unsigned p,unsigned n,unsigned v){(void)p;(void)n;(void)v;return NS_UNSUPPORTED;}
int ns_note_off(unsigned p,unsigned n){(void)p;(void)n;return NS_UNSUPPORTED;}
int ns_release(void){return NS_UNSUPPORTED;}
int ns_close(void){return NS_UNSUPPORTED;}
int main(void){
 JNIEnv e=&table; jobject b=(jobject)(uintptr_t)1; unsigned total=0;
 #define CHECK(x) do { if(!(x)) {fprintf(stderr,"FAIL line %d\n",__LINE__);return 1;} total++; } while(0)
 CHECK(F(&e,0,0,1)==NS_BAD);
 CHECK(F(&e,0,b,0)==NS_BAD);
 CHECK(F(&e,0,b,-1)==NS_BAD);
 CHECK(F(&e,0,b,1025)==NS_BAD);
 capacity=-1;CHECK(F(&e,0,b,1)==NS_BAD);
 capacity=7;CHECK(F(&e,0,b,1)==NS_BAD);
 capacity=8192;addr=0;CHECK(F(&e,0,b,1)==NS_BAD);
 addr=storage+1;CHECK(F(&e,0,b,1)==NS_BAD);
 addr=storage;CHECK(calls==0);
 CHECK(F(&e,0,b,1)==NS_OK);
 CHECK(F(&e,0,b,1024)==NS_OK);
 CHECK(calls==2);
 for(unsigned i=0;i<sizeof storage;i++)CHECK(storage[i]==0);
 printf("PASS %u neutral JNI decisions + 8192 unchanged bytes, no audio generated\n",total-8192);
 return 0;
}
