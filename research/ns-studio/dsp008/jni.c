/* SPDX-License-Identifier: GPL-3.0-only */
#include <jni.h>
#include "track_bridge.h"
/* The Java gate is not the security boundary. These JNI entries also fail
 * closed; direct/reflected invocation cannot allocate or render a provider. */
static jlong start(JNIEnv *e,jclass c,jint key){
    (void)e;(void)c;return dsp008_admitted()?dsp008_open(key):SEALED;
}
static jint command(JNIEnv *e,jclass c,jlong h,jint key,jint op,jint a,jint b){
    (void)e;(void)c;return dsp008_admitted()||op==RELEASE||op==CLOSE?dsp008_command(h,key,op,a,b):SEALED;
}
static jint render(JNIEnv *e,jclass c,jlong h,jint key,jobject dest,jint frames){
    (void)c;if(!dest||frames!=FRAMES)return BAD;
    jlong cap=(*e)->GetDirectBufferCapacity(e,dest);if(cap<4LL*frames||(*e)->ExceptionCheck(e))return BAD;
    void *p=(*e)->GetDirectBufferAddress(e,dest);if(!p||(*e)->ExceptionCheck(e))return BAD;
    return dsp008_render(h,key,p,cap,frames);
}
static JNINativeMethod methods[]={
    {"openNative","(I)J",(void *)start},
    {"commandNative","(JIIII)I",(void *)command},
    {"renderNative","(JILjava/nio/ByteBuffer;I)I",(void *)render}
};
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm,void *reserved){
    (void)reserved;JNIEnv *e=NULL;
    if((*vm)->GetEnv(vm,(void **)&e,JNI_VERSION_1_6)!=JNI_OK||!e)return JNI_ERR;
    jclass c=(*e)->FindClass(e,"org/mwave/seqtik/soundlab/Dsp008Bus");
    if(!c)return JNI_ERR;
    int r=(*e)->RegisterNatives(e,c,methods,(jint)(sizeof methods/sizeof methods[0]));(*e)->DeleteLocalRef(e,c);
    return r==JNI_OK?JNI_VERSION_1_6:JNI_ERR;
}
