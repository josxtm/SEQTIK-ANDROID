// SPDX-License-Identifier: GPL-3.0-only
import static org.mwave.seqtik.nativeprobe.NativeSynth.*;
public final class Controls {
    private static int checks;
    private static void expect(int want, int got) {
        checks++;
        if (want != got) throw new AssertionError(checks + ": expected " + want + ", got " + got);
    }
    public static void main(String[] args) {
        System.load(args[0]);
        expect(-5, ready(0));
        expect(0, boot());
        expect(-5, boot());
        expect(-1, select(-1,303,0));
        expect(-1, select(4,303,0));
        expect(-1, select(0,303,1));
        expect(-1, select(0,0,0));
        expect(-2, ready(0));
        for (int p = 0; p < 4; ++p) {
            expect(0, select(p,303,0));
            expect(0, ready(p));
            int[] max = {127,127,127,127,127,1,127,127,127,2,127,127};
            for (int i = 0; i < 12; ++i) {
                expect(0, setE(p,i,0));
                expect(0, setE(p,i,max[i]));
                expect(-1, setE(p,i,-1));
                expect(-1, setE(p,i,max[i]+1));
            }
            expect(-1, setE(p,-1,0));
            expect(-1, setE(p,12,0));
            expect(-1, noteOn(p,-1,127));
            expect(-1, noteOn(p,60,0));
            expect(0, noteOn(p,60,99));
            expect(-3, noteOn(p,60,100));
            expect(0, noteOn(p,72,100));
            expect(0, noteOff(p,60));
            expect(-1, noteOff(p,60));
            expect(-3, select(p,303,0));
        }
        expect(0, release());
        expect(-1, noteOff(0,72));
        expect(0, close());
        expect(-5, boot());
        expect(-5, close());
        System.out.println("PASS JVM JNI: " + checks + " checks, 8 control methods");
    }
}
