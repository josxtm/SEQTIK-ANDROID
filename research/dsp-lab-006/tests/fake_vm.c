/* SPDX-License-Identifier: GPL-3.0-only
 * Android NDK JNI interface tables, with a fake VM under qemu-user. No ART. */
#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "bench.h"
_Alignas(64) _Thread_local volatile int tls_test;
static unsigned checks;
#define CHECK(expr) do { ++checks; if (!(expr)) {fprintf(stderr,"JNI line %d\n",__LINE__);abort();} } while(0)
static const JNINativeMethod *table;
static int fail;
static jlong handles[4];
static _Alignas(8) unsigned char storage[2048];
static char token;
static jclass find(JNIEnv *env,const char *name) {
    (void)env;
    if (!strcmp(name,"org/mwave/seqtik/lab006/TabletConsent")) return (jclass)&token;
    CHECK(!strcmp(name,"org/mwave/seqtik/lab006/LabBridge"));
    return fail==2 ? NULL : (jclass)&token;
}
static void drop(JNIEnv *env,jobject o) { (void)env; CHECK(o==(jobject)&token); }
static jint install(JNIEnv *env,jclass cls,const JNINativeMethod *methods,jint n) {
    (void)env;
    CHECK(cls==(jclass)&token && n==8);
    const char *names[]={"open","provider","command","probe0","render0","arm0","stop0","meter"};
    const char *types[]={"(III)J","(J)I","(JIIII)I","([JLjava/nio/ByteBuffer;I)I","([JLjava/nio/ByteBuffer;I)I","([J)I","()V","(I)I"};
    for (int i=0;i<8;i++) {
        CHECK(!strcmp(names[i],methods[i].name));
        CHECK(!strcmp(types[i],methods[i].signature) && methods[i].fnPtr);
    }
    if (fail==3) return JNI_ERR;
    table=methods;
    return JNI_OK;
}
static jsize length(JNIEnv *env,jarray arr) {
    (void)env; CHECK(arr==(jarray)handles); return 4;
}
static void copy(JNIEnv *env,jlongArray a,jsize start,jsize len,jlong *dest) {
    (void)env; CHECK(a==(jlongArray)handles && !start && len==4);
    memcpy(dest,handles,sizeof handles);
}
static jboolean pending(JNIEnv *env) { (void)env; return fail==4; }
static jlong capacity(JNIEnv *env,jobject o) {
    (void)env; CHECK(o==(jobject)storage); return sizeof storage;
}
static void *address(JNIEnv *env,jobject o) { (void)env; return (void*)o; }
static int grant;
static jmethodID lookup(JNIEnv *env,jclass cls,const char *name,const char *sig) {
    (void)env;
    if (!strcmp(name,"valid")) {
        CHECK(cls==(jclass)&token && !strcmp(sig,"([JLjava/nio/ByteBuffer;I)Z"));
        return (jmethodID)&token;
    }
    CHECK(cls==(jclass)&token && !strcmp(name,"consume") && !strcmp(sig,"()Z"));
    return (jmethodID)&token;
}
static jboolean consume(JNIEnv *env,jclass cls,jmethodID method,...) {
    (void)env;
    CHECK(cls==(jclass)&token && method==(jmethodID)&token);
    int result=grant;
    grant=0;
    return result;
}
static const struct JNINativeInterface funcs={
    .GetStaticMethodID=lookup,.CallStaticBooleanMethod=consume,
    .FindClass=find, .DeleteLocalRef=drop, .RegisterNatives=install,
    .GetArrayLength=length, .GetLongArrayRegion=copy, .ExceptionCheck=pending,
    .GetDirectBufferCapacity=capacity, .GetDirectBufferAddress=address
};
static JNIEnv env=&funcs;
static jint get(JavaVM *vm,void **out,jint ver) {
    (void)vm; CHECK(ver==JNI_VERSION_1_6);
    *out=&env;
    return fail==1?JNI_ERR:JNI_OK;
}
static const struct JNIInvokeInterface invoke={.GetEnv=get};
int main(void) {
    tls_test=1;
    JavaVM vm=&invoke;
    for (fail=1;fail<=3;fail++) CHECK(JNI_OnLoad(&vm,NULL)==JNI_ERR && !table);
    fail=0;
    CHECK(JNI_OnLoad(&vm,NULL)==JNI_VERSION_1_6 && table);
    jlong (*open_cb)(JNIEnv*,jclass,jint,jint,jint)=table[0].fnPtr;
    jint (*key_cb)(JNIEnv*,jclass,jlong)=table[1].fnPtr;
    jint (*cmd_cb)(JNIEnv*,jclass,jlong,jint,jint,jint,jint)=table[2].fnPtr;
    jint (*probe_cb)(JNIEnv*,jclass,jlongArray,jobject,jint)=table[3].fnPtr;
    /* table[4] is never invoked. */
    jclass cls=(jclass)&token;
    for (int i=0;i<4;i++) {
        handles[i]=open_cb(&env,cls,i+2,RATE,0);
        CHECK(handles[i]>0 && key_cb(&env,cls,handles[i])==i+2);
        CHECK(cmd_cb(&env,cls,handles[i],i+2,NOTE_ON,60,99)==OK);
    }
    jint (*arm_cb)(JNIEnv*,jclass,jlongArray)=table[5].fnPtr;
    void (*stop_cb)(JNIEnv*,jclass)=table[6].fnPtr;
    jint (*meter_cb)(JNIEnv*,jclass,jint)=table[7].fnPtr;
    CHECK(arm_cb(&env,cls,(jlongArray)handles)==SEALED);
    grant=1;
    CHECK(arm_cb(&env,cls,(jlongArray)handles)==BAD);
    jlong old=handles[3];
    handles[3]=handles[2]; handles[2]=handles[1]; handles[1]=old;
    CHECK(arm_cb(&env,cls,(jlongArray)handles)==SEALED);
    grant=1;
    CHECK(arm_cb(&env,cls,(jlongArray)handles)==OK && lab_admitted());
    CHECK(meter_cb(&env,cls,0)==0 && meter_cb(&env,cls,1)==0);
    stop_cb(&env,cls);
    CHECK(!lab_admitted());
    memset(storage,0x33,sizeof storage);
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,128)==13);
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,256)==25);
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,512)==BAD);
    fail=4;
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,128)==BAD);
    fail=0;
    for (size_t i=0;i<sizeof storage;i++) if (storage[i]!=0x33) abort();
    for (int i=0;i<4;i++) CHECK(cmd_cb(&env,cls,handles[i],key_cb(&env,cls,handles[i]),CLOSE,0,0)==OK);
    printf("PASS fake VM: %u checks, 8 signatures, 7 entries exercised, mock consent, render0 not called\n",checks);
}
