package org.mwave.seqtik.lab

import DeliveryStatus
import Layout
import Window
import H06
import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.Rational
import java.io.ByteArrayInputStream

class InstrumentTest {
    @Test fun lengthsAndDigest() {
        for (size in listOf(0, FW_BYTES-1, FW_BYTES, FW_BYTES+1))
            assertThrows(IllegalArgumentException::class.java) { firmware(ByteArrayInputStream(ByteArray(size))) }
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", digest(byteArrayOf()))
    }
    @Test fun admissionAndCleanup() {
        val c = contract(1, 128)
        var calls = 0
        val factory = LabFactory(ByteArray(FW_BYTES)) { calls++; error("denied") }
        assertThrows(IllegalArgumentException::class.java) { factory.open(c.copy(instanceId = "other")) }
        assertThrows(IllegalArgumentException::class.java) {
            factory.open(c.copy(admission = c.admission.copy(revision = "other")))
        }
        assertEquals(0, calls)
        repeat(2) { assertThrows(IllegalStateException::class.java) { factory.open(c) } }
        assertEquals(2, calls)
        assertThrows(IllegalArgumentException::class.java) { LabFactory(ByteArray(FW_BYTES)) {}.open(c) }
    }
    @Test fun frameContract() {
        for (n in blocks) {
            val c = contract(3, n)
            assertEquals(H06.firmwareSha, c.admission.firmware.sha256)
            assertEquals(Rational.of(44100), c.nominalHz)
            assertEquals(Layout.INTERLEAVED, c.layout)
            assertEquals(n*8L, c.limits.maxBytes)
            val window = Window(c)
            window.begin(0, n)
            assertEquals(DeliveryStatus.STALE, window.admit(2, 0))
            assertEquals(DeliveryStatus.UNSUPPORTED, window.admit(3, 1))
            repeat(64) { assertEquals(DeliveryStatus.QUEUED, window.admit(3, 0)) }
            window.finish(n, 0)
            window.begin(n.toLong(), n)
            window.finish(n-1, 1)
            assertTrue(window.fault)
        }
        assertThrows(IllegalArgumentException::class.java) { contract(1, 1025) }
        assertThrows(IllegalArgumentException::class.java) { contract(0, 128) }
    }
    @Test fun queuePanicAndGeneration() {
        val q = Commands(5)
        val on = Note(5, 60, 100, true)
        val off = Note(5, 60, 0, false)
        assertEquals(DeliveryStatus.STALE, q.offer(on.copy(gen=4)))
        q.offer(on); q.offer(off)
        assertEquals(on, q.poll())
        assertEquals(off, q.poll())
        repeat(64) { assertEquals(DeliveryStatus.QUEUED, q.offer(on)) }
        assertEquals(DeliveryStatus.FULL, q.offer(off))
        assertTrue(q.takePanic())
        assertNull(q.poll())
        assertEquals(65L, q.lost)
        assertEquals(DeliveryStatus.FULL, q.offer(on))
        val fresh = Commands(6)
        assertEquals(DeliveryStatus.STALE, fresh.offer(on))
        assertEquals(DeliveryStatus.QUEUED, fresh.offer(on.copy(gen=6)))
        fresh.panic()
        assertTrue(fresh.takePanic())
        assertNull(fresh.poll())
        q.panic()
        assertTrue(q.takePanic())
        assertNull(q.poll())
    }
    @Test fun playoutAccounting() {
        val q = Playout()
        q.write(1024)
        assertEquals(768L, q.observe(256))
        q.flush(512)
        assertEquals(512L, q.purged)
        assertEquals(512L, q.presented - q.purged)
        q.write(128)
        assertEquals(128L, q.observe(0))
        assertEquals(0L, q.observe(128))
        assertEquals(640L, q.presented - q.purged)
        assertThrows(IllegalArgumentException::class.java) { q.observe(129) }
        assertThrows(IllegalArgumentException::class.java) { q.observe(-1) }
    }
    @Test fun meterArithmeticOnly() {
        val meter = Meter()
        meter.sample(-1f); meter.sample(0f)
        assertEquals(1L, meter.rails)
        assertEquals(1f, meter.peak)
        assertEquals(0.5, meter.rms * meter.rms, 1e-8)
        assertThrows(IllegalArgumentException::class.java) { meter.sample(Float.NaN) }
    }
}
