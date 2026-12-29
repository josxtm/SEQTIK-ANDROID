// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.io.*;
import java.nio.*;
import java.security.*;
import org.mwave.seqtik.lab006.LabBridge;
import static org.mwave.seqtik.lab007.Rack.*;

/** No arm token, render or output during the ART control check. */
final class Admission {
    static final String HASH="7b5d0ff78d87f9f9ad72cef989418ec087dca3d5f799a7cbe6175e321fb528d5";
    static void verify(File file) throws Exception {
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try (InputStream in=new FileInputStream(file)) {
            byte[] buf=new byte[8192];
            int n;
            while ((n=in.read(buf))!=-1) sha.update(buf,0,n);
        }
        byte[] value=sha.digest();
        for (int i=0;i<32;i++)
            if ((value[i]&255)!=Integer.parseInt(HASH.substring(i*2,i*2+2),16))
                throw new SecurityException("SHA-256");
    }
    static void exercise() throws Exception {
        LabBridge.stop();
        expect(LabBridge.open(1,44100,0),-1);
        expect(LabBridge.open(2,48000,0),-1);
        expect(LabBridge.open(3,44100,1),-1);
        ByteBuffer b=buffer(1024);
        for (int i=0;i<b.capacity();i++) b.put(i,(byte)90);
        long old;
        try (Rack r=new Rack(0)) {
            r.open();
            long[] h=r.handles;
            old=h[0];
            expect(LabBridge.arm(h),LabBridge.SEALED);
            expect(LabBridge.open(2,44100,0),LabBridge.BUSY);
            expect(LabBridge.close(old,5),LabBridge.BAD);
            int[] cross={0};
            Thread other=new Thread(()->cross[0]=LabBridge.provider(h[0]));
            other.start(); other.join();
            expect(cross[0],LabBridge.OWNER);
            for (int f:new int[]{128,256,1024}) r.probe(b,f);
            expect(LabBridge.probe(new long[]{old,old},b,128),-1);
            expect(LabBridge.probe(h,b,33),-1);
            expect(LabBridge.probe(h,buffer(127),128),-1);
            expect(LabBridge.probe(h,b.asReadOnlyBuffer().order(ByteOrder.nativeOrder()),128),-1);
            ((Buffer)b).position(1);
            expect(LabBridge.probe(h,b.slice().order(ByteOrder.nativeOrder()),128),-1);
            ((Buffer)b).clear();
            for (int i=0;i<b.capacity();i++) expect(b.get(i),90);
            for (int j=0;j<4;j++) {
                int k=r.keys[j];
                expect(LabBridge.noteOn(h[j],k,0,99),-1);
                for (int i=0;i<INIT[k].length;i++) {
                    r.event(SET,k,i,min(k,i));
                    r.event(SET,k,i,max(k,i));
                    expect(LabBridge.setE(h[j],k,i,max(k,i)+1),-1);
                    r.event(SET,k,i,INIT[k][i]);
                }
                r.event(ON,k,60,99);
                if (k==2) {
                    expect(LabBridge.noteOn(old,2,60,99),LabBridge.BUSY);
                    r.event(ON,2,72,100);
                }
                r.event(OFF,k,60,0);
                if (k==2) r.event(OFF,2,72,0);
            }
            expect(LabBridge.setE(h[3],4,0,0),LabBridge.UNSUPPORTED);
        }
        expect(LabBridge.provider(old),LabBridge.CLOSED);
        for (int key:ORDER) {
            long[] parts=new long[4];
            try {
                for (int i=0;i<4;i++) {
                    parts[i]=LabBridge.open(key,44100,0);
                    expect(LabBridge.provider(parts[i]),key);
                    expect(LabBridge.noteOn(parts[i],key,60,99),0);
                }
                expect(LabBridge.release(parts[0],key),0);
                for (int i=1;i<4;i++) expect(LabBridge.noteOff(parts[i],key,60),0);
            } finally {
                for (long h:parts) if (h>0) expect(LabBridge.close(h,key),0);
            }
        }
        expect(LabBridge.probe(new long[]{old},b,128),LabBridge.CLOSED);
    }
}
