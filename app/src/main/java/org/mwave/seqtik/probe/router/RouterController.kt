package org.mwave.seqtik.probe.router

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiReceiver
import android.os.*
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mwave.seqtik.capture.*
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.probe.midi.DeviceChoice
import org.mwave.seqtik.probe.midi.PortChoice
import org.mwave.seqtik.router.*
import org.mwave.seqtik.tik.*

// The coordinator owns TIK and connection generations. It never sends, flushes or closes a port.
data class RouterRow(
    val id: String,
    val label: String,
    val tx: List<PortChoice>,
    val rx: List<PortChoice>,
    val channel: Int,
    val txPort: Int?,
    val rxPort: Int?,
    val view: RouteView?,
    val input: String,
    val mono: Boolean = false,
    val role: RouteRole = RouteRole.UNKNOWN,
)

// The R-number is allocated locally for each open session. Device IDs and keys stay private.
internal fun sessionRouteLabel(id: String, name: String, channel: Int): String =
    "Ruta $id · $name · ch$channel"

internal val RouterRow.routeLabel: String
    get() = sessionRouteLabel(id, label, channel)

data class RouteConfirmation(val id: Long, val summary: List<String>, val warnings: List<String>)

data class RouterState(
    val devices: List<DeviceChoice> = emptyList(),
    val rows: List<RouterRow> = emptyList(),
    val status: String = "Añade una ruta USB o BLE",
    val transport: String = "STOPPED",
    val scanning: Boolean = false,
    val events: List<String> = emptyList(),
    val projectMode: Boolean = false,
    val projectBusy: Boolean = false,
    val projectReady: Boolean = false,
    val projectStatus: String = "Diagnóstico C4",
    val routeConfirmation: RouteConfirmation? = null,
    val capture: RouterCaptureState = RouterCaptureState(),
)

