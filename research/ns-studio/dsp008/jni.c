/* SPDX-License-Identifier: GPL-3.0-only */
#include <jni.h>
#include "track_bridge.h"
/* The uncredentialed Java gate is not the security boundary. These JNI entries also fail
 * closed; direct/reflected invocation without a verified permit cannot allocate a provider. */
static jlong start(JNIEnv *e,jclass c,jint key){
    (void)e;(void)c;return dsp008_open(key);
}
/* Separate QA entry, never used by normal DAW. Native code calls back into
 * the exact owner-bound permit and consumes it before any state allocation. */
static jlong start_qa(JNIEnv *e,jclass c,jint key,jobject permit){
    (void)c;if(!permit)return SEALED;
    jclass cls=(*e)->FindClass(e,"org/mwave/seqtik/soundlab/Dsp008Qa$Permit");
    if(!cls||(*e)->ExceptionCheck(e))return SEALED;
    if(!(*e)->IsInstanceOf(e,permit,cls)){(*e)->DeleteLocalRef(e,cls);return SEALED;}
    jmethodID consume=(*e)->GetMethodID(e,cls,"consumeNative","(I)Z");
    if(!consume||(*e)->ExceptionCheck(e)){(*e)->DeleteLocalRef(e,cls);return SEALED;}
    jboolean granted=(*e)->CallBooleanMethod(e,permit,consume,key);
    (*e)->DeleteLocalRef(e,cls);
    if((*e)->ExceptionCheck(e)||granted!=JNI_TRUE)return SEALED;
    return dsp008_qa_open(key);
}
/* Music admission is separate from the sealed diagnostic and one-shot QA. */
static jlong start_music(JNIEnv *e,jclass c,jint key,jobject permit){
    (void)c;if(!permit)return SEALED;
    jclass cls=(*e)->FindClass(e,"org/mwave/seqtik/soundlab/Dsp008MusicPermit");
    if(!cls||(*e)->ExceptionCheck(e))return SEALED;
    if(!(*e)->IsInstanceOf(e,permit,cls)){(*e)->DeleteLocalRef(e,cls);return SEALED;}
    jmethodID consume=(*e)->GetMethodID(e,cls,"consumeNative","(I)Z");
    if(!consume||(*e)->ExceptionCheck(e)){(*e)->DeleteLocalRef(e,cls);return SEALED;}
    jboolean granted=(*e)->CallBooleanMethod(e,permit,consume,key);
    (*e)->DeleteLocalRef(e,cls);
    if((*e)->ExceptionCheck(e)||granted!=JNI_TRUE)return SEALED;
    return dsp008_music_open(key);
}
static jint command(JNIEnv *e,jclass c,jlong h,jint key,jint op,jint a,jint b){
    (void)e;(void)c;return dsp008_command(h,key,op,a,b);
}
static jint render(JNIEnv *e,jclass c,jlong h,jint key,jobject dest,jint frames){
    (void)c;if(!dest||frames!=FRAMES)return BAD;
    jlong cap=(*e)->GetDirectBufferCapacity(e,dest);if(cap!=4LL*(frames+1)||(*e)->ExceptionCheck(e))return BAD;
    void *p=(*e)->GetDirectBufferAddress(e,dest);if(!p||(*e)->ExceptionCheck(e))return BAD;
    return dsp008_render(h,key,p,cap,frames);
}
static JNINativeMethod methods[]={
    {"openNative","(I)J",(void *)start},
    {"openMusicNative","(ILorg/mwave/seqtik/soundlab/Dsp008MusicPermit;)J",(void *)start_music},
    {"openQaNative","(ILorg/mwave/seqtik/soundlab/Dsp008Qa$Permit;)J",(void *)start_qa},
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
