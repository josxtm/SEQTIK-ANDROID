// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

/** Volatile single-slot handoff. No files, locks or allocations on the audio thread.
 * Analyse both channels independently so anti-phase stereo cannot cancel in a
 * mono average. Values are measured from final PCM, never note/event metadata. */
final class Spectrum {
    private final float[][] history={new float[4096],new float[4096]},
        snapshot={new float[4096],new float[4096]};
    private int pos;
    private volatile boolean pending;
    final float[] bands=new float[64];
    void feed(short[] samples,boolean publish){
        for(int i=0;i<samples.length;i+=2){
            int at=pos++ & 4095;
            history[0][at]=samples[i]/32768f;history[1][at]=samples[i+1]/32768f;
        }
        if(!publish||pending)return;
        int offset=pos&4095;
        for(int channel=0;channel<2;channel++){
            System.arraycopy(history[channel],offset,snapshot[channel],0,4096-offset);
            System.arraycopy(history[channel],0,snapshot[channel],4096-offset,offset);
        }
        pending=true;
    }
    void update(){
        if(!pending)return;
        for(int b=0;b<64;b++){
            double omega=2*Math.PI*20*Math.pow(1000,b/63.0)/44100;
            double coef=2*Math.cos(omega),power=0;
            for(int channel=0;channel<2;channel++){
                double a=0,q=0;
                for(int j=0;j<4096;j++){
                    double v=snapshot[channel][j]*(1-Math.abs(j-2048)/2048.0)+coef*a-q;
                    q=a;a=v;
                }
                power+=a*a+q*q-coef*a*q;
            }
            power=Math.max(1e-10,power/(2.0*1024*1024));
            bands[b]=(float)Math.max(0,Math.min(1,1+Math.log10(power)/7));
        }
        pending=false;
    }
}
