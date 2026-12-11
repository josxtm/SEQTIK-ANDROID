package org.mwave.seqtik.probe

import android.bluetooth.BluetoothDevice
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.HandlerThread
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mwave.seqtik.probe.router.*
import org.mwave.seqtik.probe.ui.SeqtikTheme
import org.mwave.seqtik.router.OutputPort
import org.mwave.seqtik.router.RouteRole
import org.mwave.seqtik.capture.CaptureEnd
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.tik.Clock
import org.mwave.seqtik.tik.Note

@RunWith(AndroidJUnit4::class)
class RouterControllerIntegrationTest {
    @get:Rule val compose = createComposeRule()

    private val a = Device(11)
    private val b = Device(22)
    private val service = Service(a, b)
    private val io = LinkedBlockingQueue<Runnable>()
    private val compile = LinkedBlockingQueue<Runnable>()
    private val owner = HandlerThread("F03-integration")
    private val captureNs = AtomicLong(1_000_000_000L)
    private lateinit var handler: Handler
    private lateinit var controller: RouterController

    @Before fun start() {
        owner.start()
        handler = Handler(owner.looper)
        controller = RouterController(
            InstrumentationRegistry.getInstrumentation().targetContext,
            service, handler, Executor { io.add(it) }, Executor { compile.add(it) },
            captureClock = Clock { captureNs.get() },
        )
        controller.foreground(true)
        barrier()
    }

    @After fun finish() {
        try {
            controller.close()
            barrier()
            while (true) {
                val task = io.poll() ?: break
                task.run()
                barrier()
            }
        } finally {
            owner.quitSafely()
            owner.join(5000)
        }
    }

    // FIFO marker on the production coordinator's Handler. Writer completion is observed separately.
    private fun barrier() {
        val done = CountDownLatch(1)
        assertTrue(handler.post { done.countDown() })
        assertTrue("Coordinator stalled", done.await(5, TimeUnit.SECONDS))
    }

    private fun nextIo() {
        checkNotNull(io.poll(5, TimeUnit.SECONDS)) { "Expected an open/close task" }.run()
        barrier()
    }

    private fun row(id: String) = controller.state.value.rows.single { it.id == id }

    private fun open(device: Device): String {
        val existing = controller.state.value.rows.map { it.id }.toSet()
        controller.open("midi:${device.id}")
        barrier()
        service.complete(device, device)
        barrier()
        val opened = controller.state.value.rows.single { it.id !in existing }
        assertEquals(device.name, opened.label)
        return opened.id
    }

    private fun bind(id: String) {
        controller.bind(id, 0)
        nextIo()
        assertEquals(0, row(id).txPort)
    }

    private fun armed(id: String) {
        controller.rearm(id)
        barrier()
        assertEquals(setOf(1), row(id).view?.armed)
    }

    @Test fun removedUsbLateDeviceClosesOnceAndReleasesIdentity() = removedOpening(a)

    @Test fun removedUsbNullCallbackReleasesIdentity() = removedOpening(null)

    @Test fun removedUsbLateCloseFailureRetainsIdentity() {
        a.failDeviceClose = true
        removedOpening(a)
    }

    @Test fun queuedRemovalRunsBeforeQueuedOpenCompletionAfterUsbReappears() {
        controller.open("midi:${a.id}")
        barrier()
        val stale = controller.state.value.rows.single().id
        // Queue platform notification and open completion in one owner turn. Both will
        // see the device back in inventory. The removal must take effect on delivery.
        val queued = CountDownLatch(1)
        handler.post {
            service.remove(a)
            service.add(a)
            service.complete(a, a)
            queued.countDown()
        }
        assertTrue(queued.await(5, TimeUnit.SECONDS))
        barrier()
        assertTrue(row(stale).tx.isEmpty())
        assertEquals("Ruta $stale · Dispositivo MIDI · ch1", row(stale).routeLabel)
        nextIo()
        assertTrue(controller.state.value.rows.isEmpty())
        assertEquals(1, a.deviceCloses.get())
        assertEquals(0, a.txOpens.get())
    }

