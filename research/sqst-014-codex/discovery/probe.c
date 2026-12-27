#include <jni.h>
#include <stddef.h>

extern int query(const jbyte *, const jbyte *, size_t, jbyte *);

JNIEXPORT jbyteArray JNICALL
Java_org_mwave_seqtik_soundlab_FirmwareDiscovery_probe(JNIEnv *env, jclass type,
                                                      jbyteArray image, jbyteArray ids) {
    (void)type;
    if (!image || !ids || (*env)->GetArrayLength(env,image)!=610286) return NULL;
    jsize n=(*env)->GetArrayLength(env,ids);
    if (n<2 || n>142 || n%2) return NULL;
    jbyte pairs[142], output[32768];
    (*env)->GetByteArrayRegion(env,ids,0,n,pairs);
    if ((*env)->ExceptionCheck(env)) return NULL;
    jbyte *data=(*env)->GetByteArrayElements(env,image,NULL);
    if (!data) return NULL;
    int size=query(data,pairs,n,output);
    (*env)->ReleaseByteArrayElements(env,image,data,JNI_ABORT);
    if (size<=0 || size>32768) return NULL;
    jbyteArray trace=(*env)->NewByteArray(env,size);
    if (trace) (*env)->SetByteArrayRegion(env,trace,0,size,output);
    return trace;
}
