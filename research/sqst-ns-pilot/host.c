// SPDX-License-Identifier: GPL-3.0-only
#include <jni.h>
#include "host.c.gen"
#define JNI(n) Java_org_mwave_seqtik_nativeprobe_NativeSynth_##n
JNIEXPORT jint JNICALL JNI(voices)(JNIEnv *env,jclass owner){
    if(ns_state!=1)return NS_CLOSED;
    int count=0;
    for(int p=0;p<NPART;p++)for(int k=0;k<NVOICE;k++)count+=!!trk[p].v[k].active;
    return count;
}
JNIEXPORT jstring JNICALL JNI(parameter)(JNIEnv *env,jclass owner,jint part,jint i){
    if(ns_ready(part)!=NS_OK || (unsigned)i>=8 || (trk[part].engine==12&&i==7))return NULL;
    const param_desc_t *d=track_desc(&trk[part],P_E0+i);
    if(!d||!d->label||d->max<=d->min)return NULL;
    char buf[128];
    int n=snprintf(buf,sizeof buf,"%d,%d,%d,%s",d->min,d->max,trk[part].p[P_E0+i],d->label);
    if(n<=0||n>=sizeof buf)return NULL;
    for(int k=0;k<n;k++)if((unsigned char)buf[k]>127)buf[k]='?';
    return (*env)->NewStringUTF(env,buf);
}
