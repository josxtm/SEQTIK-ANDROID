/* SPDX-License-Identifier: GPL-3.0-only
 * JNI control ABI for unadmitted source candidates. One slot to avoid implicit
 * resource expansion. No render ABI until per-engine block/timing admission.
 * Java gate remains false. Even direct JNI call cannot allocate now. */
#include <jni.h>
#include <pthread.h>
#include <stdint.h>
typedef struct KeysHost KeysHost;typedef struct CS1Ctx CS1Ctx;
extern KeysHost *keys_host_create(void);extern int keys_host_preset(KeysHost*,unsigned);extern int keys_host_note(KeysHost*,int,int);extern int keys_host_release(KeysHost*);extern int keys_host_destroy(KeysHost*);
extern CS1Ctx *cs1_host_create(void);extern int cs1_host_initial(CS1Ctx*);extern int cs1_host_note(CS1Ctx*,unsigned,unsigned);extern int cs1_host_release(CS1Ctx*);extern int cs1_host_destroy(CS1Ctx*);
#define JNI_FN(x) Java_org_mwave_seqtik_soundlab_NativeCandidate_##x
#define ADMITTED 0
static pthread_mutex_t lock=PTHREAD_MUTEX_INITIALIZER;
static struct {pthread_t owner;uint64_t generation;int kind;void *p;} slot;
static int valid(jlong handle){return handle>0&&slot.p&&slot.generation==(uint64_t)handle&&pthread_equal(slot.owner,pthread_self());}
JNIEXPORT jlong JNICALL JNI_FN(createNative)(JNIEnv*e,jclass c,jint kind,jint preset){
 (void)e;(void)c;if(!ADMITTED||kind<0||kind>1||preset<0||(kind==0?preset>=10:preset!=0))return 0;
 pthread_mutex_lock(&lock);if(slot.p||slot.generation>=INT64_MAX){pthread_mutex_unlock(&lock);return 0;}
 void *p=NULL;if(kind==0){KeysHost*h=keys_host_create();if(h&&keys_host_preset(h,preset)<0){keys_host_destroy(h);h=NULL;}p=h;}
 else{CS1Ctx*h=cs1_host_create();if(h&&cs1_host_initial(h)<0){cs1_host_destroy(h);h=NULL;}p=h;}
 if(!p){pthread_mutex_unlock(&lock);return 0;}slot.p=p;slot.kind=kind;slot.owner=pthread_self();jlong handle=(jlong)++slot.generation;pthread_mutex_unlock(&lock);return handle;
}
JNIEXPORT jint JNICALL JNI_FN(noteNative)(JNIEnv*e,jclass c,jlong h,jint p,jint v){(void)e;(void)c;pthread_mutex_lock(&lock);int rc=-1;if(valid(h)&&p>=1&&p<=127&&v>=0&&v<=127)rc=slot.kind==0?keys_host_note(slot.p,p,v):cs1_host_note(slot.p,p,v);pthread_mutex_unlock(&lock);return rc;}
JNIEXPORT jint JNICALL JNI_FN(releaseNative)(JNIEnv*e,jclass c,jlong h){(void)e;(void)c;pthread_mutex_lock(&lock);int rc=-1;if(valid(h))rc=slot.kind==0?keys_host_release(slot.p):cs1_host_release(slot.p);pthread_mutex_unlock(&lock);return rc;}
JNIEXPORT jint JNICALL JNI_FN(closeNative)(JNIEnv*e,jclass c,jlong h){(void)e;(void)c;pthread_mutex_lock(&lock);int rc=-1;if(valid(h)){rc=slot.kind==0?keys_host_destroy(slot.p):cs1_host_destroy(slot.p);if(!rc)slot.p=NULL;}pthread_mutex_unlock(&lock);return rc;}
