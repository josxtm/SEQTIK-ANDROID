// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.util.Arrays;
import java.util.Locale;

/** Published observations, not generated signal. Each window is the peak of
 * the real 4096 frames inspected on the output owner; holds retain only
 * previously measured maxima for at most a second. */
final class MeterTelemetry {
    static final int LANES=CoreLimits.TRACKS,LEFT=LANES,RIGHT=LANES+1,CHANNELS=LANES+2;
    static final long FRESH_MS=1000,HOLD_MS=1000;
    enum State{UNAVAILABLE,SILENT,ACTIVE}
    record Reading(float value,float peak) {
        State state(){return !Float.isFinite(value)||value<0?State.UNAVAILABLE:value==0?State.SILENT:State.ACTIVE;}
        static Reading absent(){return new Reading(-1,-1);}
    }
    static final class Frame{
        final long when;
        final boolean clipped;
        private final float[] values,holds;
        Frame(long when,float[] values,float[] holds,boolean clipped){
            this.when=when;this.clipped=clipped;this.values=values.clone();this.holds=holds.clone();
        }
        boolean fresh(long now){return now>=when&&now-when<=FRESH_MS;}
        Reading channel(int i){return i>=0&&i<CHANNELS?new Reading(values[i],holds[i]):Reading.absent();}
    }
    static final class Recorder{
        private final float[] holds=new float[CHANNELS];
        private final long[] holdTime=new long[CHANNELS];
        Recorder(){clear();}
        void clear(){Arrays.fill(holds,-1);Arrays.fill(holdTime,0);}
        Frame capture(long now,float[] lanes,double left,double right,boolean clipped){
            float[] values=new float[CHANNELS];
            Arrays.fill(values,-1);
            System.arraycopy(lanes,0,values,0,Math.min(LANES,lanes.length));
            values[LEFT]=(float)left;values[RIGHT]=(float)right;
            for(int i=0;i<CHANNELS;i++){
                float value=values[i];
                if(!Float.isFinite(value)||value<0){values[i]=-1;holds[i]=-1;holdTime[i]=now;}
                else if(holds[i]<0||value>=holds[i]||now<holdTime[i]||now-holdTime[i]>=HOLD_MS){
                    holds[i]=value;holdTime[i]=now;
                }
            }
            return new Frame(now,values,holds,clipped);
        }
    }
    static String decibels(float v){
        if(!Float.isFinite(v)||v<0)return "N/D";
        if(v==0)return "−∞";
        return String.format(Locale.ROOT,"%+.0f",20*Math.log10(v));
    }
    /** 60dB logarithmic visual scale. Levels above reference remain readable
     * numerically; only the bar geometry clamps to its track rectangle. */
    static float fraction(float value){
        return !Float.isFinite(value)||value<=0?0:
            (float)Math.max(0,Math.min(1,(20*Math.log10(value)+60)/60));
    }
    static float dbFraction(int db){return Math.max(0,Math.min(1,(db+60)/60f));}
}