    private fun removedOpening(returned: Device?) {
        val other = open(b)
        bind(other)
        armed(other)
        val before = row(other).view
        controller.open("midi:${a.id}")
        barrier()
        val stale = controller.state.value.rows.single { it.id != other }.id
        service.remove(a)
        barrier()
        assertFalse(controller.state.value.devices.any { it.key == "midi:${a.id}" })
        // Reappearance before the old callback forces the generation check even for a valid ID.
        service.add(a)
        barrier()
        service.complete(a, returned)
        barrier()
        controller.bind(stale, 0)
        controller.monitor(stale, 0)
        controller.rearm(stale)
        controller.noteOn(stale)
        controller.open("midi:${a.id}")
        barrier()
        assertNull(row(stale).view)
        assertNull(row(stale).txPort)
        assertNull(row(stale).rxPort)
        assertTrue(row(stale).tx.isEmpty() && row(stale).rx.isEmpty())
        assertEquals(1, service.requests(a))
        assertEquals(1, io.size) // Only the discard is pending.
        assertEquals(0, a.deviceCloses.get())

        // B performs a full note while the I/O completion for A is withheld.
        assertEquals(before, row(other).view)
        controller.noteOn(other)
        assertEquals(listOf(0x90, 60, 100), b.sent.poll(5, TimeUnit.SECONDS))
        controller.noteOff(other)
        assertEquals(listOf(0x80, 60, 0), b.sent.poll(5, TimeUnit.SECONDS))
        nextIo()
        assertEquals(if (returned == null) 0 else 1, a.deviceCloses.get())
        assertEquals(0, a.txOpens.get())
        assertEquals(0, a.rxOpens.get())
        assertTrue(a.sent.isEmpty())
        assertEquals(setOf(1), row(other).view?.armed)
        assertEquals(0, b.deviceCloses.get())
        assertTrue(b.sent.isEmpty())

        if (a.failDeviceClose) {
            assertTrue(row(stale).input.contains("CLOSE_UNCERTAIN"))
        } else {
            assertFalse(controller.state.value.rows.any { it.id == stale })
        }
        controller.open("midi:${a.id}")
        barrier()
        assertEquals(if (a.failDeviceClose) 1 else 2, service.requests(a))
        if (!a.failDeviceClose) {
            service.complete(a, null)
            barrier()
            nextIo()
        }
    }

    @Test fun disconnectWhileTxBindReturnsClosesTxRxAndDeviceOnce() {
        val id = open(a)
        controller.monitor(id, 0)
        nextIo()
        val receiver = checkNotNull(a.receiver)
        receiver.send(byteArrayOf(0x90.toByte(), 64, 77), 0, 3)
        barrier()
        assertTrue(controller.state.value.events.contains("$id RX ON ch1 64 v77"))
        // TX has been acquired, but its binding completion is queued after disconnect.
        a.onTxOpen = { controller.disconnect(id) }
        controller.bind(id, 0)
        nextIo()
        nextIo()
        receiver.send(byteArrayOf(0x90.toByte(), 65, 77), 0, 3)
        barrier()
        assertFalse(controller.state.value.events.contains("$id RX ON ch1 65 v77"))
        assertFalse(controller.state.value.rows.any { it.id == id })
        assertClosesOnce()
        assertTrue(a.sent.isEmpty())
    }

    @Test fun rxRecoveryFailureSurvivesConcurrentTxDetachAndCleanDeviceClose() {
        val id = open(a)
        bind(id)
        armed(id)
        controller.monitor(id, 0)
        nextIo()
        val receiver = checkNotNull(a.receiver)
        // The retiring TX writer must wait for RX to release the resource lock.
        a.onRxClose = {
            controller.disconnect(id)
            barrier()
            throw IOException("Injected RX close failure")
        }
        controller.recoverRx(id)
        nextIo()
        runBlocking {
            withTimeout(5000) {
                controller.state.first { state ->
                    state.rows.any { it.id == id && it.view?.reason == "CLOSE_UNCERTAIN" &&
                        it.input.contains("CLOSE_UNCERTAIN") }
                }
            }
        }
        receiver.send(byteArrayOf(0x90.toByte(), 66, 77), 0, 3)
        controller.rearm(id)
        controller.noteOn(id)
        controller.disconnect(id)
        controller.open("midi:${a.id}")
        barrier()
        assertTrue(row(id).view!!.armed.isEmpty())
        assertFalse(controller.state.value.events.contains("$id RX ON ch1 66 v77"))
        assertTrue(a.sent.isEmpty())
        assertEquals(1, service.requests(a))
        assertClosesOnce()
    }

