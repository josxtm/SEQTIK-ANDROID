// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.util.Arrays;

/** Capture destinations at touch-down. Coalesce fingers independently per part. */
final class Touches {
    interface Sink { void send(int op,int key,int a,int b); }
    private final int[] note=new int[32],mask=new int[32];
    Touches() { Arrays.fill(note,-1); }
    void begin(int id,int key,boolean layers) {
        mask[id]=layers?0x3c:(1<<key);
    }
    boolean down(int k,int n) {
        for (int i=0;i<32;i++) if ((mask[i]&(1<<k))!=0 && note[i]==n) return true;
        return false;
    }
    void change(int id,int n,int velocity,Sink sink) {
        if (id<0 || id>=32 || note[id]==n) return;
        int old=note[id];
        note[id]=-1;
        if (sink==null) return;
        for (int k:Rack.ORDER) if ((mask[id]&(1<<k))!=0) {
            // On before off preserves 303 slide across adjacent keys.
            if (n>0 && !down(k,n)) sink.send(Rack.ON,k,n,velocity);
            if (old>0 && !down(k,old)) sink.send(Rack.OFF,k,old,0);
        }
        note[id]=n;
    }
    void clear(Sink sink) {
        for (int i=0;i<32;i++) change(i,-1,0,sink);
        Arrays.fill(mask,0);
    }
}
