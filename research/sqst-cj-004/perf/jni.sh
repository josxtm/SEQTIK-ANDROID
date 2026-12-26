#!/usr/bin/env bash
# Host-only harness. Link actual generated C against bounded memory operations.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p generated/jni
cat >generated/jni/null.c <<'C'
#include "sqst_engine.h"
#include <string.h>
void *sqst_engine_create(const uint8_t *p,size_t n){return NULL;}
int32_t sqst_engine_midi(void *h,uint8_t s,uint8_t a,uint8_t b){return -1;}
void sqst_engine_close(void *h){}
int32_t sqst_engine_render(void *h,uint32_t n,float *p,size_t cap){
    if ((uintptr_t)h==2) return -4;
    memset(p,0,cap*sizeof(*p));
    return n;
}
int32_t sqst_engine_diag(void *h,uint64_t *p,size_t n){
    if(n!=6)return -1;
    for(size_t i=0;i<n;++i)p[i]=i;
    return 0;
}
C
gcc -O2 -shared -fPIC -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -I../sqst-dj-003/jni \
  generated/bridge_jni.c generated/jni/null.c -o generated/jni/test.so
cat >generated/jni/Bridge.java <<'JAVA'
package org.mwave.seqtik.lab;
class Bridge {
    private static native int nRender(long h,int n,float[] a);
    private static native int nDiag(long h,long[] d);
    public static void main(String[] args) {
        System.load(args[0]);
        long[] d=new long[6];
        assert nDiag(1,new long[5])==-1;
        assert nDiag(1,d)==0 && d[5]==5;
        for(int n:new int[]{128,256,512,1024}) {
            float[] a=new float[2*n+1];
            a[2*n]=7;
            assert nRender(1,n,new float[2*n-1])==-1;
            assert nRender(2,n,a)==-4;
            assert nRender(1,n,a)==n && a[2*n]==7;
            long[] times=new long[9];
            for(int j=0;j<times.length;j++) {
                long t=System.nanoTime();
                for(int i=0;i<50000;i++) {
                    if(nRender(1,n,a)!=n || nDiag(1,d)!=0)throw new AssertionError();
                }
                times[j]=(System.nanoTime()-t)/50000;
            }
            java.util.Arrays.sort(times);
            System.out.printf("%d frames, median %d ns/render+diag%n",n,times[4]);
        }
    }
}
JAVA
javac -d generated/jni generated/jni/Bridge.java
java -Xint -ea -cp generated/jni org.mwave.seqtik.lab.Bridge "$PWD/generated/jni/test.so"