    private fun approveRoute() {
        barrier()
        val p = checkNotNull(controller.state.value.routeConfirmation) { "Expected explicit route confirmation" }
        controller.confirmRoute(p.id)
        barrier()
        assertNull(controller.state.value.routeConfirmation)
    }

    private fun compileProject() {
        checkNotNull(compile.poll(5, TimeUnit.SECONDS)) { "Expected compilation task" }.run()
        barrier()
    }

    private fun draft(pitch: Int = 55) = EditorDraft(1, listOf(Note("song", 0, 3840, pitch, 91)))

    @Test fun projectApplyIsSilentAndExplicitPlayUsesTwoRoutes() {
        val first = open(a)
        bind(first)
        armed(first)
        val second = open(b)
        bind(second)
        armed(second)
        controller.applyProject(draft(), listOf(HeadSettings("a", first), HeadSettings("b", second, transpose = 7)))
        approveRoute()
        assertTrue(controller.state.value.projectBusy)
        assertTrue(a.sent.isEmpty() && b.sent.isEmpty())
        compileProject()
        assertTrue(controller.state.value.projectReady)
        assertEquals("STOPPED", controller.state.value.transport)
        assertTrue(a.sent.isEmpty() && b.sent.isEmpty())
        controller.play()
        assertEquals(listOf(0x90, 55, 91), a.sent.poll(5, TimeUnit.SECONDS))
        assertEquals(listOf(0x90, 62, 91), b.sent.poll(5, TimeUnit.SECONDS))
        controller.stop()
        barrier()
        assertFalse(controller.state.value.projectReady)
        assertEquals("STOPPED", controller.state.value.transport)
        // Stop may include cleanup messages: require the actual release on both routes.
        fun release(device: Device, pitch: Int) {
            val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (System.nanoTime() < until) {
                val msg = device.sent.poll(100, TimeUnit.MILLISECONDS)
                if (msg == listOf(0x80, pitch, 0)) return
            }
            fail("Missing project Note Off")
        }
        release(a, 55)
        release(b, 62)
    }

    @Test fun routeChannelAbaDuringCompileInvalidatesAndNeverFallsBackToDemo() {
        val id = open(a)
        bind(id)
        armed(id)
        controller.applyProject(draft(), listOf(HeadSettings("a", id)))
        approveRoute()
        controller.channel(id, 2)
        controller.channel(id, 1)
        barrier()
        compileProject()
        assertFalse(controller.state.value.projectReady)
        assertTrue(controller.state.value.projectMode)
        assertTrue(controller.state.value.projectStatus.contains("caducada"))
        controller.play()
        barrier()
        assertEquals("STOPPED", controller.state.value.transport)
        assertTrue(a.sent.isEmpty())
    }

    @Test fun rejectedReplacementRevokesReadyProjectAndRequiresExplicitDiagnostic() {
        val id = open(a)
        bind(id)
        armed(id)
        controller.applyProject(draft(), listOf(HeadSettings("a", id)))
        approveRoute()
        compileProject()
        assertTrue(controller.state.value.projectReady)
        controller.applyProject(draft(), listOf(HeadSettings("a", "missing")))
        barrier()
        assertNull(controller.state.value.routeConfirmation)
        assertTrue(controller.state.value.projectStatus.contains("bloqueado"))
        assertTrue(compile.isEmpty())
        assertFalse(controller.state.value.projectReady)
        assertTrue(controller.state.value.projectMode)
        controller.play()
        barrier()
        assertTrue(a.sent.isEmpty())
        controller.useDiagnostic()
        barrier()
        assertFalse(controller.state.value.projectMode)
    }

