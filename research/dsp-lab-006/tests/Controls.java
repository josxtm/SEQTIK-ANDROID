// SPDX-License-Identifier: GPL-3.0-only
import java.nio.*;
import static org.mwave.seqtik.lab006.LabBridge.*;

public final class Controls {
    private static int checked;
    private static void eq(long a,long b) {
        if (a!=b) throw new AssertionError(checked+" expected "+a+" got "+b);
        checked++;
    }
    private static ByteBuffer direct(int size) {
        return ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder());
    }
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        eq(BAD,open(1,44100,0));
        eq(BAD,open(2,48000,0));
        eq(BAD,open(4,44100,1));
        long[] h=new long[4];
        for (int i=0;i<4;i++) {
            int k=i+2;
            h[i]=open(k,44100,0);
            eq(k,provider(h[i]));
            eq(BAD,close(h[i],k+1));
            eq(BAD,noteOn(h[i],k,-1,50));
            eq(BAD,noteOn(h[i],k,50,128));
            eq(OK,noteOn(h[i],k,60,99));
        }
        eq(SEALED,arm(h)); stop();
        eq(0,meter(0)); eq(0,meter(1)); eq(BAD,meter(6));
        eq(BUSY,open(5,44100,0));
        eq(BUSY,noteOn(h[0],BASS303,60,100));
        eq(OK,noteOn(h[0],BASS303,72,100));
        eq(OK,noteOff(h[0],BASS303,60));
        eq(BAD,noteOff(h[0],BASS303,60));
        eq(OK,noteOff(h[0],BASS303,72));
        eq(OK,setE(h[0],BASS303,11,127));
        eq(BAD,setE(h[0],BASS303,5,2));
        eq(OK,setE(h[1],PROPHET,2,-24));
        eq(BAD,setE(h[1],PROPHET,2,-25));
        eq(UNSUPPORTED,setE(h[2],CZ1,0,0));
        eq(OK,setE(h[3],SLOOP,0,-384));
        eq(BAD,setE(h[3],SLOOP,1,8));
        ByteBuffer b=direct(8192);
        for(int i=0;i<b.capacity();i++) b.put(i,(byte)0x5a);
        for(int f=32;f<=1024;f+=32) eq((f+255)/256+3*f/32,probe(h,b,f));
        for(int f:new int[]{-1,0,1,31,33,1025,Integer.MAX_VALUE}) eq(BAD,probe(h,b,f));
        eq(BAD,probe(new long[]{h[0],h[0]},b,128));
        eq(BAD,probe(new long[0],b,128));
        eq(BAD,probe(new long[5],b,128));
        eq(BAD,probe(null,b,128));
        eq(BAD,probe(h,null,128));
        eq(BAD,probe(h,ByteBuffer.allocate(1024),128));
        eq(BAD,probe(h,b.asReadOnlyBuffer().order(ByteOrder.nativeOrder()),128));
        eq(BAD,probe(h,direct(1023),128));
        b.position(1);
        eq(BAD,probe(h,b,128));
        eq(BAD,probe(h,b.slice().order(ByteOrder.nativeOrder()),128));
        b.position(0); b.limit(1023);
        eq(BAD,probe(h,b,128));
        b.clear();
        b.order(ByteOrder.nativeOrder()==ByteOrder.BIG_ENDIAN?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN);
        eq(BAD,probe(h,b,128));
        b.order(ByteOrder.nativeOrder());
        int[] denied=new int[4];
        Thread other=new Thread(()->{
            denied[0]=provider(h[1]);
            denied[1]=close(h[2],CZ1);
            denied[2]=probe(h,b,128);
            denied[3]=(int)open(2,44100,0);
        });
        other.start();other.join();
        for(int result:denied) eq(OWNER,result);
        for(int i=0;i<b.capacity();i++) if(b.get(i)!=0x5a) throw new AssertionError("write");
        for(int i=0;i<4;i++) {
            eq(OK,release(h[i],i+2));
            eq(OK,close(h[i],i+2));
            eq(CLOSED,close(h[i],i+2));
        }
        long next=open(2,44100,0);
        eq(CLOSED,provider(h[0]));
        eq(CLOSED,probe(new long[]{next,h[0]},b,128));
        eq(OK,close(next,2));
        System.out.println("PASS JVM -Xcheck:jni controls="+checked+" sentinel unchanged=8192 bytes");
    }
}
