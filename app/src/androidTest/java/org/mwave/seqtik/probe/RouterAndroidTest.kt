package org.mwave.seqtik.probe

import android.os.Handler
import android.os.HandlerThread
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mwave.seqtik.router.*
import org.mwave.seqtik.tik.*

/** Executes the linked JVM library on real Android runtime API31/35, not a host-side substitute. */
@RunWith(AndroidJUnit4::class)
class RouterAndroidTest {
    @Test
    fun linkedTikPlayPumpPauseResumeStopUsesItsAndroidOwnerExecutor() {
        val owner = HandlerThread("instrumented-TIK-owner").apply { start() }
        val done = CountDownLatch(1)
        val failure = AtomicReference<Throwable?>()
        Handler(owner.looper).post {
            try {
                var now = 0L
                val clock = Clock { now }
                val bytes = mutableListOf<List<Int>>()
                val router = MidiRouter(clock, automatic = false)
                router.attach(
                    "usb",
                    "fake-input",
                    object : OutputPort {
                        override fun send(message: ByteArray) {
                            bytes.add(message.map { it.toInt() and 255 })
                        }

                        override fun close() {}
                    },
                )
                assertTrue(router.rearm("usb"))
                val tik =
                    TikEngine(
                        Project(
                            listOf(Phrase("p", 960, listOf(Note("n", 0, 480, 60)))),
                            listOf(Head("h", "p", "usb")),
                        ),
                        clock,
                        intentSink = router,
                    )
                fun drain() {
                    while (true) router.perform(router.reserve("usb") ?: break)
                }
                tik.process(listOf(Request(1, Command.Play)))
                drain()
                assertEquals(TransportState.PLAYING, tik.snapshot().state)
                assertEquals(listOf(0x90, 60, 100), bytes.single())
                now = 125_000_000
                router.stopProducer()
                tik.process(listOf(Request(2, Command.Pause)))
                drain()
                assertEquals(TransportState.PAUSED, tik.snapshot().state)
                assertEquals(0x80, bytes.last()[0])
                router.playProducer()
                tik.process(listOf(Request(3, Command.Play)))
                drain()
                assertEquals(0x90, bytes.last()[0])
                now = 250_000_000
                tik.pump()
                drain()
                router.stopProducer()
                tik.process(listOf(Request(4, Command.Stop)))
                drain()
                assertEquals(TransportState.STOPPED, tik.snapshot().state)
                assertEquals(Rational.ZERO, tik.snapshot().position)
                assertEquals(0x80, bytes.last()[0])
                assertFalse(tik.snapshot().uncertain)
                router.close()
            } catch (t: Throwable) {
                failure.set(t)
            } finally {
                done.countDown()
            }
        }
        try {
            assertTrue("Owner executor completed", done.await(10, TimeUnit.SECONDS))
            failure.get()?.let { throw AssertionError("Android-linked TIK failed", it) }
        } finally {
            owner.quitSafely()
        }
    }
}
