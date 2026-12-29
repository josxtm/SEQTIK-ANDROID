// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab006;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Explicitly loaded by a private laboratory host only. No default provider or player. */
public final class LabBridge {
    private LabBridge() {}
    public static final int BASS303=2, PROPHET=3, CZ1=4, SLOOP=5;
    public static final int OK=0, BAD=-1, BUSY=-3, UNSUPPORTED=-4, CLOSED=-5,
        OWNER=-6, SEALED=-7, RESOURCE=-8, FAULT=-9;
    public static native long open(int provider, int rate, int preset);
    public static native int provider(long handle);
    private static native int command(long handle, int provider, int operation, int a, int b);
    public static int setE(long h, int key, int index, int value) {
        return command(h,key,1,index,value);
    }
    public static int noteOn(long h, int key, int note, int velocity) {
        return command(h,key,2,note,velocity);
    }
    public static int noteOff(long h, int key, int note) {
        return command(h,key,3,note,0);
    }
    public static int release(long h,int key) { return command(h,key,4,0,0); }
    public static int close(long h,int key) { return command(h,key,5,0,0); }

    private static boolean valid(long[] ids,ByteBuffer target,int frames) {
        return ids!=null && ids.length>=1 && ids.length<=4 &&
            frames>=32 && frames<=1024 && frames%32==0 &&
            target!=null && target.isDirect() && !target.isReadOnly() &&
            target.order()==ByteOrder.nativeOrder() && target.position()==0 &&
            target.limit()>=8*frames;
    }
    /** Returns the number of internal calls planned. Does not advance DSP or write. */
    public static int probe(long[] ids,ByteBuffer target,int frames) {
        return valid(ids,target,frames) ? probe0(ids,target,frames) : BAD;
    }
    private static native int probe0(long[] ids, ByteBuffer dst, int frames);
    private static native int render0(long[] ids, ByteBuffer dst, int frames);
    private static native int arm0(long[] ids);
    private static native void stop0();
    public static synchronized int arm(long[] ids) { return arm0(ids); }
    public static synchronized void stop() {
        stop0();
        TabletConsent.invalidate();
    }
    /** 0 = mix peak ppm, 1 = fault source, 2..5 = part peaks ppm. Owner only. */
    public static native int meter(int key);
    /** Only OK commits a block. Discard all other results, including exceptions. */
    public static int render(long[] ids,ByteBuffer target,int frames) {
        // JNI calls valid before acquiring any writable address.
        return render0(ids,target,frames);
    }
}
