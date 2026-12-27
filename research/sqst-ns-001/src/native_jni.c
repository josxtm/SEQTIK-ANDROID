/* SPDX-License-Identifier: GPL-3.0-only */
#include <jni.h>
#include <stdint.h>
#include <stddef.h>
#include "native_contract.h"
#define FN(n) Java_org_mwave_seqtik_nativeprobe_NativeSynth_##n
JNIEXPORT jint JNICALL FN(boot)(JNIEnv*e,jclass c){(void)e;(void)c;return ns_boot();}
JNIEXPORT jint JNICALL FN(select)(JNIEnv*e,jclass c,jint p,jint m,jint s){(void)e;(void)c;return ns_select(p,m,s);}
JNIEXPORT jint JNICALL FN(ready)(JNIEnv*e,jclass c,jint p){(void)e;(void)c;return ns_ready(p);}
JNIEXPORT jint JNICALL FN(setE)(JNIEnv*e,jclass c,jint p,jint i,jint v){(void)e;(void)c;return ns_set_e(p,i,v);}
JNIEXPORT jint JNICALL FN(noteOn)(JNIEnv*e,jclass c,jint p,jint n,jint v){(void)e;(void)c;return ns_note_on(p,n,v);}
JNIEXPORT jint JNICALL FN(noteOff)(JNIEnv*e,jclass c,jint p,jint n){(void)e;(void)c;return ns_note_off(p,n);}
JNIEXPORT jint JNICALL FN(render0)(JNIEnv*e,jclass c,jobject b,jint n){
 (void)c;
 if(!b||n<1||n>NS_MAX_FRAMES)return NS_BAD;
 jlong bytes=(*e)->GetDirectBufferCapacity(e,b);
 void *p=(*e)->GetDirectBufferAddress(e,b);
 if(bytes<8LL*n||!p||((uintptr_t)p%_Alignof(float)))return NS_BAD;
 return ns_render((unsigned)n,p,(unsigned)n*2u);
}
JNIEXPORT jint JNICALL FN(release)(JNIEnv*e,jclass c){(void)e;(void)c;return ns_release();}
JNIEXPORT jint JNICALL FN(close)(JNIEnv*e,jclass c){(void)e;(void)c;return ns_close();}