    @Test fun explicitMonoRouteArbitratesTwoProjectHeadsAndStopReleasesWinner() {
        val id = open(a)
        bind(id)
        armed(id)
        controller.setMono(id, true)
        barrier()
        assertTrue(row(id).mono)
        controller.applyProject(draft(), listOf(HeadSettings("a", id), HeadSettings("b", id, transpose = 7)))
        approveRoute()
        compileProject()
        assertTrue(controller.state.value.projectReady)
        assertTrue(a.sent.isEmpty())
        controller.play()
        // Coincident heads: only the final LAST winner may reach the physical writer.
        assertEquals(listOf(0x90, 62, 91), a.sent.poll(5, TimeUnit.SECONDS))
        controller.stop()
        barrier()
        assertEquals("STOPPED", controller.state.value.transport)
        assertFalse(controller.state.value.projectReady)
        assertEquals(listOf(0x80, 62, 0), a.sent.poll(5, TimeUnit.SECONDS))
        assertTrue(a.sent.none { it.firstOrNull() == 0x90 })
    }

    @Test fun panicBetweenApplyAndPlayRevokesProject() {
        val id = open(a)
        bind(id)
        armed(id)
        controller.applyProject(draft(), listOf(HeadSettings("a", id)))
        approveRoute()
        compileProject()
        assertTrue(controller.state.value.projectReady)
        controller.panicAll()
        barrier()
        controller.play()
        barrier()
        assertFalse(controller.state.value.projectReady)
        assertEquals("STOPPED", controller.state.value.transport)
        assertTrue(a.sent.none { it.firstOrNull() == 0x90 })
    }

    @Test fun routeConfirmationDoesNotCompileOrPlayBeforeConsentAndRejectsStaleId() {
        val id = open(a); bind(id); armed(id)
        val heads = listOf(HeadSettings("a", id))
        controller.applyProject(draft(), heads); barrier()
        val old = checkNotNull(controller.state.value.routeConfirmation)
        assertTrue(compile.isEmpty())
        assertTrue(a.sent.isEmpty())
        controller.channel(id, 2); controller.channel(id, 1); barrier()
        controller.confirmRoute(old.id); barrier()
        assertTrue(compile.isEmpty())
        assertFalse(controller.state.value.projectReady)
        controller.applyProject(draft(57), heads); barrier()
        val fresh = checkNotNull(controller.state.value.routeConfirmation)
        assertNotEquals(old.id, fresh.id)
        controller.confirmRoute(old.id); barrier()
        assertEquals(fresh.id, controller.state.value.routeConfirmation?.id)
        assertTrue(compile.isEmpty())
        controller.confirmRoute(fresh.id); barrier()
        compileProject()
        assertTrue(controller.state.value.projectReady)
        assertTrue(a.sent.isEmpty())
        controller.play()
        assertEquals(listOf(0x90, 57, 91), a.sent.poll(5, TimeUnit.SECONDS))
    }

    @Test fun duplicateDestinationsShowDistinctConsentTargetsAndRespectCancelAndStale() {
        a.name = "Sintetizador"
        b.name = a.name
        val first = open(a); bind(first); armed(first)
        val second = open(b); bind(second); armed(second)
        val source = draft()
        val heads = listOf(HeadSettings("A", first), HeadSettings("B", second))
        compose.setContent {
            val state by controller.state.collectAsState()
            val configuration = remember { HeadConfiguration() }
            SeqtikTheme {
                RouterScreen(state, controller, source, false, configuration, onScan = {})
            }
        }

        controller.applyProject(source, heads); barrier()
        compose.onNodeWithText("A → Ruta $first · Sintetizador · ch1").assertIsDisplayed()
        compose.onNodeWithText("B → Ruta $second · Sintetizador · ch1").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        barrier()
        compose.onNodeWithText("Confirmar SMART ROUTE").assertDoesNotExist()
        assertTrue(compile.isEmpty())

        controller.applyProject(source, heads); barrier()
        compose.onNodeWithText("Confirmar rutas").assertIsDisplayed()
        val stale = checkNotNull(controller.state.value.routeConfirmation)
        controller.channel(second, 2); controller.channel(second, 1); barrier()
        compose.onNodeWithText("Confirmar rutas").assertDoesNotExist()
        controller.confirmRoute(stale.id); barrier()
        assertTrue(compile.isEmpty())
        assertFalse(controller.state.value.projectReady)

        controller.applyProject(source, heads); barrier()
        compose.onNodeWithText("Confirmar rutas").performClick()
        barrier()
        compileProject()
        assertTrue(controller.state.value.projectReady)
        assertEquals("STOPPED", controller.state.value.transport)
        assertTrue(a.sent.isEmpty() && b.sent.isEmpty())
    }

