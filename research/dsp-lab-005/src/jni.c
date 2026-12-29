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
static jint reserved(JNIEnv *env,jclass cls,jlongArray ids,jobject dst,jint frames) {
    (void)cls;
    if (!lab_admitted()) return SEALED;
    return batch(env,ids,dst,frames,0);
}
static const JNINativeMethod methods[]={
    {"open","(III)J",(void *)start},
    {"provider","(J)I",(void *)identify},
    {"command","(JIIII)I",(void *)command},
    {"probe0","([JLjava/nio/ByteBuffer;I)I",(void *)probe},
    {"render0","([JLjava/nio/ByteBuffer;I)I",(void *)reserved}
};
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm,void *reserved_arg) {
    (void)reserved_arg;
    JNIEnv *env=NULL;
    if ((*vm)->GetEnv(vm,(void **)&env,JNI_VERSION_1_6)!=JNI_OK || !env) return JNI_ERR;
    jclass cls=(*env)->FindClass(env,"org/mwave/seqtik/lab005/LabBridge");
    if (!cls) return JNI_ERR;
    int rc=(*env)->RegisterNatives(env,cls,methods,(jint)(sizeof methods/sizeof methods[0]));
    (*env)->DeleteLocalRef(env,cls);
    return rc==JNI_OK ? JNI_VERSION_1_6 : JNI_ERR;
}
