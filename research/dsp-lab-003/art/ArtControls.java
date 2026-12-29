// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab003;

import org.mwave.seqtik.nativeprobe.NativeSynth;

/**
 * Dormant source for a future, explicitly admitted, single-threaded tablet run.
 * The caller must attest the process and load the pinned DSO first. No loader here.
 * No ByteBuffer, render entry, playback engine or file access.
 */
public final class ArtControls {
    private int count;
    private static final int[] MAX = {127,127,127,127,127,1,127,127,127,2,127,127};
    private static final int[] INIT = {64,64,64,64,64,0,64,96,0,1,21,7};

    private void check(int want, int got) {
        count++;
        if (want != got) throw new IllegalStateException(
            "control " + count + " expected " + want + " got " + got);
    }

    private int probe() {
        check(-5, NativeSynth.ready(0));
        check(0, NativeSynth.boot());
        try {
            check(-5, NativeSynth.boot());
            check(-1, NativeSynth.select(-1,303,0));
            check(-1, NativeSynth.select(4,303,0));
            check(-1, NativeSynth.select(0,0,0));
            check(-1, NativeSynth.select(0,303,1));
            for (int p = 0; p < 4; p++) {
                check(-2, NativeSynth.ready(p));
                check(0, NativeSynth.select(p,303,0));
                check(0, NativeSynth.ready(p));
                for (int i = 0; i < MAX.length; i++) {
                    check(-1, NativeSynth.setE(p,i,-1));
                    check(0, NativeSynth.setE(p,i,0));
                    check(0, NativeSynth.setE(p,i,MAX[i]));
                    check(-1, NativeSynth.setE(p,i,MAX[i]+1));
                    check(0, NativeSynth.setE(p,i,INIT[i]));
                }
                check(-1, NativeSynth.setE(p,12,0));
                check(-1, NativeSynth.noteOn(p,60,0));
                check(0, NativeSynth.noteOn(p,60,99));
                check(-3, NativeSynth.noteOn(p,60,100));
                check(0, NativeSynth.noteOn(p,72,100));
                check(0, NativeSynth.noteOff(p,60));
                check(-1, NativeSynth.noteOff(p,60));
                check(-3, NativeSynth.select(p,303,0));
            }
            check(0, NativeSynth.release());
            for (int p = 0; p < 4; p++) check(-1, NativeSynth.noteOff(p,72));
        } finally {
            check(0, NativeSynth.close());
        }
        check(-5, NativeSynth.boot());
        check(-5, NativeSynth.close());
        return count;
    }

    public static int runOnceAfterAdmission() {
        return new ArtControls().probe();
    }
}
