/* SPDX-License-Identifier: GPL-3.0-only */
#include <jni.h>
#include "bench.h"
static jlong start(JNIEnv *env,jclass cls,jint key,jint rate,jint preset) {
    (void)env; (void)cls;
    return lab_open(key,rate,preset);
}
static jint identify(JNIEnv *env,jclass cls,jlong h) {
    (void)env; (void)cls;
    return lab_key(h);
}
static jint command(JNIEnv *env,jclass cls,jlong h,jint key,jint op,jint a,jint b) {
    (void)env; (void)cls;
    return lab_command(h,key,op,a,b);
}
static int batch(JNIEnv *env,jlongArray ids,jobject dst,jint frames,int dry) {
    if (!ids || !dst) return BAD;
    jsize n=(*env)->GetArrayLength(env,ids);
    if (n<1 || n>PARTS) return BAD;
    jlong input[PARTS];
    int64_t handles[PARTS];
    (*env)->GetLongArrayRegion(env,ids,0,n,input);
    if ((*env)->ExceptionCheck(env)) return BAD;
    for (jsize i=0;i<n;++i) handles[i]=input[i];
    jlong cap=(*env)->GetDirectBufferCapacity(env,dst);
    if (cap<0 || (*env)->ExceptionCheck(env)) return BAD;
    void *ptr=(*env)->GetDirectBufferAddress(env,dst);
    if (!ptr || (*env)->ExceptionCheck(env)) return BAD;
    if (!dry) return lab_render(handles,n,frames,ptr,cap);
    Schedule stats;
    int r=lab_probe(handles,n,frames,ptr,cap,&stats);
    if (r) return r;
    int total=0;
    for (jsize i=0;i<n;++i) total+=(int)stats.calls[i];
    return total;
}
static jint probe(JNIEnv *env,jclass cls,jlongArray ids,jobject dst,jint frames) {
    (void)cls;
    return batch(env,ids,dst,frames,1);
}
static jmethodID valid;
static jint render(JNIEnv *env,jclass cls,jlongArray ids,jobject dst,jint frames) {
    if (!lab_admitted()) return SEALED;
    /* Check ByteBuffer semantics even if render0 is invoked directly. */
    jboolean ok=(*env)->CallStaticBooleanMethod(env,cls,valid,ids,dst,frames);
    if ((*env)->ExceptionCheck(env) || !ok) {
        lab_stop();
        return BAD;
    }
    int r=batch(env,ids,dst,frames,0);
    if (r) lab_stop();
    return r;
}
static jint arm(JNIEnv *env,jclass cls,jlongArray ids) {
    (void)cls;
    lab_stop();
#if defined(__ANDROID__) && defined(__aarch64__)
    jclass gate=(*env)->FindClass(env,"org/mwave/seqtik/lab006/TabletConsent");
    if (!gate) return SEALED;
    jmethodID take=(*env)->GetStaticMethodID(env,gate,"consume","()Z");
    if (!take) return SEALED;
    jboolean granted=(*env)->CallStaticBooleanMethod(env,gate,take);
    if ((*env)->ExceptionCheck(env) || !granted) return SEALED;
    if (!ids) return BAD;
    jsize n=(*env)->GetArrayLength(env,ids);
    if (n!=1 && n!=PARTS) return BAD;
    jlong input[PARTS];
    int64_t h[PARTS];
    (*env)->GetLongArrayRegion(env,ids,0,n,input);
    if ((*env)->ExceptionCheck(env)) return BAD;
    for (jsize i=0;i<n;++i) h[i]=input[i];
    return lab_arm(h,n);
#else
    (void)env; (void)ids;
    return SEALED;
#endif
}
static void stop(JNIEnv *env,jclass cls) {
    (void)env; (void)cls;
    lab_stop();
}
static jint meter(JNIEnv *env,jclass cls,jint key) {
    (void)env; (void)cls;
    return lab_meter(key);
}
static const JNINativeMethod methods[]={
    {"open","(III)J",(void *)start},
    {"provider","(J)I",(void *)identify},
    {"command","(JIIII)I",(void *)command},
    {"probe0","([JLjava/nio/ByteBuffer;I)I",(void *)probe},
    {"render0","([JLjava/nio/ByteBuffer;I)I",(void *)render},
    {"arm0","([J)I",(void *)arm},
    {"stop0","()V",(void *)stop},
    {"meter","(I)I",(void *)meter}
};
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm,void *reserved_arg) {
    (void)reserved_arg;
    JNIEnv *env=NULL;
    if ((*vm)->GetEnv(vm,(void **)&env,JNI_VERSION_1_6)!=JNI_OK || !env) return JNI_ERR;
    jclass cls=(*env)->FindClass(env,"org/mwave/seqtik/lab006/LabBridge");
    if (!cls) return JNI_ERR;
    valid=(*env)->GetStaticMethodID(env,cls,"valid","([JLjava/nio/ByteBuffer;I)Z");
    if (!valid) return JNI_ERR;
    int rc=(*env)->RegisterNatives(env,cls,methods,(jint)(sizeof methods/sizeof methods[0]));
    (*env)->DeleteLocalRef(env,cls);
    return rc==JNI_OK ? JNI_VERSION_1_6 : JNI_ERR;
}