    @Test fun routeProfileBlocksControlOnlyAndTd3WithoutMonoEvenWithOldConfirmation() {
        val id = open(a); bind(id); armed(id)
        val heads = listOf(HeadSettings("a", id))
        controller.applyProject(draft(), heads); barrier()
        val old = checkNotNull(controller.state.value.routeConfirmation)
        controller.setRole(id, RouteRole.MIXER_CONTROL_ONLY); barrier()
        controller.applyProject(draft(), heads); barrier()
        assertTrue(controller.state.value.projectStatus.contains("reservado a control"))
        controller.confirmRoute(old.id); barrier()
        assertTrue(compile.isEmpty())
        controller.setRole(id, RouteRole.TD3_MONO); barrier()
        controller.applyProject(draft(), heads); barrier()
        assertTrue(controller.state.value.projectStatus.contains("Activa MONO"))
        assertTrue(compile.isEmpty())
        controller.setMono(id, true); barrier()
        controller.applyProject(draft(), heads); barrier()
        assertNull(controller.state.value.routeConfirmation)
        compileProject()
        assertTrue(controller.state.value.projectReady)
        assertTrue(a.sent.isEmpty())
    }

    @Test fun routeCancellationAndPanicPreventConsentReplay() {
        val id = open(a); bind(id); armed(id)
        val heads = listOf(HeadSettings("a", id))
        controller.applyProject(draft(), heads); barrier()
        val first = checkNotNull(controller.state.value.routeConfirmation)
        controller.cancelRoute(first.id); barrier()
        controller.confirmRoute(first.id); barrier()
        assertTrue(compile.isEmpty())
        controller.applyProject(draft(), heads); barrier()
        val second = checkNotNull(controller.state.value.routeConfirmation)
        controller.panicAll(); barrier()
        controller.confirmRoute(second.id); barrier()
        assertTrue(compile.isEmpty())
        assertFalse(controller.state.value.projectReady)
        controller.play(); barrier()
        assertTrue(a.sent.none { it.firstOrNull() == 0x90 })
    }

    private fun captureSource(device: Device): RouterCaptureSource {
        val id = open(device)
        controller.monitor(id, 0)
        nextIo()
        return controller.state.value.capture.sources.single { it.route == id }
    }

    private fun take(source: RouterCaptureSource): RouterCaptureRecording {
        controller.armCapture(source, 1)
        barrier()
        return checkNotNull(controller.state.value.capture.recording)
    }

    private fun MidiReceiver.fragment(vararg bytes: Int, timestampNs: Long = 0L) {
        send(bytes.map(Int::toByte).toByteArray(), 0, bytes.size, timestampNs)
        barrier()
    }

    private fun latestReview(): RouterCaptureReview = checkNotNull(controller.state.value.capture.review)

