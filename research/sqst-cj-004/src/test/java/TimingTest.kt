package org.mwave.seqtik.lab

import org.junit.Assert.*
import org.junit.Test

class TimingTest {
    @Test fun startupAndSteadyCounters() {
        for (block in blocks) {
            val t = Timing(block)
            val d = longArrayOf(0,0,0,800000,900000,35)
            t.record(0, 0, 264130000, 281780000, d, 0)
            assertEquals(0L,t.samples)
            assertTrue(t.summary(300000000,3).contains("calentamiento"))
            val start = 2_000_000_000L
            val period = block * 1_000_000_000L / RATE
            t.record(RATE.toLong(),start,1_000_000,start+period,d,3)
            val text = t.summary(start+period,5)
            assertTrue(text, text.contains("44100 f/s"))
            assertTrue(text, text.contains("U +2"))
            assertTrue(text, text.contains("SoC 800.0 (35.0 llamadas) · PCM 100.0 · puente 100.0"))
            assertEquals(0L,t.late)
            t.record(RATE.toLong()+block,start+period,period+1,start+2*period+1,d,5)
            assertEquals(1L,t.late)
            assertEquals(2L,t.samples)
        }
    }
    @Test fun sustainedDeficitDoesNotLookRealtime() {
        val t = Timing(128)
        val d = longArrayOf(0,0,0,10600000,10650000,35)
        repeat(5000) {
            val start = it*11460000L
            t.record(RATE+128L*it,start,10680000,start+11460000,d,197)
        }
        val text = t.summary(5000*11460000L,394)
        assertTrue(text,text.contains("11169 f/s · render 11985 f/s · tarde 5000/5000 · U +197"))
    }
}
