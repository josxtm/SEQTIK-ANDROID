// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.util.Arrays;
import java.util.Locale;
import org.mwave.seqtik.lab006.LabBridge;

final class Metrics {
    final int frames;
    final long budget;
    final boolean timed;
    private final long[] dsp,total;
    private long started,begin;
    volatile long blocks,misses,maxNs,latestNs;
    volatile int count,underruns,route,capacity,events,expiredOff,thermal=-1;
    volatile long pss0,pss1;
    volatile int dropped,rejected,invalid,partial;
    volatile String summary="";
    final int[] meters=new int[6];
    double sum,squares;
    private long first,last;
    Metrics(int frames,boolean timed) {
        if (frames!=128 && frames!=256) throw new IllegalArgumentException();
        this.frames=frames;
        this.timed=timed;
        budget=1000000000L*frames/44100;
        dsp=new long[44100*900/frames+2048];
        total=new long[dsp.length];
    }
    void readMeters() {
        for (int k=0;k<6;k++) {
            int m=LabBridge.meter(k);
            if (m<0) throw new IllegalStateException("Meter "+m);
            meters[k]=m;
        }
    }
    boolean record(long start,long nanos,long end) {
        if (blocks==0) started=start;
        long before=blocks*frames;
        blocks++;
        latestNs=end-start;
        if (timed && (start-started<30000000000L || before<30L*44100)) return false;
        int n=count;
        if (n==0) { begin=start; first=before; }
        if (n==total.length) throw new IllegalStateException("Tiempo");
        dsp[n]=nanos;
        total[n]=latestNs;
        maxNs=Math.max(maxNs,latestNs);
        if (latestNs>budget) misses++;
        last=end; count=n+1;
        return timed && count*(long)frames>=26460000L && end-begin>=600000000000L;
    }
    static long p99(long[] a,int n) {
        if (n==0) return -1;
        Arrays.sort(a,0,n);
        return a[(99*n+99)/100-1];
    }
    void finish() {
        long size=blocks*frames;
        summary=String.format(Locale.ROOT,
            "N %d · %.3f s · fase %d · p99 DSP / total %d / %d ns · máx %d ns · fuera %d\n"+
            "RMS %.7f · DC %.7f · ruta %d · búfer %d · parciales %d · térmica %d · PSS %d → %d KiB",
            count,count==0?0:(last-begin)/1e9,first%Sequence.PERIOD,
            p99(dsp,count),p99(total,count),maxNs,misses,
            size==0 ? 0 : Math.sqrt(squares/size),size==0 ? 0 : sum/size,
            route,capacity,partial,thermal,pss0,pss1);
    }
}
