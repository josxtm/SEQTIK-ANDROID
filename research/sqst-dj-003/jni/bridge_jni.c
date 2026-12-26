#include <jni.h>
#include <stdlib.h>
#include <stdint.h>
#include "sqst_engine.h"
#define NAME(x) Java_org_mwave_seqtik_lab_Bridge_##x
#define HANDLE(h) ((void *)(uintptr_t)(h))
JNIEXPORT jlong JNICALL NAME(nCreate)(JNIEnv *e,jclass c,jbyteArray a){(void)c;if(!a||(*e)->GetArrayLength(e,a)!=610286)return 0;uint8_t *p=malloc(610286);if(!p)return 0;(*e)->GetByteArrayRegion(e,a,0,610286,(jbyte*)p);void *h=NULL;if(!(*e)->ExceptionCheck(e))h=sqst_engine_create(p,610286);free(p);return (jlong)(uintptr_t)h;}
JNIEXPORT jint JNICALL NAME(nMidi)(JNIEnv *e,jclass c,jlong h,jint s,jint a,jint b){(void)e;(void)c;if(!h||s<128||s>191||a<0||a>127||b<0||b>127)return -1;return sqst_engine_midi(HANDLE(h),(uint8_t)s,(uint8_t)a,(uint8_t)b);}
JNIEXPORT jint JNICALL NAME(nRender)(JNIEnv *e,jclass c,jlong h,jint n,jfloatArray a){(void)c;if(!h||!a||n<1||n>1024||(*e)->GetArrayLength(e,a)<n*2)return -1;float p[2048]={0};int32_t valid=sqst_engine_render(HANDLE(h),(uint32_t)n,p,(size_t)n*2);if(valid>=0&&valid<=n)(*e)->SetFloatArrayRegion(e,a,0,n*2,p);else return -2;return (*e)->ExceptionCheck(e)?-3:valid;}
JNIEXPORT jint JNICALL NAME(nDiag)(JNIEnv *e,jclass c,jlong h,jlongArray a){(void)c;if(!h||!a||(*e)->GetArrayLength(e,a)<3)return -1;uint64_t d[3]={0};int r=sqst_engine_diag(HANDLE(h),d,3);if(r)return r;jlong q[3]={(jlong)d[0],(jlong)d[1],(jlong)d[2]};(*e)->SetLongArrayRegion(e,a,0,3,q);return (*e)->ExceptionCheck(e)?-1:0;}
JNIEXPORT void JNICALL NAME(nClose)(JNIEnv *e,jclass c,jlong h){(void)e;(void)c;if(h)sqst_engine_close(HANDLE(h));}
