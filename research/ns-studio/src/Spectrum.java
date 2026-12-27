// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

/** Volatile single-slot handoff. No files, locks or allocations on the audio thread. */
final class Spectrum {
    private final float[] history=new float[4096],snapshot=new float[4096];
    private int pos;
    private volatile boolean pending;
    final float[] bands=new float[64];
    void feed(short[] samples,boolean publish){
        for(int i=0;i<samples.length;i+=2)history[pos++ & 4095]=(samples[i]+samples[i+1])/65536f;
        if(!publish||pending)return;
        int offset=pos&4095;
        System.arraycopy(history,offset,snapshot,0,4096-offset);
        System.arraycopy(history,0,snapshot,4096-offset,offset);
        pending=true;
    }
    void update(){
        if(!pending)return;
        for(int b=0;b<64;b++){
            double omega=2*Math.PI*20*Math.pow(1000,b/63.0)/44100;
            double coef=2*Math.cos(omega),a=0,q=0;
            for(int j=0;j<4096;j++){
                double v=snapshot[j]*(1-Math.abs(j-2048)/2048.0)+coef*a-q;
                q=a;a=v;
            }
            double power=Math.max(1e-10,(a*a+q*q-coef*a*q)/(1024*1024));
            bands[b]=(float)Math.max(0,Math.min(1,1+Math.log10(power)/7));
        }
        pending=false;
    }
}
