JNIEXPORT jint JNICALL NAME(nDiag)(JNIEnv *e,jclass c,jlong h,jlongArray a) {
    (void)c;
    if (!h || !a || (*e)->GetArrayLength(e,a)<6) return -1;
    uint64_t d[6];
    int r=sqst_engine_diag(HANDLE(h),d,6);
    if (r) return r;
    jlong q[6];
    for (int i=0;i<6;i++) q[i]=(jlong)d[i];
    (*e)->SetLongArrayRegion(e,a,0,6,q);
    return (*e)->ExceptionCheck(e)?-1:0;
}
