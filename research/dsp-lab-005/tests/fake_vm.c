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
    CHECK(!strcmp(name,"org/mwave/seqtik/lab005/LabBridge"));
    return fail==2 ? NULL : (jclass)&token;
}
static void drop(JNIEnv *env,jobject o) { (void)env; CHECK(o==(jobject)&token); }
static jint install(JNIEnv *env,jclass cls,const JNINativeMethod *methods,jint n) {
    (void)env;
    CHECK(cls==(jclass)&token && n==5);
    const char *names[]={"open","provider","command","probe0","render0"};
    const char *types[]={"(III)J","(J)I","(JIIII)I","([JLjava/nio/ByteBuffer;I)I","([JLjava/nio/ByteBuffer;I)I"};
    for (int i=0;i<5;i++) {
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
static const struct JNINativeInterface funcs={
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
    memset(storage,0x33,sizeof storage);
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,128)==13);
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,256)==25);
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,512)==BAD);
    fail=4;
    CHECK(probe_cb(&env,cls,(jlongArray)handles,(jobject)storage,128)==BAD);
    fail=0;
    for (size_t i=0;i<sizeof storage;i++) if (storage[i]!=0x33) abort();
    for (int i=0;i<4;i++) CHECK(cmd_cb(&env,cls,handles[i],i+2,CLOSE,0,0)==OK);
    printf("PASS fake VM: %u checks, 5 signatures, 4 entries exercised, render0 not called\n",checks);
}
