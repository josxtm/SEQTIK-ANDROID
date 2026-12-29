package org.mwave.seqtik.nativeprobe;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
/** Source-only: no static loader or runtime admission. One render thread. */
public final class NativeSynth {
    private NativeSynth() {}
    public static native int boot();
    public static native int select(int part,int engine,int preset);
    public static native int ready(int part);
    public static native int setE(int part,int index,int value);
    public static native int noteOn(int part,int note,int velocity);
    public static native int noteOff(int part,int note);
    /** Direct ByteBuffer, native order, start at byte zero, at least 8*frames bytes. */
    public static int render(ByteBuffer dst,int frames) {
        if(dst==null || frames<1 || frames>1024 || !dst.isDirect() || dst.isReadOnly() ||
                dst.order()!=ByteOrder.nativeOrder() || dst.position()!=0 || dst.limit()<8L*frames) return -1;
        return render0(dst,frames);
    }
    private static native int render0(ByteBuffer dst,int frames);
    public static native int release();
    public static native int close();
}