@SuppressLint("MissingPermission") // Checked at BLE entry; revocation handled as a session failure.
class RouterController internal constructor(
    private val context: Context,
    private val midi: RouterMidiAccess,
    private val handler: Handler,
    private val io: Executor,
    private val projectWorker: Executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SEQTIK-project-compile").apply { isDaemon = true }
    },
    // Android MIDI timestamps use System.nanoTime; unstamped callbacks use receipt time.
    private val captureClock: Clock = Clock { System.nanoTime() },
) : AutoCloseable {
    constructor(context: Context) : this(
        context,
        AndroidRouterMidi(context),
        Handler(HandlerThread("SEQTIK-TIK-owner").apply { start() }.looper),
        Executors.newFixedThreadPool(8) { r ->
            Thread(r, "SEQTIK-open-close").apply { isDaemon = true }
        },
    )

    private val disposed = AtomicBoolean(false)
    private val clock = Clock { SystemClock.elapsedRealtimeNanos() }
    private val router = MidiRouter(clock)
    private val bluetooth = context.getSystemService(BluetoothManager::class.java)
    private val mutable = MutableStateFlow(RouterState())
    val state = mutable.asStateFlow()
    private val devices = linkedMapOf<String, MidiTarget>()
    private val ble = linkedMapOf<String, BluetoothDevice>()
    private val sessions = linkedMapOf<String, Session>()
    private val log = ArrayDeque<String>()
    private var serial = 0L
    private var active = false
    private var scan: ScanCallback? = null
    private var scanEpoch = 0L
    private var engine: TikEngine? = null
    private var request = 0L
    private var lastPublish = 0L
    private var projectMode = false
    private var projectBusy = false
    private var projectRevision = 0L
    private var preparedProject: StoppedProjectBridge.Prepared? = null
    private var monoSink: MonoProjectSink? = null
    private var projectStatus = "Diagnóstico C4"
    private var pendingRoute: RouteProposal? = null
    private var authorizedRoute: RouteProposal? = null
    private var lastAssignments = emptyList<RouteAssignment>()
    private var captureOriginNs: Long? = null
    private val captureTiming = CaptureTiming(Clock { captureOriginNs ?: captureClock.nowNs() })
    private var rxSerial = 0L
    private var captureSerial = 0L
    private var recording: Take? = null
    private var captureReview: RouterCaptureReview? = null
    private var capturedDraft: RouterCaptureDraft? = null

    private data class RouteProposal(
        val id: Long, val source: EditorDraft, val settings: List<HeadSettings>,
        val previous: List<RouteAssignment>, val profiles: List<RouteProfile>, val report: RouteReport,
    )

    private class Session(val id: String, val key: String, val requestedId: Int?) {
        var generation = 0L
        var opening = true
        var rxRecovering = false
        var device: RouterMidiDevice? = null
        var label = "Dispositivo MIDI"
        var channel = 1
        var mono = false
        var profile: RouteProfile? = null
        var tx: Int? = null
        var binding = false
        @Volatile var closing = false
        @Volatile var closeUncertain = false
        val resources = Any()
        @Volatile var rx: Rx? = null
        var manualChannel: Int? = null
    }

    private class Rx(val number: Int, val parser: MidiInput, val id: Long) {
        @Volatile var port: RouterRxPort? = null
        val pending = AtomicBoolean(false)
        @Volatile var token = 0L
        @Volatile var take: Take? = null
        var connected = false
        var usedForCapture = false
    }

    private class Take(
        val view: RouterCaptureRecording,
        val session: Session,
        val rx: Rx,
        val sessionGeneration: Long,
        val parserGeneration: Long,
        val lease: InputLease,
        val identity: CaptureTake,
        val startedNs: Long,
        val durationNs: Long,
    ) {
        val ingress = CaptureIngress()
        lateinit var parser: MidiInput
        var fragmentNs = startedNs
    }

    private fun captureRx(s: Session): Rx? = s.rx?.takeIf {
        active && !s.opening && !s.closing && !s.closeUncertain && !s.rxRecovering &&
            it.connected && it.parser.ready && it.parser.generation == it.token
    }

    private fun captureSource(s: Session, rx: Rx) =
        RouterCaptureSource(
            s.id, rx.id, s.channel,
            "${sessionRouteLabel(s.id, s.label, s.channel)} · RX ${rx.number + 1}",
            requiresTimestamp = rx.usedForCapture,
        )

    private fun canArmCapture(): Boolean = active && recording == null && captureReview == null &&
        capturedDraft == null && !projectBusy && pendingRoute == null &&
        (engine?.snapshot()?.state ?: TransportState.STOPPED) == TransportState.STOPPED &&
        sessions.values.none { it.manualChannel != null }

    fun armCapture(source: RouterCaptureSource, bars: Int) = post {
        val s = sessions[source.route] ?: return@post
        val rx = captureRx(s) ?: return@post
        if (!canArmCapture() || bars !in 1..8 || captureSource(s, rx) != source) return@post
        val id = Math.incrementExact(captureSerial)
        val lease = InputLease(s.id, "${s.generation}:${rx.id}", id, s.channel)
        val startedNs = captureClock.nowNs()
        val durationNs = MusicalTime.ticksToNs(Rational.of(bars * PhraseEditor.BAR), Rational.decimal(CAPTURE_BPM))
            .ceil().longValueExact()
        // The deadline and the audited adapter share the same arm timestamp.
        captureOriginNs = startedNs
        val identity = try {
            captureTiming.arm(lease, bars, CAPTURE_BPM)
        } finally {
            captureOriginNs = null
        } ?: return@post
        val take = Take(
            RouterCaptureRecording(id, source, bars),
            s, rx, s.generation, rx.token, lease, identity, startedNs, durationNs,
        )
        take.parser = MidiInput(onNote = { note ->
            val status = (if (note.on) 0x90 else 0x80) or (note.channel - 1)
            captureTiming.accept(identity, lease, take.fragmentNs, status, note.pitch, note.velocity)
        })
        take.parser.recover()
        captureSerial = id
        recording = take
        rx.usedForCapture = true
        rx.take = take
    }

    fun stopCapture(id: Long) = post {
        recording?.takeIf { it.view.id == id }?.let { finishCapture(it, CaptureEnd.STOP) }
    }

    fun acceptCapture(id: Long, includeSynthesized: Boolean) = post {
        val review = captureReview?.takeIf { active && it.id == id } ?: return@post
        val draft = review.result.toDraft(includeSynthesized)
        if (draft.notes.isEmpty()) return@post
        capturedDraft = RouterCaptureDraft(id, draft)
        captureReview = null
    }

    fun discardCaptureReview(id: Long) = post {
        if (captureReview?.id == id) captureReview = null
    }

    fun discardCapturedDraft(id: Long) = post {
        if (capturedDraft?.id == id) capturedDraft = null
    }

    private fun completeCapture(take: Take) {
        take.rx.take = null
        take.ingress.close()
        recording = null
        captureReview = captureTiming.review(take.identity)?.let {
            RouterCaptureReview(take.view.id, take.view.source, it)
        }
    }

    private fun finishCapture(take: Take, reason: CaptureEnd) {
        captureTiming.finish(take.identity, take.lease, reason)
        completeCapture(take)
    }

    private fun drainCapture(take: Take) {
        if (recording !== take) return
        val s = take.session
        if (sessions[s.id] !== s || captureRx(s) !== take.rx || s.generation != take.sessionGeneration ||
            take.rx.token != take.parserGeneration || s.channel != take.lease.channel) {
            finishCapture(take, CaptureEnd.DISCONNECT)
            return
        }
        val batch = take.ingress.drain()
        if (batch.failed) {
            finishCapture(take, CaptureEnd.DISCONNECT)
            status("Captura detenida: cola RX desbordada o fragmento inválido")
            return
        }
        for (fragment in batch.fragments) {
            val stamp = fragment.timestampNs
            if (stamp == null) {
                // A skipped fragment breaks continuity for partial messages and running status.
                take.parser.recover()
                continue
            }
            if (stamp < take.fragmentNs) continue
            take.fragmentNs = stamp
            take.parser.offer(take.parser.generation, fragment.bytes, 0, fragment.bytes.size)
            take.parser.drain(take.parser.generation)
            if (captureTiming.review(take.identity) != null) {
                completeCapture(take)
                return
            }
            if (!take.parser.ready) {
                finishCapture(take, CaptureEnd.DISCONNECT)
                status("Captura detenida: flujo RX inválido")
                return
            }
        }
    }

    private fun pollCapture() {
        val take = recording ?: return
        if (captureRx(take.session) !== take.rx) {
            finishCapture(take, CaptureEnd.DISCONNECT)
        } else if (captureClock.nowNs() - take.startedNs > take.durationNs) {
            drainCapture(take)
            if (recording === take) finishCapture(take, CaptureEnd.TIMEOUT)
        }
    }

    private fun status(text: String) {
        mutable.value = mutable.value.copy(status = text)
    }

    private fun event(text: String) {
        if (log.size == 100) log.removeFirst()
        log.addLast(text)
    }

    private fun onOwner(action: () -> Unit) {
        if (disposed.get()) return
        try {
            action()
        } catch (_: Exception) {
            status("Operación fallida; revisa enlace/permisos. Silencio sin confirmar")
        }
        publish()
    }

    private fun post(action: () -> Unit) {
        if (!disposed.get()) handler.post { onOwner(action) }
    }

    // Close all resources even when one fails. Any failed close is sticky for this identity.
    // These functions run only on I/O workers, never on the musical coordinator.
    private fun closeSessionResources(s: Session, tx: AutoCloseable? = null) =
        synchronized(s.resources) {
            val rx = s.rx?.port
            s.rx?.port = null
            try {
                closeResourcesChecked(tx, rx, s.device)
            } catch (e: Exception) {
                s.closeUncertain = true
                throw e
            }
            if (s.closeUncertain) throw java.io.IOException("Earlier close remains uncertain")
        }

    private fun quarantine(s: Session) {
        s.closeUncertain = true
        s.closing = true
        status("${s.id}: cierre incierto; identidad y plaza retenidas")
    }

    private fun closeUnattached(s: Session, tx: AutoCloseable? = null) {
        s.closing = true
        s.rx?.parser?.invalidate("CLOSED")
        io.execute {
            val clean = runCatching { closeSessionResources(s, tx) }.isSuccess
            handler.post {
                if (!OpeningGuard.retainAfterDiscard(clean, s.closeUncertain)) sessions.remove(s.id)
                else quarantine(s)
                publish()
            }
        }
    }

    private fun publish() {
        val views = router.snapshot().associateBy { it.route }
        mutable.value =
            mutable.value.copy(
                rows =
                    sessions.values.map { s ->
                        val selectable = s.device?.takeUnless { s.closing }
                        RouterRow(
                            s.id,
                            s.label,
                            selectable?.txPorts.orEmpty().map { PortChoice(it, "TX ${it+1}") },
                            selectable?.rxPorts.orEmpty().map { PortChoice(it, "RX ${it+1}") },
                            s.channel,
                            s.tx,
                            s.rx?.number,
                            views[s.id],
                            if (s.closeUncertain) "CLOSE_UNCERTAIN · plaza retenida"
                            else s.rx?.parser?.reason ?: "RX desactivado",
                            s.mono,
                            s.profile?.role ?: RouteRole.UNKNOWN,
                        )
                    },
                scanning = scan != null,
                transport = engine?.snapshot()?.state?.name ?: "STOPPED",
                projectMode = projectMode,
                projectBusy = projectBusy,
                projectReady = preparedProject != null,
                projectStatus = projectStatus,
                routeConfirmation = pendingRoute?.let { p ->
                    RouteConfirmation(p.id, p.report.assignments.map { a ->
                        val destination = sessions[a.route]?.let { sessionRouteLabel(it.id, it.label, a.channel) }
                            ?: "Ruta no disponible"
                        "${a.head} → $destination"
                    } + "${p.source.notes.size} notas · ${p.source.bars} compás(es)",
                        p.report.issues.map(::describeIssue))
                },
                capture = RouterCaptureState(
                    sessions.values.mapNotNull { s -> captureRx(s)?.let { captureSource(s, it) } },
                    canArmCapture(), recording?.view, captureReview, capturedDraft,
                ),
                events =
                    log.toList() +
                        router.traces().takeLast(12).map {
                            "${it.route} ${it.kind} ch${it.channel} ${it.pitch} · ${it.stage} ${it.outcome} ${it.reason}"
                        },
            )
    }

    private val pump =
        object : Runnable {
            override fun run() {
                if (disposed.get() || !active) return
                try {
                    pollCapture()
                    router.watchdog()
                    engine?.process(emptyList())
                    if (projectMode && engine?.snapshot()?.state == TransportState.PLAYING) {
                        monoSink?.flush()
                        monoSink?.let { projectStatus = "MONO: ${it.suppressed} desplazadas / ${it.restored} recuperadas · ${it.blockedRoutes} rutas bloqueadas" }
                    }
                    if (projectMode && engine?.snapshot()?.state == TransportState.FAULT)
                        invalidateProject("Fallo TIK; aplica de nuevo tras recuperar las rutas")
                    sessions.values
                        .filter { it.closing && it.tx != null }
                        .toList()
                        .forEach { if (router.forget(it.id)) sessions.remove(it.id) }
                    if (clock.nowNs() - lastPublish >= 100_000_000) {
                        publish()
                        lastPublish = clock.nowNs()
                    }
                } catch (_: Exception) {
                    monoSink?.retire()
                    monoSink = null
                    router.stopProducer()
                    status("Fallo interno TIK; transporte detenido")
                    engine = null
                    if (projectMode) invalidateProject("Fallo interno; proyecto invalidado")
                }
                handler.postDelayed(this, 10)
            }
        }

    private fun inventory() {
        val all = midi.inventory()
        devices.clear()
        all.forEach { devices["midi:${it.id}"] = it }
        mutable.value =
            mutable.value.copy(
                devices =
                    devices.map { (key, d) -> DeviceChoice(key, d.label) } +
                        ble.entries.mapIndexed { index, (key, _) ->
                            DeviceChoice(key, "BLE descubierto ${index+1}")
                        }
            )
    }

    init {
        post {
            // Android already delivers inventory events on this Handler. Reposting a removal
            // would let an already queued open completion overtake its invalidation.
            midi.observe(handler, added = { onOwner { inventory() } }, removed = { removedId ->
                onOwner {
                    sessions.values
                        .filter { OpeningGuard.matchesRemoval(it.requestedId, it.device?.id, removedId) }
                        .toList()
                        .forEach { s ->
                            router.lost(s.id)
                            closeSession(s)
                        }
                    inventory()
                }
            })
            inventory()
        }
    }

    fun foreground(value: Boolean) = post {
        if (active == value) return@post
        invalidateProject("Cambio de ciclo de vida")
        active = value
        handler.removeCallbacks(pump)
        if (value) {
            inventory()
            handler.post(pump)
        } else {
            recording?.let { finishCapture(it, CaptureEnd.DISCONNECT) }
            stopScan()
            transport(Command.Stop)
            sessions.values.toList().forEach(::closeSession)
            status("Sesión cerrada al salir; requiere nueva selección y Rearmar")
        }
    }

    fun refresh() = post { inventory() }

    fun scan() = post {
        if (!active || scan != null) return@post
        if (
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT).any {
                context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
            }
        ) {
            status("Concede Dispositivos cercanos en Ajustes")
            return@post
        }
        val scanner =
            bluetooth?.adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
                ?: run {
                    status("Activa Bluetooth")
                    return@post
                }
        val token = ++scanEpoch
        ble.clear()
        val callback =
            object : ScanCallback() {
                override fun onScanResult(type: Int, result: ScanResult) = post {
                    if (token != scanEpoch || scan == null) return@post
                    if (ble.size < 30) ble["ble:${result.device.address}"] = result.device
                    inventory()
                }

                override fun onScanFailed(errorCode: Int) = post {
                    if (token == scanEpoch) {
                        stopScan()
                        status("Escaneo falló ($errorCode)")
                    }
                }
            }
        scan = callback
        try {
            scanner.startScan(
                listOf(
                    ScanFilter.Builder()
                        .setServiceUuid(
                            ParcelUuid(UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700"))
                        )
                        .build()
                ),
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                callback,
            )
        } catch (e: Exception) {
            stopScan()
            throw e
        }
        handler.postDelayed(
            {
                if (token == scanEpoch) {
                    stopScan()
                    publish()
                }
            },
            10000,
        )
        status("Buscando BLE-MIDI durante 10 segundos")
    }

    private fun stopScan() {
        scanEpoch++
        val old = scan
        scan = null
        if (old != null) runCatching { bluetooth?.adapter?.bluetoothLeScanner?.stopScan(old) }
    }

    fun open(key: String) = post {
        if (!active || sessions.size >= 8 || sessions.values.any { it.key == key }) {
            status("Máximo 8 sesiones; no reabrir un destino en cuarentena")
            return@post
        }
        val info = devices[key]
        val peripheral = ble[key]
        if (info == null && peripheral == null) return@post
        if (info != null && sessions.values.any { OpeningGuard.matchesRemoval(it.requestedId, it.device?.id, info.id) }) {
            status("Identidad del dispositivo ya reservada; no abrir sustituto")
            return@post
        }
        invalidateProject("Cambio de sesiones")
        val s = Session("R${++serial}", key, info?.id)
        sessions[s.id] = s
        val token = ++s.generation
        val listener: (RouterMidiDevice?) -> Unit = { opened ->
            handler.post {
                // Re-enumerate on the owner executor; the cached list may precede removal.
                // A BLE direct open may not yet be enumerated, unlike a requested USB ID.
                val returnedId = opened?.id
                val requestedPresent =
                    if (s.requestedId == null) true
                    else runCatching {
                        inventory()
                        devices.values.any { it.id == s.requestedId }
                    }.getOrDefault(false)
                val accepted = OpeningGuard.canAccept(
                    s.requestedId, returnedId, token, s.generation,
                    active && !disposed.get(), s.closing, requestedPresent,
                    s.requestedId == null || requestedPresent,
                )
                if (!accepted) {
                    s.opening = false
                    s.device = opened
                    closeUnattached(s)
                    status("Apertura descartada; cierre pendiente de confirmar")
                    publish()
                    return@post
                }
                s.opening = false
                if (opened == null) {
                    sessions.remove(s.id)
                    status("No se pudo abrir el dispositivo")
                } else if (
                    sessions.values.any {
                        it !== s && OpeningGuard.matchesRemoval(it.requestedId, it.device?.id, opened.id)
                    }
                ) {
                    s.device = opened
                    closeUnattached(s)
                    status("Dispositivo ya abierto; usa su ruta existente")
                } else {
                    s.device = opened
                    s.label = opened.name.take(40).ifBlank { "Dispositivo MIDI" }
                    status("Selecciona TX/RX; TX requiere Rearmar explícito")
                }
                publish()
            }
        }
        try {
            if (peripheral != null) midi.openBluetooth(peripheral, listener)
            else info!!.open(listener)
        } catch (e: Exception) {
            s.generation++
            sessions.remove(s.id)
            throw e
        }
        handler.postDelayed(
            {
                if (s.device == null && !s.closing && s.generation == token) {
                    closeSession(s)
                    status("Apertura agotada (10 s); plaza retenida hasta callback tardío")
                    publish()
                }
            },
            10000,
        )
    }

    fun bind(id: String, number: Int) = post {
        val s = sessions[id] ?: return@post
        val device = s.device ?: return@post
        if (!active || s.closing || s.opening || s.closeUncertain || s.tx != null || s.binding) return@post
        invalidateProject("Cambio TX")
        s.binding = true
        val token = s.generation
        io.execute {
            val port = synchronized(s.resources) {
                if (s.closing) null else runCatching { device.openTx(number) }.getOrNull()
            }
            handler.post {
                s.binding = false
                if (disposed.get() || !active || s.closing || token != s.generation) {
                    closeUnattached(s, port)
                    return@post
                }
                if (port == null) {
                    status("TX ocupado/no disponible")
                    publish()
                    return@post
                }
                try {
                    router.attach(
                        id,
                        "device:${device.id}/input:$number",
                        object : OutputPort {
                            override fun send(bytes: ByteArray) = port.send(bytes)

                            override fun close() {
                                closeSessionResources(s, port)
                            }
                        },
                        onCloseUncertain = {
                            handler.post {
                                quarantine(s)
                                publish()
                            }
                        },
                        onClosed = {
                            handler.post {
                                if (router.forget(id)) sessions.remove(id)
                                publish()
                            }
                        },
                    )
                    invalidateProject("TX vinculado")
                    s.tx = number
                    status("TX READY_DISARMED; elige canal y Rearmar")
                } catch (_: Exception) {
                    closeUnattached(s, port)
                    status("No se puede duplicar/sustituir el puerto ni superar su límite")
                }
                publish()
            }
        }
    }

    fun monitor(id: String, number: Int) = post {
        val s = sessions[id] ?: return@post
        val device = s.device ?: return@post
        if (!active || s.closing || s.opening || s.closeUncertain || s.rx != null) return@post
        val parser =
            MidiInput(
                onNote = { note ->
                    event(
                        "${s.id} RX ${if(note.on)"ON" else "OFF"} ch${note.channel} ${note.pitch} v${note.velocity}"
                    )
                }
            )
        rxSerial = Math.incrementExact(rxSerial)
        val rx = Rx(number, parser, rxSerial)
        s.rx = rx
        rx.token = parser.recover()
        val generation = s.generation
        io.execute {
            val token = rx.token
            val output = synchronized(s.resources) {
                if (s.closing) null else {
                    val opened = runCatching { device.openRx(number) }.getOrNull()
                    rx.port = opened
                    runCatching {
                        opened?.connect(
                        object : MidiReceiver() {
                            override fun onSend(
                                msg: ByteArray,
                                offset: Int,
                                count: Int,
                                timestamp: Long,
                            ) {
                                val take = rx.take
                                val receipt = take?.let { captureClock.nowNs() }
                                if (disposed.get()) return
                                val monitoring = parser.offer(token, msg, offset, count)
                                if (take != null && receipt != null && monitoring) {
                                    // Receipt time cannot establish which take an unstamped event belongs to on reused RX.
                                    val stamp = when {
                                        timestamp != 0L -> timestamp
                                        !take.view.source.requiresTimestamp -> receipt
                                        else -> null
                                    }
                                    if ((stamp == null || stamp in take.startedNs..receipt) &&
                                        take.ingress.offer(stamp, msg, offset, count)) {
                                        post { drainCapture(take) }
                                    }
                                }
                                if (!monitoring) return
                                if (rx.pending.compareAndSet(false, true))
                                    handler.post {
                                        rx.pending.set(false)
                                        if (!s.closing && s.generation == generation)
                                            parser.drain(token)
                                        publish()
                                    }
                            }
                        }
                    )
                }
                    .onFailure { parser.invalidate("RX_CONNECT_FAILED") }
                    opened
                }
            }
            handler.post {
                if (disposed.get() || s.closing || s.generation != generation) {
                    parser.invalidate("CLOSED")
                    if (s.closeUncertain) quarantine(s)
                } else if (output == null) {
                    parser.invalidate("RX_OPEN_FAILED")
                    s.rx = null
                    status("RX no disponible")
                } else {
                    rx.connected = parser.ready
                }
                publish()
            }
        }
    }

    // Recovery requires a fresh receiver callback/token; never reuse a stale drain.
    fun recoverRx(id: String) = post {
        val s = sessions[id] ?: return@post
        val rx = s.rx ?: return@post
        if (s.closing || s.rxRecovering || rx.port == null) return@post
        recording?.takeIf { it.rx === rx }?.let { finishCapture(it, CaptureEnd.DISCONNECT) }
        s.rxRecovering = true
        rx.parser.invalidate("REOPENING")
        io.execute {
            val clean = synchronized(s.resources) {
                if (s.closing) true else {
                    val port = rx.port
                    rx.port = null
                    runCatching { closeResourcesChecked(port) }.isSuccess.also {
                        if (!it) s.closeUncertain = true
                    }
                }
            }
            post {
                s.rxRecovering = false
                if (!clean) {
                    closeSession(s)
                    quarantine(s)
                } else if (!s.closing) {
                    if (s.rx === rx) s.rx = null
                    monitor(id, rx.number)
                }
            }
        }
    }

    fun channel(id: String, value: Int) = post {
        val s = sessions[id] ?: return@post
        recording?.takeIf { it.session === s && it.lease.channel != value.coerceIn(1, 16) }
            ?.let { finishCapture(it, CaptureEnd.DISCONNECT) }
        manualOff(s)
        invalidateProject("Cambio de canal")
        s.channel = value.coerceIn(1, 16)
    }

    fun setRole(id: String, role: RouteRole) = post {
        val s = sessions[id] ?: return@post
        if (!active || projectBusy || s.closing || s.manualChannel != null ||
            (engine?.snapshot()?.state ?: TransportState.STOPPED) != TransportState.STOPPED) return@post
        val v = projectRoutes().singleOrNull { it.route == id && it.connected } ?: return@post
        if (v.queued != 0 || v.inFlight || v.pendingCleanup != 0 || v.possible.isNotEmpty()) return@post
        invalidateProject("Perfil declarado cambiado")
        s.profile = RouteProfile(v.route, v.session, v.generation, role, setOf(s.channel), s.mono)
        status("Perfil declarado: ${role.name}; no verificado físicamente")
    }

    fun setMono(id: String, enabled: Boolean) = post {
        val s = sessions[id] ?: return@post
        if (!active || s.closing || s.opening || s.binding || s.closeUncertain || s.tx == null) return@post
        if (s.mono == enabled) return@post
        if ((engine?.snapshot()?.state ?: TransportState.STOPPED) != TransportState.STOPPED ||
            s.manualChannel != null || projectBusy) {
            status("Cambiar MONO requiere Stop y ninguna nota manual")
            return@post
        }
        val view = router.snapshot().singleOrNull { it.route == id }
        if (view == null || !view.connected || view.queued != 0 || view.inFlight ||
            view.pendingCleanup != 0 || view.possible.isNotEmpty()) {
            status("MONO requiere ruta limpia")
            return@post
        }
        invalidateProject("Modo MONO cambiado")
        s.mono = enabled
        status(if (enabled) "MONO LAST seleccionado; aplica el proyecto" else "Ruta polifónica seleccionada")
    }

    fun rearm(id: String) = post {
        val s = sessions[id] ?: return@post
        if (!active || s.closing || s.opening || s.closeUncertain || s.tx == null) return@post
        invalidateProject("Rearme solicitado")
        status(
            if (router.rearm(id, setOf(s.channel))) "Armado: espera ataques nuevos"
            else "Rearme bloqueado: envío/limpieza pendiente o destino no verificable"
        )
    }

    fun noteOn(id: String) = post {
        val s = sessions[id] ?: return@post
        if (!active || s.closing || recording != null) return@post
        invalidateProject("Nota manual")
        manualOff(s)
        val a =
            router.submit(
                Intent(
                    id,
                    ProducerOwner("manual", id),
                    Kind.ON,
                    s.channel,
                    60,
                    logicalNs = clock.nowNs(),
                )
            )
        if (a is Admission.Recorded) s.manualChannel = s.channel
        else status("Ataque rechazado: Rearmar o resolver la limpieza")
    }

    private fun manualOff(s: Session) {
        val channel = s.manualChannel ?: return
        s.manualChannel = null
        router.submit(
            Intent(
                s.id,
                ProducerOwner("manual", s.id),
                Kind.OFF,
                channel,
                60,
                logicalNs = clock.nowNs(),
            )
        )
    }

    fun noteOff(id: String) = post {
        invalidateProject("Fin de nota manual")
        sessions[id]?.let(::manualOff)
    }

    fun panic(id: String) = post {
        val s = sessions[id] ?: return@post
        recording?.takeIf { it.session === s }?.let { finishCapture(it, CaptureEnd.PANIC) }
        invalidateProject("PANIC local")
        router.panic(id, setOf(s.channel))
        s.manualChannel = null
        status("PANIC local; canal desarmado. Retorno Android ≠ silencio físico")
    }

    fun panicAll() = post {
        recording?.let { finishCapture(it, CaptureEnd.PANIC) }
        invalidateProject("PANIC global")
        router.panicAll()
        sessions.values.forEach { it.manualChannel = null }
        status("PANIC global; todas las rutas desarmadas")
    }

    // Conservative I02-B policy: route/transport changes revoke the loaded project.
    // No implicit return to the diagnostic phrase, and no hot-swap or resume yet.
    private fun invalidateProject(reason: String) {
        projectRevision++
        preparedProject = null
        pendingRoute = null
        authorizedRoute = null
        monoSink?.retire()
        monoSink = null
        if (!projectMode) return
        router.stopProducer()
        try {
            engine?.process(listOf(Request(++request, Command.Stop)))
        } finally {
            engine = null
            projectStatus = "$reason · aplica el proyecto de nuevo"
        }
    }

    private fun projectRoutes(): List<RouteView> = router.snapshot().map { view ->
        val s = sessions[view.route]
        // Keep aliases in the snapshot even when not selectable.
        if (s == null || s.closing || s.opening || s.binding || s.closeUncertain || s.tx == null ||
            s.manualChannel != null) view.copy(connected = false, armed = emptySet())
        else view.copy(armed = view.armed.intersect(setOf(s.channel)))
    }

    private fun profilesFor(settings: List<HeadSettings>): List<RouteProfile> =
        settings.map { it.route }.distinct().sorted().mapNotNull { id ->
            val s = sessions[id] ?: return@mapNotNull null
            s.profile?.copy(monoEnabled = s.mono)
        }

    private fun describeIssue(issue: RouteIssue): String =
        "${issue.heads.joinToString(",")} · ${when (issue.code) {
            RouteIssueCode.UNKNOWN_CAPACITY -> "Capacidad del instrumento no verificada"
            RouteIssueCode.SHARED_CHANNEL -> "Canal compartido"
            RouteIssueCode.ASSIGNMENT_CHANGED -> "Asignación modificada"
            RouteIssueCode.MONO_REQUIRED -> "Activa MONO para TD-3"
            RouteIssueCode.CONTROL_ONLY -> "Destino reservado a control"
            RouteIssueCode.PROFILE_STALE -> "Perfil caducado: vuelve a declararlo"
            else -> issue.code.name
        }}"

    private fun recheck(p: RouteProposal): Boolean {
        if (p.id != projectRevision) return false
        val profiles = profilesFor(p.settings)
        if (profiles != p.profiles) return false
        val report = SmartRoute.inspect(p.settings, projectRoutes(), profiles, p.previous)
        return !report.blocked && report == p.report
    }

    /** Snapshot on caller; all approval and route checks belong to Handler owner. */
    fun applyProject(draft: EditorDraft, heads: List<HeadSettings>) {
        val source = draft.copy(notes = draft.notes.toList())
        val settings = heads.toList()
        post {
            if (!active || projectBusy || recording != null ||
                (engine?.snapshot()?.state ?: TransportState.STOPPED) != TransportState.STOPPED
            ) {
                projectStatus = "Aplicar requiere STOPPED y compilador libre"
                return@post
            }
            projectMode = true
            invalidateProject("Nueva solicitud")
            val profiles = profilesFor(settings)
            val previous = lastAssignments.toList()
            val report = SmartRoute.inspect(settings, projectRoutes(), profiles, previous)
            if (report.blocked) {
                projectStatus = "SMART ROUTE bloqueado · " + report.issues.filter { it.severity == RouteSeverity.BLOCK }.joinToString("; ", transform = ::describeIssue)
                return@post
            }
            val proposal = RouteProposal(projectRevision, source, settings, previous, profiles, report)
            if (report.confirmationRequired) {
                pendingRoute = proposal
                projectStatus = "SMART ROUTE · confirmación necesaria"
            } else startCompilation(proposal)
        }
    }

    fun confirmRoute(id: Long) = post {
        val p = pendingRoute ?: return@post
        if (p.id != id) return@post
        pendingRoute = null
        if (!active || projectBusy || (engine?.snapshot()?.state ?: TransportState.STOPPED) != TransportState.STOPPED ||
            !recheck(p)) {
            invalidateProject("Confirmación caducada")
            return@post
        }
        startCompilation(p)
    }

    fun cancelRoute(id: Long) = post {
        if (pendingRoute?.id == id) invalidateProject("Confirmación cancelada")
    }

    private fun startCompilation(proposal: RouteProposal) {
            if (!recheck(proposal)) {
                invalidateProject("Propuesta caducada")
                return
            }
            val source = proposal.source
            val settings = proposal.settings
            val revision = proposal.id
            val routes = projectRoutes()
            val selectedMono = settings.map { it.route }.toSet()
            val targets = routes.filter { it.route in selectedMono && sessions[it.route]?.mono == true }.mapNotNull { v ->
                sessions[v.route]?.let { MonoTarget(v.route, v.session, v.generation, it.channel) }
            }
            projectBusy = true
            projectStatus = "Preparando proyecto…"
            try {
                projectWorker.execute {
                    val result = try {
                        StoppedProjectBridge.prepare(source, settings, routes, revision)
                    } catch (_: Exception) {
                        StoppedProjectBridge.Preparation.Rejected("COMPILE_FAILED")
                    }
                    post {
                        projectBusy = false
                        if (!active || projectRevision != revision || !projectMode) {
                            projectStatus = "Solicitud caducada; aplica de nuevo"
                            return@post
                        }
                        if (!recheck(proposal)) {
                            invalidateProject("Rutas cambiadas durante compilación")
                            return@post
                        }
                        when (result) {
                            is StoppedProjectBridge.Preparation.Rejected -> {
                                projectStatus = "${result.reason} · omitidas ${result.omissions.size}"
                            }
                            is StoppedProjectBridge.Preparation.Ready -> {
                                val adapter = if (targets.isEmpty()) null else MonoProjectSink(router, targets)
                                val candidate = TikEngine(Project(emptyList(), emptyList()), clock, intentSink = adapter ?: router)
                                when (val applied = StoppedProjectBridge.apply(result.value, candidate, projectRoutes(), projectRevision)) {
                                    is StoppedProjectBridge.Application.Rejected -> projectStatus = applied.reason
                                    is StoppedProjectBridge.Application.Applied -> {
                                        engine = candidate
                                        monoSink = adapter
                                        preparedProject = result.value
                                        authorizedRoute = proposal
                                        lastAssignments = proposal.report.assignments.toList()
                                        projectStatus = "Proyecto aplicado · omitidas ${applied.omissions.size} · Play explícito"
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: java.util.concurrent.RejectedExecutionException) {
                projectBusy = false
                projectStatus = "Compilador no disponible; sin proyecto aplicado"
            }
    }

    fun useDiagnostic() = post {
        if (projectBusy || (engine?.snapshot()?.state ?: TransportState.STOPPED) != TransportState.STOPPED)
            return@post
        invalidateProject("Diagnóstico solicitado")
        projectMode = false
        projectStatus = "Diagnóstico C4"
    }

    private fun transportProject(command: Command) {
        when (command) {
            Command.Stop, Command.Pause -> {
                // Initial project path does not support Pause/Resume; release safely.
                invalidateProject(if (command == Command.Pause) "Pause detiene I02-B" else "Stop")
            }
            Command.Play -> {
                if (!active) return
                if (engine?.snapshot()?.state == TransportState.PLAYING) return
                val prepared = preparedProject
                val current = engine
                if (projectBusy || prepared == null || current == null) {
                    invalidateProject("Play rechazado: falta proyecto válido")
                    return
                }
                val authorization = authorizedRoute
                if (authorization == null || !recheck(authorization)) {
                    invalidateProject("SMART ROUTE · autorización caducada")
                    return
                }
                val rejection = StoppedProjectBridge.checkRoutes(prepared, projectRoutes(), projectRevision)
                if (rejection != null || current.snapshot().state != TransportState.STOPPED) {
                    invalidateProject(rejection ?: "Transporte no detenido")
                    return
                }
                router.playProducer()
                val accepted = current.process(listOf(Request(++request, Command.Play))).single().accepted
                if (!accepted || current.snapshot().state != TransportState.PLAYING)
                    invalidateProject("Play rechazado por TIK")
                else {
                    monoSink?.flush()
                    projectStatus = "Proyecto en reproducción"
                }
            }
            else -> Unit
        }
    }

    private fun transport(command: Command) {
        val take = recording
        if (take != null) {
            when (command) {
                Command.Play -> return
                Command.Stop, Command.Pause -> finishCapture(take, CaptureEnd.STOP)
                else -> Unit
            }
        }
        if (projectMode) {
            transportProject(command)
            return
        }
        if (command == Command.Stop || command == Command.Pause)
            router.stopProducer(preserveResume = command == Command.Pause)
        if (command == Command.Play) {
            if (!active) return
            val routes = sessions.values.filter { it.tx != null && !it.closing }
            if (engine == null) {
                if (routes.isEmpty()) {
                    status("Conecta al menos un TX")
                    return
                }
                engine =
                    TikEngine(
                        Project(
                            listOf(Phrase("probe", 960, listOf(Note("c4", 0, 240, 60)))),
                            routes.map { Head(it.id, "probe", it.id, it.channel) },
                        ),
                        clock,
                        intentSink = router,
                    )
            }
            router.playProducer()
        }
        engine?.process(listOf(Request(++request, command)))
        if (command == Command.Stop) engine = null
    }

    fun play() = post { transport(Command.Play) }

    fun pause() = post { transport(Command.Pause) }

    fun stop() = post { transport(Command.Stop) }

    fun disconnect(id: String) = post { sessions[id]?.let(::closeSession) }

    private fun closeSession(s: Session) {
        if (s.closing) return
        recording?.takeIf { it.session === s }?.let { finishCapture(it, CaptureEnd.DISCONNECT) }
        invalidateProject("Cierre de ruta")
        s.closing = true
        s.generation++
        s.rx?.parser?.invalidate("CLOSED")
        if (s.tx != null) router.detach(s.id)
        else if (!s.binding && !s.opening) closeUnattached(s)
        status("Cerrando al terminar I/O; cualquier incertidumbre conserva la cuarentena")
    }

    override fun close() {
        if (!disposed.compareAndSet(false, true)) return
        handler.post {
            active = false
            recording?.let { finishCapture(it, CaptureEnd.DISCONNECT) }
            handler.removeCallbacks(pump)
            stopScan()
            transport(Command.Stop)
            (projectWorker as? ExecutorService)?.shutdown()
            sessions.values.toList().forEach(::closeSession)
            router.close()
            midi.stopObserving()
            // Callback handler and bounded I/O pool remain available for late close completions.
            // No join/interrupt can claim cancellation of a blocked Android send.
        }
    }
}