    @Test fun capturePanelReviewsAndHandsOffDraftWithoutPlayingOrMutatingSource() {
        a.name = "Arturia MiniLab 3"
        val source = captureSource(a)
        bind(source.route)
        armed(source.route)
        val other = captureSource(b)
        val original = draft()
        compose.setContent {
            val state by controller.state.collectAsState()
            SeqtikTheme { RouterCapturePanel(state.capture, controller) }
        }
        compose.onNodeWithText("Armar captura").assertIsNotEnabled()
        compose.onNodeWithText("Seleccionar entrada de captura").performClick()
        compose.onNodeWithText(source.label).assertIsDisplayed().performClick()
        compose.onNodeWithText("Armar captura").performClick()
        barrier()
        val recording = checkNotNull(controller.state.value.capture.recording)
        controller.armCapture(other, 1)
        controller.play()
        controller.noteOn(source.route)
        barrier()
        assertEquals(recording.id, controller.state.value.capture.recording?.id)
        assertEquals("STOPPED", controller.state.value.transport)

        val input = checkNotNull(a.receiver)
        input.fragment(0x90, 60)
        input.fragment(90)
        checkNotNull(b.receiver).fragment(0x90, 70, 91)
        input.fragment(0x91, 71, 91)
        captureNs.addAndGet(125_000_000)
        input.fragment(0x90, 60, 0, 62, 80)
        captureNs.addAndGet(125_000_000)
        compose.onNodeWithText("Detener captura").performClick()
        barrier()
        compose.onNodeWithText("Revisar toma").performClick()
        compose.onNodeWithText("1 Off observados · 1 cierres sintetizados").assertIsDisplayed()
        compose.onNodeWithContentDescription("Incluir cierres sintetizados").assertIsOff().performClick()
        compose.onNodeWithText("Preparar borrador").performClick()
        barrier()
        val delivery = checkNotNull(controller.state.value.capture.draft)
        assertEquals(listOf(60, 62), delivery.draft.notes.map { it.pitch })
        assertEquals(listOf(0L, 240L), delivery.draft.notes.map { it.startTick })
        assertEquals(listOf(240L, 480L), delivery.draft.notes.map { it.endTick })
        assertEquals(draft(), original)
        assertTrue(a.sent.isEmpty() && b.sent.isEmpty() && compile.isEmpty())
    }

    @Test fun captureRejectsOldRxOldTimestampsAndStaleControlsAfterRearm() {
        val source = captureSource(a)
        val oldInput = checkNotNull(a.receiver)
        val first = take(source)
        val firstStamp = captureNs.get()
        oldInput.fragment(0x90, 60, 82)
        captureNs.addAndGet(125_000_000)
        controller.recoverRx(source.route)
        nextIo()
        nextIo()
        val finished = latestReview()
        assertEquals(CaptureEnd.DISCONNECT, finished.result.endReason)
        assertEquals(CaptureEnd.DISCONNECT, finished.result.notes.single().synthesizedBy)
        controller.discardCaptureReview(first.id)
        controller.armCapture(source, 1)
        barrier()
        assertNull(controller.state.value.capture.recording)
        val second = take(controller.state.value.capture.sources.single())
        val newInput = checkNotNull(a.receiver)
        assertNotSame(oldInput, newInput)
        newInput.fragment(0x90, 60, 95)
        captureNs.addAndGet(125_000_000)
        oldInput.fragment(0x80, 60, 0)
        newInput.fragment(0x80, 60, 0, timestampNs = firstStamp)
        controller.stopCapture(first.id)
        controller.acceptCapture(first.id, true)
        barrier()
        assertEquals(second.id, controller.state.value.capture.recording?.id)
        controller.stop()
        barrier()
        val closed = latestReview()
        assertEquals(CaptureEnd.STOP, closed.result.notes.single().synthesizedBy)
        controller.acceptCapture(second.id, false)
        barrier()
        assertNull(controller.state.value.capture.draft)
        assertEquals(second.id, latestReview().id)
        controller.acceptCapture(second.id, true)
        barrier()
        assertEquals(95, controller.state.value.capture.draft?.draft?.notes?.single()?.velocity)
        assertTrue(a.sent.isEmpty())
    }

