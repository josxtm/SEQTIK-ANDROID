package org.mwave.seqtik.probe.router

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.*
import android.os.*
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
)

data class RouterState(
    val devices: List<DeviceChoice> = emptyList(),
    val rows: List<RouterRow> = emptyList(),
    val status: String = "Añade una ruta USB o BLE",
    val transport: String = "STOPPED",
    val scanning: Boolean = false,
    val events: List<String> = emptyList(),
)

@SuppressLint("MissingPermission") // Checked at BLE entry; revocation handled as a session failure.
class RouterController(private val context: Context) : AutoCloseable {
    private val thread = HandlerThread("SEQTIK-TIK-owner").apply { start() }
    private val handler = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())
    private val io =
        Executors.newFixedThreadPool(8) { r ->
            Thread(r, "SEQTIK-open-close").apply { isDaemon = true }
        }
    private val disposed = AtomicBoolean(false)
    private val clock = Clock { SystemClock.elapsedRealtimeNanos() }
    private val router = MidiRouter(clock)
    private val manager = context.getSystemService(MidiManager::class.java)
    private val bluetooth = context.getSystemService(BluetoothManager::class.java)
    private val mutable = MutableStateFlow(RouterState())
    val state = mutable.asStateFlow()
    private val devices = linkedMapOf<String, MidiDeviceInfo>()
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

    private class Session(val id: String, val key: String, val requestedId: Int?) {
        var generation = 0L
        var opening = true
        var rxRecovering = false
        var device: MidiDevice? = null
        var label = id
        var channel = 1
        var tx: Int? = null
        var binding = false
        @Volatile var closing = false
        @Volatile var closeUncertain = false
        val resources = Any()
        @Volatile var rx: Rx? = null
        var manualChannel: Int? = null
    }

    private class Rx(val number: Int, val parser: MidiInput) {
        @Volatile var port: MidiOutputPort? = null
        val pending = AtomicBoolean(false)
        @Volatile var token = 0L
    }

    private fun status(text: String) {
        mutable.value = mutable.value.copy(status = text)
    }

    private fun event(text: String) {
        if (log.size == 100) log.removeFirst()
        log.addLast(text)
    }

    private fun post(action: () -> Unit) {
        if (disposed.get()) return
        handler.post {
            if (!disposed.get()) {
                try {
                    action()
                } catch (_: Exception) {
                    status("Operación fallida; revisa enlace/permisos. Silencio sin confirmar")
                }
                publish()
            }
        }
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
                        val ports = s.device?.info?.ports?.toList().orEmpty()
                        RouterRow(
                            s.id,
                            s.label,
                            ports
                                .filter { it.type == MidiDeviceInfo.PortInfo.TYPE_INPUT }
                                .map { PortChoice(it.portNumber, "TX ${it.portNumber+1}") },
                            ports
                                .filter { it.type == MidiDeviceInfo.PortInfo.TYPE_OUTPUT }
                                .map { PortChoice(it.portNumber, "RX ${it.portNumber+1}") },
                            s.channel,
                            s.tx,
                            s.rx?.number,
                            views[s.id],
                            if (s.closeUncertain) "CLOSE_UNCERTAIN · plaza retenida"
                            else s.rx?.parser?.reason ?: "RX desactivado",
                        )
                    },
                scanning = scan != null,
                transport = engine?.snapshot()?.state?.name ?: "STOPPED",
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
                    router.watchdog()
                    engine?.process(emptyList())
                    sessions.values
                        .filter { it.closing && it.tx != null }
                        .toList()
                        .forEach { if (router.forget(it.id)) sessions.remove(it.id) }
                    if (clock.nowNs() - lastPublish >= 100_000_000) {
                        publish()
                        lastPublish = clock.nowNs()
                    }
                } catch (_: Exception) {
                    router.stopProducer()
                    status("Fallo interno TIK; transporte detenido")
                    engine = null
                }
                handler.postDelayed(this, 10)
            }
        }

    private fun inventory() {
        val all =
            if (Build.VERSION.SDK_INT >= 33)
                manager
                    ?.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
                    ?.toList()
                    .orEmpty()
            else {
                @Suppress("DEPRECATION") manager?.devices?.toList().orEmpty()
            }
        devices.clear()
        all.filter {
                it.type == MidiDeviceInfo.TYPE_USB || it.type == MidiDeviceInfo.TYPE_BLUETOOTH
            }
            .take(64)
            .forEach { devices["midi:${it.id}"] = it }
        mutable.value =
            mutable.value.copy(
                devices =
                    devices.map { (key, d) ->
                        DeviceChoice(
                            key,
                            "${if(d.type==MidiDeviceInfo.TYPE_USB)"USB" else "BLE"} · ${d.properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty().take(48)}",
                        )
                    } +
                        ble.entries.mapIndexed { index, (key, _) ->
                            DeviceChoice(key, "BLE descubierto ${index+1}")
                        }
            )
    }

    private val deviceCallback =
        object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(info: MidiDeviceInfo) = post { inventory() }

            override fun onDeviceRemoved(info: MidiDeviceInfo) = post {
                sessions.values
                    .filter { OpeningGuard.matchesRemoval(it.requestedId, it.device?.info?.id, info.id) }
                    .toList()
                    .forEach { s ->
                        router.lost(s.id)
                        closeSession(s)
                    }
                inventory()
            }
        }

    init {
        post {
            if (Build.VERSION.SDK_INT >= 33)
                manager?.registerDeviceCallback(
                    MidiManager.TRANSPORT_MIDI_BYTE_STREAM,
                    { handler.post(it) },
                    deviceCallback,
                )
            else {
                @Suppress("DEPRECATION") manager?.registerDeviceCallback(deviceCallback, handler)
            }
            inventory()
        }
    }

    fun foreground(value: Boolean) = post {
        if (active == value) return@post
        active = value
        handler.removeCallbacks(pump)
        if (value) {
            inventory()
            handler.post(pump)
        } else {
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
        if (info != null && sessions.values.any { OpeningGuard.matchesRemoval(it.requestedId, it.device?.info?.id, info.id) }) {
            status("Identidad del dispositivo ya reservada; no abrir sustituto")
            return@post
        }
        val s = Session("R${++serial}", key, info?.id)
        sessions[s.id] = s
        val token = ++s.generation
        val listener =
            MidiManager.OnDeviceOpenedListener { opened ->
                handler.post {
                    // Re-enumerate on the owner executor; the cached list may precede removal.
                    // A BLE direct open may not yet be enumerated, unlike a requested USB ID.
                    val returnedId = opened?.info?.id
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
                            it !== s && OpeningGuard.matchesRemoval(it.requestedId, it.device?.info?.id, opened.info.id)
                        }
                    ) {
                        s.device = opened
                        closeUnattached(s)
                        status("Dispositivo ya abierto; usa su ruta existente")
                    } else {
                        s.device = opened
                        s.label =
                            "${s.id} · ${opened.info.properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty().take(40)}"
                        status("Selecciona TX/RX; TX requiere Rearmar explícito")
                    }
                    publish()
                }
            }
        try {
            if (peripheral != null) manager?.openBluetoothDevice(peripheral, listener, main)
            else manager?.openDevice(info!!, listener, main)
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
        s.binding = true
        val token = s.generation
        io.execute {
            val port = synchronized(s.resources) {
                if (s.closing) null else runCatching { device.openInputPort(number) }.getOrNull()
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
                        "device:${device.info.id}/input:$number",
                        object : OutputPort {
                            override fun send(bytes: ByteArray) = port.send(bytes, 0, bytes.size)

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
        val rx = Rx(number, parser)
        s.rx = rx
        rx.token = parser.recover()
        val generation = s.generation
        io.execute {
            val token = rx.token
            val output = synchronized(s.resources) {
                if (s.closing) null else {
                    val opened = runCatching { device.openOutputPort(number) }.getOrNull()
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
                                if (disposed.get()) return
                                if (!parser.offer(token, msg, offset, count)) return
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
        manualOff(s)
        s.channel = value.coerceIn(1, 16)
    }

    fun rearm(id: String) = post {
        val s = sessions[id] ?: return@post
        status(
            if (router.rearm(id, setOf(s.channel))) "Armado: espera ataques nuevos"
            else "Rearme bloqueado: envío/limpieza pendiente o destino no verificable"
        )
    }

    fun noteOn(id: String) = post {
        val s = sessions[id] ?: return@post
        if (!active || s.closing) return@post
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

    fun noteOff(id: String) = post { sessions[id]?.let(::manualOff) }

    fun panic(id: String) = post {
        val s = sessions[id] ?: return@post
        router.panic(id, setOf(s.channel))
        s.manualChannel = null
        status("PANIC local; canal desarmado. Retorno Android ≠ silencio físico")
    }

    fun panicAll() = post {
        router.panicAll()
        sessions.values.forEach { it.manualChannel = null }
        status("PANIC global; todas las rutas desarmadas")
    }

    private fun transport(command: Command) {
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
            handler.removeCallbacks(pump)
            stopScan()
            transport(Command.Stop)
            sessions.values.toList().forEach(::closeSession)
            router.close()
            manager?.unregisterDeviceCallback(deviceCallback)
            // Callback handler and bounded I/O pool remain available for late close completions.
            // No join/interrupt can claim cancellation of a blocked Android send.
        }
    }
}
