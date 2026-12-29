// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

/** One UI producer and one owner. A full ring fails the whole run. */
final class Commands {
    private final int[] data=new int[256*4];
    private volatile int head,tail;
    boolean offer(int op,int k,int a,int b) {
        int t=tail;
        if (t-head>=256) return false;
        int i=(t&255)*4;
        data[i]=op; data[i+1]=k; data[i+2]=a; data[i+3]=b;
        tail=t+1;
        return true;
    }
    int drain(Rack rack) {
        int end=tail, size=end-head;
        while (head!=end) {
            int i=(head&255)*4;
            rack.event(data[i],data[i+1],data[i+2],data[i+3]);
            head++;
        }
        return size;
    }
}