    @Test fun consecutiveTakesOnSameRxRejectUnstampedNotesAndResetFragmentContinuity() {
        val source = captureSource(a)
        val input = checkNotNull(a.receiver)
        val first = take(source)
        input.fragment(0x90, 60, 82)
        captureNs.addAndGet(125_000_000)
        input.fragment(0x80, 60, 0)
        controller.stopCapture(first.id)
        barrier()
        assertNull(latestReview().result.notes.single().synthesizedBy)
        controller.discardCaptureReview(first.id)
        barrier()

        val reused = controller.state.value.capture.sources.single()
        assertEquals(source.rxSession, reused.rxSession)
        assertTrue(reused.requiresTimestamp)
        val second = take(reused)
        assertNotEquals(first.id, second.id)
        assertSame(input, a.receiver)
        input.fragment(0x90, 63, 94, timestampNs = captureNs.get())
        // Late On and Off from the previous stream must not add or close notes.
        captureNs.addAndGet(125_000_000)
        input.fragment(0x90, 60, 80)
        input.fragment(0x80, 63, 0)
        // Do not complete a partial stamped message across a dropped unstamped fragment.
        input.fragment(0x90, 67, timestampNs = captureNs.get())
        input.fragment(77)
        input.fragment(90, timestampNs = captureNs.get())
        captureNs.addAndGet(125_000_000)
        input.fragment(0x80, 63, 0, timestampNs = captureNs.get())
        controller.stopCapture(second.id)
        barrier()
        val note = latestReview().result.notes.single()
        assertNull(note.synthesizedBy)
        assertEquals(63, note.note.pitch)
        assertEquals(480L, note.note.endTick)
        assertTrue(a.sent.isEmpty())
    }

    @Test fun captureTimeoutKeepsOffAtPhraseEndAndSynthesizesLaterRelease() {
        val source = captureSource(a)
        val input = checkNotNull(a.receiver)
        take(source)
        input.fragment(0x90, 60, 80, 64, 81)
        captureNs.addAndGet(2_000_000_000L)
        input.fragment(0x80, 60, 0, timestampNs = captureNs.get())
        captureNs.incrementAndGet()
        input.fragment(0x80, 64, 0)
        val finished = runBlocking {
            withTimeout(5000) { controller.state.first { it.capture.review != null }.capture.review!! }
        }
        assertEquals(CaptureEnd.TIMEOUT, finished.result.endReason)
        assertEquals(listOf(null, CaptureEnd.TIMEOUT), finished.result.notes.map { it.synthesizedBy })
        assertTrue(finished.result.notes.all { it.note.endTick == 3840L })
        controller.acceptCapture(finished.id, false)
        barrier()
        assertEquals(listOf(60), controller.state.value.capture.draft?.draft?.notes?.map { it.pitch })
        assertTrue(a.sent.isEmpty())
    }

    @Test fun captureClosesOnPanicRemovalAndForegroundLossWithoutRearming() {
        var source = captureSource(a)
        var input = checkNotNull(a.receiver)
        val panic = take(source)
        input.fragment(0x90, 60, 84)
        captureNs.addAndGet(125_000_000)
        controller.panicAll()
        barrier()
        assertEquals(CaptureEnd.PANIC, latestReview().result.notes.single().synthesizedBy)
        controller.discardCaptureReview(panic.id)
        barrier()

        val removed = take(controller.state.value.capture.sources.single())
        input.fragment(0x90, 61, 84, timestampNs = captureNs.get())
        captureNs.addAndGet(125_000_000)
        service.remove(a)
        barrier()
        assertEquals(CaptureEnd.DISCONNECT, latestReview().result.notes.single().synthesizedBy)
        input.fragment(0x80, 61, 0)
        nextIo()
        controller.discardCaptureReview(removed.id)
        service.add(a)
        barrier()

        source = captureSource(a)
        input = checkNotNull(a.receiver)
        take(source)
        input.fragment(0x90, 62, 84)
        captureNs.addAndGet(125_000_000)
        controller.foreground(false)
        barrier()
        assertEquals(CaptureEnd.DISCONNECT, latestReview().result.notes.single().synthesizedBy)
        input.fragment(0x80, 62, 0)
        nextIo()
        controller.foreground(true)
        barrier()
        assertNull(controller.state.value.capture.recording)
        assertTrue(controller.state.value.capture.sources.isEmpty())
        assertTrue(a.sent.isEmpty())
    }

