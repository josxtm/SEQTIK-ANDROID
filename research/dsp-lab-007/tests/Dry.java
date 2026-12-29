// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.io.*;
import java.util.*;
import static org.mwave.seqtik.lab007.Rack.*;

public final class Dry {
    private static int checks;
    static void check(boolean ok) {
        checks++;
        if (!ok) throw new AssertionError(checks);
    }
    private static void hands() {
        Touches t=new Touches();
        List<String> got=new ArrayList<>();
        Touches.Sink sink=(op,k,a,b)->got.add(op+"-"+k+"-"+a+"-"+b);
        t.begin(4,2,false); t.change(4,60,99,sink);
        t.begin(7,2,false); t.change(7,60,100,sink);
        t.change(4,-1,0,sink);
        check(got.size()==1 && t.down(2,60));
        t.change(7,72,100,sink); t.clear(sink);
        check(got.equals(Arrays.asList("1-2-60-99","1-2-72-100","2-2-60-0","2-2-72-0")));
        got.clear();
        t.begin(0,5,true); t.change(0,42,99,sink);
        t.begin(1,3,false); t.change(1,42,99,sink);
        t.change(0,-1,0,sink);
        check(got.size()==7 && t.down(3,42) && !t.down(2,42));
        t.clear(sink);
        check(got.size()==8 && !t.down(3,42));
        for (int i=0;i<4;i++) check(got.get(i).equals("1-"+ORDER[i]+"-42-99"));
    }
    private static void commands() throws Exception {
        Commands q=new Commands();
        try (Rack r=new Rack(0)) {
            r.open();
            for (int i=0;i<256;i++) check(q.offer(SET,2,0,i%128));
            check(!q.offer(OFF,2,60,0));
            check(q.drain(r)==256 && q.drain(r)==0);
            for (int k:ORDER) {
                r.event(ON,k,60,99);
                r.event(MUTE,k,1,0);
                r.event(ON,k,60,99);
                r.event(OFF,k,60,0);
                r.event(MUTE,k,0,0);
                r.event(ON,k,60,100);
                r.event(OFF,k,60,0);
            }
            try { r.event(SET,4,0,1); throw new AssertionError(); }
            catch (IllegalArgumentException ok) { checks++; }
            Thread producer=new Thread(()->{
                for (int i=0;i<5000;i++) {
                    while (!q.offer(ON,2,61,100)) Thread.yield();
                    while (!q.offer(OFF,2,61,0)) Thread.yield();
                }
            });
            producer.setDaemon(true);
            producer.start();
            int n=0;
            while (producer.isAlive()) n+=q.drain(r);
            producer.join();
            check(n+q.drain(r)==10000 && r.expiredOff==0);
        }
    }
    private static void campaign(String path) throws Exception {
        Sequence plan=new Sequence(new FileInputStream(path));
        int scenarios=0;
        for (int f:new int[]{128,256}) {
            for (int k:new int[]{2,5,3,4,0}) {
                try (Rack r=new Rack(k)) {
                    r.open();
                    r.probe(buffer(f),f);
                    int n=0;
                    for (int frame=0;frame<3*Sequence.PERIOD;frame+=f) n+=plan.apply(frame,k,r);
                    check(n==3*(k==0?16:4));
                    check(r.expiredOff==0);
                    scenarios++;
                }
            }
            // Synthetic clock values only. No timing claims.
            Metrics m=new Metrics(f,true);
            long start=0;
            for (long block=0;block<300000;block++) {
                start=block*f*1000000000L/44100;
                if (m.record(start,123,start+321)) break;
            }
            check(start>=630000000000L && m.count*(long)f>=26460000L);
            check(m.count<m.blocks && m.misses==0 && m.maxNs==321);
            m.finish();
            check(m.summary.contains("123 / 321"));
        }
        check(scenarios==10);
        long[] a=new long[101];
        for (int i=0;i<101;i++) a[i]=101-i;
        check(Metrics.p99(a,101)==100 && Metrics.p99(a,0)==-1);
        Metrics m=new Metrics(128,false);
        m.record(0,3,m.budget);
        m.record(1,3,m.budget+2);
        check(m.misses==1);
    }
    private static void revocation() throws Exception {
        // Count handoffs only. Null tokens, no PCM or output API.
        final int[] counts=new int[2];
        OutputGate gate=new OutputGate() {
            int submit(java.nio.ByteBuffer unused) { return ++counts[0]; }
            void cut(String why) { counts[1]++; }
        };
        check(gate.write(null)==1);
        Thread ui=new Thread(()->gate.stop("test"));
        ui.start(); ui.join();
        check(gate.write(null)==-1 && gate.cancelled);
        gate.stop("again");
        check(counts[0]==1 && counts[1]==1);
    }
    public static void main(String[] args) throws Exception {
        Admission.verify(new File(args[0]));
        try { Admission.verify(new File(args[1])); throw new AssertionError(); }
        catch (SecurityException ok) { checks++; }
        System.load(args[2]);  // guarded Linux test double only
        Admission.exercise();
        System.out.println("PASS guarded JNI controls and hash rejection, 23 parameters, CZ locked");
        hands(); commands(); revocation(); campaign(args[3]);
        System.out.println("PASS "+checks+" host assertions, layered gestures, queue and 10000 cross-thread commands");
        System.out.println("PASS 10 dry control plans x 3 cycles, synthetic timestamps only; no ART or render");
    }
}
