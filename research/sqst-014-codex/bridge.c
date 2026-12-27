#include <jni.h>
#include <stdint.h>
typedef struct { JNIEnv *env; jobject engine; jmethodID method; } Callback;
extern int lab(void *, const uint8_t *, int, int, int, int, int, int);
int deliver(void *ctx, int kind, const uint8_t *bytes, size_t len, const uint64_t *info) {
    Callback *c = ctx;
    JNIEnv *e = c->env;
    if (len > 16777216) return 0;
    jbyteArray data = (*e)->NewByteArray(e,len);
    if (!data) return 0;
    jlongArray stamp = (*e)->NewLongArray(e,7);
    if (!stamp) return 0;
    if (len) (*e)->SetByteArrayRegion(e,data,0,len,(const jbyte*)bytes);
    (*e)->SetLongArrayRegion(e,stamp,0,7,(const jlong*)info);
    jboolean ok = (*e)->CallBooleanMethod(e,c->engine,c->method,kind,data,stamp);
    (*e)->DeleteLocalRef(e,data);
    (*e)->DeleteLocalRef(e,stamp);
    return !(*e)->ExceptionCheck(e) && ok;
}
JNIEXPORT jint JNICALL Java_org_mwave_seqtik_soundlab_Engine_preset(
    JNIEnv *e, jobject obj, jbyteArray fw, jint n, jint v, jint g, jint lead, jint tail, jint address) {
    if (!fw || (*e)->GetArrayLength(e,fw)!=610286) return -1;
    Callback c={e,obj,(*e)->GetMethodID(e,(*e)->GetObjectClass(e,obj),"accept","(I[B[J)Z")};
    if (!c.method) return -1;
    jbyte *data=(*e)->GetByteArrayElements(e,fw,NULL);
    if (!data) return -1;
    int ret=lab(&c,(uint8_t*)data,n,v,g,lead,tail,address);
    (*e)->ReleaseByteArrayElements(e,fw,data,JNI_ABORT);
    return ret;
}
