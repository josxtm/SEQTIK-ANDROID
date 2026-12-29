// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** Render-owner watchdog: three consecutive mean deadline misses in
 * 64-block windows stop the experimental session. No fabricated CPU reading.
 * Excludes AudioTrack blocking and wall-clock pauses. */
final class Dsp008Budget {
    static final long DEADLINE_NS=128_000_000_000L/44100;
    private long sum;private int blocks,badWindows;
    boolean block(long ns){
        if(ns<0||ns>10_000_000_000L)return false;
        sum+=ns;
        if(++blocks==64){
            badWindows=sum>64*DEADLINE_NS?badWindows+1:0;
            blocks=0;sum=0;
        }
        return badWindows<3;
    }
    void reset(){sum=0;blocks=0;badWindows=0;}
}