    @Test fun captureRxOverflowInvalidatesTakeAndDropsUntrustedQueue() {
        val source = captureSource(a)
        val input = checkNotNull(a.receiver)
        take(source)
        input.fragment(0x90, 60, 88)
        captureNs.addAndGet(125_000_000)
        handler.post {
            val chunk = byteArrayOf(0x90.toByte(), 62, 90)
            repeat(65) { input.send(chunk, 0, chunk.size) }
        }
        val finished = runBlocking {
            withTimeout(5000) { controller.state.first { it.capture.review != null }.capture.review!! }
        }
        assertEquals(CaptureEnd.DISCONNECT, finished.result.endReason)
        assertEquals(listOf(60), finished.result.notes.map { it.note.pitch })
        assertTrue(controller.state.value.capture.sources.isEmpty())
        assertTrue(a.sent.isEmpty())
    }

    private fun assertClosesOnce() {
        assertEquals(1, a.txOpens.get())
        assertEquals(1, a.rxOpens.get())
        assertEquals(1, a.txCloses.get())
        assertEquals(1, a.rxCloses.get())
        assertEquals(1, a.deviceCloses.get())
    }

    private class Service(vararg devices: Device) : RouterMidiAccess {
        private val present = devices.associateBy { it.id }.toMutableMap()
        private val pending = mutableMapOf<Int, (RouterMidiDevice?) -> Unit>()
        private val counts = mutableMapOf<Int, Int>()
        private lateinit var added: () -> Unit
        private lateinit var removed: (Int) -> Unit

        @Synchronized override fun inventory() = present.values.map { device ->
            MidiTarget(device.id, device.name) { callback ->
                synchronized(this) {
                    check(pending.put(device.id, callback) == null)
                    counts[device.id] = (counts[device.id] ?: 0) + 1
                }
            }
        }

        override fun observe(handler: Handler, added: () -> Unit, removed: (Int) -> Unit) {
            this.added = { handler.post { added() } }
            this.removed = { id -> handler.post { removed(id) } }
        }

        @Synchronized fun remove(device: Device) {
            present.remove(device.id)
            removed(device.id)
        }

        @Synchronized fun add(device: Device) {
            present[device.id] = device
            added()
        }

        @Synchronized fun complete(requested: Device, returned: Device?) =
            checkNotNull(pending.remove(requested.id)).invoke(returned)

        @Synchronized fun requests(device: Device) = counts[device.id] ?: 0
        override fun stopObserving() {}
        override fun openBluetooth(device: BluetoothDevice, callback: (RouterMidiDevice?) -> Unit) =
            error("USB fixture")
    }

    private class Device(override val id: Int) : RouterMidiDevice {
        override var name = "USB $id"
        override val txPorts = listOf(0)
        override val rxPorts = listOf(0)
        val txOpens = AtomicInteger()
        val rxOpens = AtomicInteger()
        val txCloses = AtomicInteger()
        val rxCloses = AtomicInteger()
        val deviceCloses = AtomicInteger()
        val sent = LinkedBlockingQueue<List<Int>>()
        var failDeviceClose = false
        var receiver: MidiReceiver? = null
        var onTxOpen: () -> Unit = {}
        var onRxClose: () -> Unit = {}

        override fun openTx(number: Int): OutputPort {
            check(number == 0)
            txOpens.incrementAndGet()
            onTxOpen()
            return object : OutputPort {
                override fun send(bytes: ByteArray) { sent.add(bytes.map { it.toInt() and 255 }) }
                override fun close() { txCloses.incrementAndGet() }
            }
        }

        override fun openRx(number: Int): RouterRxPort {
            check(number == 0)
            rxOpens.incrementAndGet()
            return object : RouterRxPort {
                override fun connect(receiver: MidiReceiver) { this@Device.receiver = receiver }
                override fun close() {
                    rxCloses.incrementAndGet()
                    onRxClose()
                }
            }
        }

        override fun close() {
            deviceCloses.incrementAndGet()
            if (failDeviceClose) throw IOException("Injected device close failure")
        }
    }
}
