/* SPDX-License-Identifier: GPL-3.0-only */
/* Separate ARM64 candidate library; bounded opaque generation handles.
 * All state on native owner; mutex protects registry, not DSP threading. */
#include <jni.h>
#include <pthread.h>
#include <stdint.h>
#include <string.h>
#include "dock_fx.h"
#define JNI(name) Java_org_mwave_seqtik_soundlab_NativeDockFx_##name
typedef struct {uint64_t token;pthread_t owner;DockFx fx;int32_t scratch[256];} Slot;
static Slot slots[4];
static uint64_t generation;
static pthread_mutex_t lock=PTHREAD_MUTEX_INITIALIZER;
static Slot *find(jlong handle){
 if(handle<=0)return 0;
 for(unsigned i=0;i<4;i++)if(slots[i].token==(uint64_t)handle&&pthread_equal(slots[i].owner,pthread_self()))return &slots[i];
 return 0;
}
JNIEXPORT jlong JNICALL JNI(create)(JNIEnv *e,jclass c,jint kind){
 (void)e;(void)c;if(kind<0||kind>3)return 0;pthread_mutex_lock(&lock);
 jlong h=0;
 for(unsigned i=0;i<4;i++)if(!slots[i].token&&generation<INT64_MAX){if(dockfx_init(&slots[i].fx,(unsigned)kind)==0){slots[i].owner=pthread_self();slots[i].token=++generation;h=(jlong)generation;}break;}
 pthread_mutex_unlock(&lock);return h;
}
JNIEXPORT jint JNICALL JNI(parameter)(JNIEnv *e,jclass c,jlong h,jint k,jint v){
 (void)e;(void)c;pthread_mutex_lock(&lock);Slot *s=find(h);int rc=s&&k>=0?dockfx_set(&s->fx,(unsigned)k,v):-1;pthread_mutex_unlock(&lock);return rc;
}
JNIEXPORT jint JNICALL JNI(render)(JNIEnv *e,jclass c,jlong h,jintArray pcm,jint frames){
 (void)c;if(!pcm||frames<1||frames>128||(*e)->GetArrayLength(e,pcm)<frames*2)return -1;
 pthread_mutex_lock(&lock);Slot *s=find(h);int rc=-1;
 if(s){(*e)->GetIntArrayRegion(e,pcm,0,frames*2,s->scratch);if(!(*e)->ExceptionCheck(e)){rc=dockfx_process(&s->fx,s->scratch,(unsigned)frames);if(!rc)(*e)->SetIntArrayRegion(e,pcm,0,frames*2,s->scratch);if((*e)->ExceptionCheck(e))rc=-1;}}
 pthread_mutex_unlock(&lock);return rc;
}
JNIEXPORT jint JNICALL JNI(destroy)(JNIEnv *e,jclass c,jlong h){
 (void)e;(void)c;pthread_mutex_lock(&lock);Slot *s=find(h);int rc=s?0:-1;if(s)memset(s,0,sizeof(*s));pthread_mutex_unlock(&lock);return rc;
}
