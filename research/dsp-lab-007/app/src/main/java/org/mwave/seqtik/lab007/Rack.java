// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.mwave.seqtik.lab006.LabBridge;

/** All handle operations occur on one platform thread. */
final class Rack implements AutoCloseable {
    static final int[] ORDER={2,5,3,4};
    static final String[] NAME={"MIX4","","BASS303","Prophet","CZ-1","SLOOP"};
    static final String[][] LABEL={{},{},
        {"Cutoff","Reso","EnvMod","Decay","Accent","Wave","Tune","Volume","Drive","DrvTyp","Slide","AccDec"},
        {"Cutoff","Reso","Freq A","Freq B","PW A","PW B","Level A","Level B"},
        {},{"Tune /16","Decay","Crush"}};
    static final int[][] INIT={{},{},{64,64,64,64,64,0,64,96,0,1,21,7},
        {0,0,0,0,0,0,0,0},{},{0,4,0}};
    static int max(int k,int i) {
        if (k==2) return i==5 ? 1 : i==9 ? 2 : 127;
        if (k==3) return i==2 || i==3 ? 24 : 63;
        return i==0 ? 384 : i==1 ? 7 : 255;
    }
    static int min(int k,int i) { return k==3 || (k==5 && i==0) ? -max(k,i) : 0; }
    static final int ON=1, OFF=2, SET=3, RELEASE=4, MUTE=5;
    final int[] keys;
    final long[] handles;
    private final long[] id=new long[6];
    private final boolean[][] held=new boolean[6][128];
    private final boolean[] muted=new boolean[6];
    int expiredOff;
    static void expect(long got,long want) {
        if (got!=want) throw new IllegalStateException("JNI "+got+" / esperado "+want);
    }
    static ByteBuffer buffer(int n) { return ByteBuffer.allocateDirect(8*n).order(ByteOrder.nativeOrder()); }
    Rack(int profile) {
        if (profile!=0 && (profile<2 || profile>5)) throw new IllegalArgumentException();
        keys=profile==0 ? ORDER.clone() : new int[]{profile};
        handles=new long[keys.length];
    }
    void open() {
        for (int i=0;i<keys.length;i++) {
            int k=keys[i];
            long h=LabBridge.open(k,44100,0);
            if (h<=0) throw new IllegalStateException("Open "+h);
            handles[i]=id[k]=h;
            expect(LabBridge.provider(h),k);
        }
    }
    void probe(ByteBuffer b,int frames) {
        int calls=0;
        for (int k:keys) calls+=k==2 ? (frames+255)/256 : frames/32;
        expect(LabBridge.probe(handles,b,frames),calls);
    }
    void event(int op,int k,int a,int b) {
        if (k<2 || k>5 || id[k]==0) throw new IllegalArgumentException("Parte");
        long h=id[k];
        switch (op) {
        case ON:
            if (muted[k]) return;
            if (held[k][a]) throw new IllegalStateException("Nota duplicada");
            expect(LabBridge.noteOn(h,k,a,b),0);
            held[k][a]=true;
            break;
        case OFF:
            if (!held[k][a]) return;
            int rc=LabBridge.noteOff(h,k,a);
            // Percussion may have ended or a polyphonic voice may have been stolen.
            if (rc==LabBridge.BAD && k!=2) expiredOff++;
            else expect(rc,0);
            held[k][a]=false;
            break;
        case SET:
            if (a<0 || a>=LABEL[k].length || b<min(k,a) || b>max(k,a))
                throw new IllegalArgumentException("Parámetro");
            expect(LabBridge.setE(h,k,a,b),0);
            break;
        case MUTE:
            muted[k]=a!=0;
            if (!muted[k]) break;
            // fall through
        case RELEASE:
            expect(LabBridge.release(h,k),0);
            java.util.Arrays.fill(held[k],false);
            break;
        default: throw new IllegalArgumentException("Evento");
        }
    }
    public void close() {
        int result=0;
        for (int k:keys) if (id[k]>0) {
            int a=LabBridge.release(id[k],k), b=LabBridge.close(id[k],k);
            id[k]=0;
            if (a!=0 || b!=0) result=a!=0?a:b;
        }
        expect(result,0);
    }
}
