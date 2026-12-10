package org.mwave.seqtik.probe.midi

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.*
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.ParcelUuid
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mwave.seqtik.probe.core.*

// IDs stay in memory; the monitor uses aliases, never MAC addresses or serial numbers.
data class DeviceChoice(val key: String, val label: String)

data class PortChoice(val number: Int, val label: String)

data class ProbeState(
    val devices: List<DeviceChoice> = emptyList(),
    val ports: List<PortChoice> = emptyList(),
    val receivePorts: List<PortChoice> = emptyList(),
    val selectedKey: String? = null,
    val selectedPort: Int? = null,
    val receivePort: Int? = null,
    val channel: Int = 1,
    val status: String = "Selecciona un dispositivo",
    val ready: Boolean = false,
    val active: Boolean = false,
    val scanning: Boolean = false,
    val events: List<ProbeEvent> = emptyList(),
    val capabilities: String = "",
)

@SuppressLint(
    "MissingPermission"
) // Runtime checks plus SecurityException handling at each BLE entry point.
class AndroidMidiController(private val context: Context) : AutoCloseable {
    private val worker = HandlerThread("SEQTIK-MIDI").apply { start() }
    private val handler = Handler(worker.looper)
    private val main = Handler(Looper.getMainLooper())
    private val disposed = AtomicBoolean(false)
    private val pendingRx = AtomicInteger(0)
    private val droppedRx = AtomicInteger(0)
    private val manager = context.getSystemService(MidiManager::class.java)
    private val bluetooth = context.getSystemService(BluetoothManager::class.java)
    private val journal = EventJournal()
    private val session = ProbeSession(journal)
    private val generation = Generation()
    private val notes =
        TimedProbe(session) { delay, action ->
            handler.postDelayed(
                {
                    action()
                    publish()
                },
                delay,
            )
        }
    private val scanGeneration = Generation()
    private var activeScanCallback: ScanCallback? = null
    private val devices = linkedMapOf<String, MidiDeviceInfo>()
    private val ble = ScanCatalog<BluetoothDevice>()
    private val aliases = linkedMapOf<String, String>()
    private var device: MidiDevice? = null
    private var receiverPort: MidiOutputPort? = null
    private var scanning = false
    private var opening = false
    private var foreground = true
    private val mutable = MutableStateFlow(ProbeState())
    val state = mutable.asStateFlow()

    private fun execute(action: () -> Unit) {
        if (!disposed.get())
            handler.post {
                if (!disposed.get()) {
                    try {
                        action()
                    } catch (_: SecurityException) {
                        fail("Permiso revocado. Revisa Dispositivos cercanos")
                    } catch (_: Exception) {
                        fail("Fallo MIDI. Desconecta y vuelve a seleccionar la ruta")
                    }
                    publish()
                }
            }
    }

    private fun status(text: String) {
        mutable.value = mutable.value.copy(status = text)
    }

    private fun publish() {
        if (session.uncertain && device != null)
            status("Entrega incierta. Reconecta y comprueba el silencio del instrumento")
        mutable.value =
            mutable.value.copy(
                channel = session.channel,
                ready = session.ready,
                active = session.active,
                scanning = scanning,
                events = journal.snapshot(),
            )
    }

    private fun fail(message: String) {
        opening = false
        stopScan()
        closeRoute()
        status(message)
        journal.add("—", "ERROR", message)
    }

    private val callback =
        object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(info: MidiDeviceInfo) = execute { inventory() }

            override fun onDeviceRemoved(info: MidiDeviceInfo) = execute {
                if (
                    device?.info?.id == info.id ||
                        (opening && mutable.value.selectedKey == "midi:${info.id}")
                ) {
                    closeRoute(removed = true)
                    mutable.value =
                        mutable.value.copy(
                            ports = emptyList(),
                            receivePorts = emptyList(),
                            selectedPort = null,
                            receivePort = null,
                        )
                    status("Dispositivo retirado. Comprueba el silencio en el instrumento")
                }
                inventory()
            }

            override fun onDeviceStatusChanged(value: MidiDeviceStatus) = execute { inventory() }
        }

    init {
        execute {
            val pm = context.packageManager
            mutable.value =
                mutable.value.copy(
                    capabilities =
                        listOf(
                                "MIDI" to PackageManager.FEATURE_MIDI,
                                "USB host" to PackageManager.FEATURE_USB_HOST,
                                "BLE" to PackageManager.FEATURE_BLUETOOTH_LE,
                            )
                            .joinToString(" · ") { (name, feature) ->
                                "$name ${if (pm.hasSystemFeature(feature)) "sí" else "no"}"
                            }
                )
            inventory()
            if (Build.VERSION.SDK_INT >= 33) {
                manager?.registerDeviceCallback(
                    MidiManager.TRANSPORT_MIDI_BYTE_STREAM,
                    { task -> handler.post(task) },
                    callback,
                )
            } else {
                @Suppress("DEPRECATION") manager?.registerDeviceCallback(callback, handler)
            }
            inventory()
            if (manager == null) status("Servicio MIDI no disponible en este dispositivo")
        }
    }

    private fun inventory() {
        val current =
            if (Build.VERSION.SDK_INT >= 33) {
                manager
                    ?.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
                    ?.toList()
                    .orEmpty()
            } else {
                @Suppress("DEPRECATION") manager?.devices?.toList().orEmpty()
            }
        devices.clear()
        current
            .filter {
                it.type == MidiDeviceInfo.TYPE_USB || it.type == MidiDeviceInfo.TYPE_BLUETOOTH
            }
            .forEach { info ->
                // An opened BLE bridge has its own row already.
                if (
                    info.type != MidiDeviceInfo.TYPE_BLUETOOTH ||
                        device?.info?.id != info.id ||
                        mutable.value.selectedKey?.startsWith("ble:") != true
                ) {
                    devices["midi:${info.id}"] = info
                }
            }
        val rows =
            devices.map { (key, info) ->
                val transport = if (info.type == MidiDeviceInfo.TYPE_USB) "USB" else "BLE"
                val alias = aliases.getOrPut(key) { "$transport ${aliases.size + 1}" }
                val name =
                    info.properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty().take(60)
                DeviceChoice(key, "$alias · $name")
            } +
                ble.entries().map { (key, peripheral) ->
                    val alias = aliases.getOrPut(key) { "BLE ${aliases.size + 1}" }
                    val name = if (hasBlePermission()) peripheral.name.orEmpty().take(60) else ""
                    DeviceChoice(
                        key,
                        "$alias · $name${if (!ble.isCurrentResult(key)) " · seleccionado" else ""}",
                    )
                }
        mutable.value = mutable.value.copy(devices = rows)
    }

    fun refresh() = execute { inventory() }

    fun permissionResult(granted: Boolean) = execute {
        if (granted) startScan()
        else {
            stopScan()
            status("Permiso BLE denegado. Puedes utilizar USB o concederlo desde Ajustes")
        }
    }

    private fun hasBlePermission(): Boolean =
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT).all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }

    private fun scanCallback(token: Long) =
        object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = execute {
                if (!scanning || !scanGeneration.accepts(token)) return@execute
                val key = "ble:${result.device.address}"
                ble.offer(key, result.device)
                inventory()
            }

            override fun onScanFailed(errorCode: Int) = execute {
                if (!scanGeneration.accepts(token)) return@execute
                stopScan()
                status("Escaneo BLE falló ($errorCode). Reintenta con Bluetooth activo")
            }
        }

    private var scanTimeout: Runnable? = null

    fun scan() = execute { startScan() }

    private fun startScan() {
        if (!foreground || scanning) return
        if (!hasBlePermission()) {
            status("Concede Dispositivos cercanos para buscar BLE-MIDI")
            return
        }
        val adapter = bluetooth?.adapter
        if (adapter?.isEnabled != true) {
            status("Activa Bluetooth para buscar BLE-MIDI")
            return
        }
        val scanner =
            adapter.bluetoothLeScanner
                ?: run {
                    status("Escáner BLE no disponible")
                    return
                }
        ble.beginScan()
        inventory()
        val token = scanGeneration.next()
        val scanCallback = scanCallback(token)
        activeScanCallback = scanCallback
        scanning = true
        scanner.startScan(
            listOf(
                ScanFilter.Builder()
                    .setServiceUuid(
                        ParcelUuid(UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700"))
                    )
                    .build()
            ),
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
            scanCallback,
        )
        val timeout = Runnable {
            if (scanGeneration.accepts(token)) {
                stopScan()
                status("Escaneo terminado. Selecciona un dispositivo BLE-MIDI")
                publish()
            }
        }
        scanTimeout = timeout
        handler.postDelayed(timeout, 10000)
        status("Buscando BLE-MIDI durante 10 segundos")
    }

    private fun stopScan() {
        scanTimeout?.let(handler::removeCallbacks)
        scanTimeout = null
        scanGeneration.next()
        val callback = activeScanCallback
        activeScanCallback = null
        if (scanning) {
            scanning = false
            try {
                callback?.let { bluetooth?.adapter?.bluetoothLeScanner?.stopScan(it) }
            } catch (_: Exception) {
                journal.add("BLE", "ERROR", "Escaneo cancelado; Bluetooth o permiso no disponible")
            }
        }
    }

    fun cancelScan() = execute {
        stopScan()
        status("Escaneo detenido")
    }

    fun select(key: String) = execute {
        if (!foreground) return@execute
        val peripheral = ble[key]
        closeRoute()
        stopScan()
        mutable.value =
            mutable.value.copy(
                selectedKey = key,
                selectedPort = null,
                receivePort = null,
                ports = emptyList(),
                receivePorts = emptyList(),
            )
        val token = generation.next()
        opening = true
        status("Abriendo dispositivo…")
        // Callback on main remains alive after the worker closes, so late devices can always be
        // released.
        val listener =
            MidiManager.OnDeviceOpenedListener { opened ->
                if (disposed.get()) runCatching { opened?.close() }
                else if (
                    !handler.post {
                        if (disposed.get() || !generation.accepts(token) || !foreground)
                            runCatching { opened?.close() }
                        else {
                            opening = false
                            device = opened
                            if (opened == null) {
                                ble.release()
                                inventory()
                                status("Apertura fallida. Comprueba el enlace y otras aplicaciones")
                            } else {
                                val ports = opened.info.ports.toList()
                                mutable.value =
                                    mutable.value.copy(
                                        ports =
                                            ports
                                                .filter {
                                                    it.type == MidiDeviceInfo.PortInfo.TYPE_INPUT
                                                }
                                                .map {
                                                    PortChoice(
                                                        it.portNumber,
                                                        "Entrada ${it.portNumber + 1} · envío",
                                                    )
                                                },
                                        receivePorts =
                                            ports
                                                .filter {
                                                    it.type == MidiDeviceInfo.PortInfo.TYPE_OUTPUT
                                                }
                                                .map {
                                                    PortChoice(
                                                        it.portNumber,
                                                        "Salida ${it.portNumber + 1} · monitor",
                                                    )
                                                },
                                    )
                                status(
                                    if (mutable.value.ports.isEmpty())
                                        "Dispositivo sin puerto de envío. Puedes usar su monitor de entrada"
                                    else "Selecciona el puerto de envío"
                                )
                            }
                            publish()
                        }
                    }
                )
                    runCatching { opened?.close() }
            }
        if (peripheral != null) {
            if (!hasBlePermission()) {
                fail("Permiso BLE necesario para conectar")
                return@execute
            }
            ble.retain(key, peripheral)
            manager?.openBluetoothDevice(peripheral, listener, main)
        } else {
            val info =
                devices[key]
                    ?: run {
                        fail("Dispositivo ya no disponible")
                        return@execute
                    }
            manager?.openDevice(info, listener, main)
        }
        handler.postDelayed(
            {
                if (generation.accepts(token) && opening) {
                    fail("Tiempo de apertura agotado. Vuelve a seleccionar")
                    publish()
                }
            },
            10000,
        )
    }

    fun selectPort(number: Int) = execute {
        notes.invalidate()
        session.disconnect()
        mutable.value = mutable.value.copy(selectedPort = null)
        val current = device ?: return@execute
        val port = current.openInputPort(number)
        if (port == null) {
            status("Puerto ocupado o no disponible. Cierra otras aplicaciones MIDI")
            return@execute
        }
        val alias = aliases[mutable.value.selectedKey] ?: "MIDI"
        session.attach(
            object : MidiPort {
                override fun send(bytes: ByteArray) = port.send(bytes, 0, bytes.size)

                override fun flush() = port.flush()

                override fun close() = port.close()
            },
            "$alias / puerto ${number + 1}",
        )
        mutable.value = mutable.value.copy(selectedPort = number)
        status(
            if (session.ready) "Listo para enviar. Confirma la respuesta en el instrumento"
            else "Limpieza incierta. Reconecta el dispositivo"
        )
    }

    fun monitor(number: Int?) = execute {
        receiverPort?.close()
        receiverPort = null
        mutable.value = mutable.value.copy(receivePort = null)
        if (number == null) return@execute
        val current = device ?: return@execute
        val output =
            current.openOutputPort(number)
                ?: run {
                    status("Puerto de monitor no disponible")
                    return@execute
                }
        val token = generation.current
        val alias = aliases[mutable.value.selectedKey] ?: "MIDI"
        output.connect(
            object : MidiReceiver() {
                override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                    // Raw byte chunks preserve running status and realtime without claiming message
                    // parsing.
                    if (disposed.get()) return
                    if (pendingRx.incrementAndGet() > 64) {
                        pendingRx.decrementAndGet()
                        droppedRx.incrementAndGet()
                        return
                    }
                    val bytes = msg.copyOfRange(offset, offset + minOf(count, 64))
                    if (
                        !handler.post {
                            try {
                                if (
                                    !disposed.get() &&
                                        generation.accepts(token) &&
                                        receiverPort === output
                                ) {
                                    val dropped = droppedRx.getAndSet(0)
                                    if (dropped > 0)
                                        journal.add(
                                            alias,
                                            "RX",
                                            "$dropped fragmentos omitidos por límite de monitor",
                                        )
                                    journal.add(
                                        "$alias / salida ${number + 1}",
                                        "RX",
                                        "${MidiBytes.hex(bytes)}${if (count > 64) " … ($count bytes)" else ""}",
                                    )
                                    publish()
                                }
                            } finally {
                                pendingRx.decrementAndGet()
                            }
                        }
                    )
                        pendingRx.decrementAndGet()
                }
            }
        )
        receiverPort = output
        mutable.value = mutable.value.copy(receivePort = number)
    }

    fun channel(value: Int) = execute { notes.channel(value) }

    fun noteOn() = execute { if (foreground) notes.noteOn() }

    fun noteOff() = execute { notes.noteOff() }

    fun testNote() = execute { if (foreground) notes.noteOn(350) }

    fun panic() = execute { notes.panic() }

    fun clearMonitor() = execute { journal.clear() }

    fun disconnect() = execute {
        closeRoute()
        inventory()
        status("Desconectado. Selecciona una ruta para volver a abrir")
    }

    fun suspendForRouter(onReleased: () -> Unit) = execute {
        foreground = false
        stopScan()
        closeRoute()
        main.post(onReleased)
    }

    fun foreground(value: Boolean) = execute {
        foreground = value
        if (!value) {
            stopScan()
            closeRoute()
            status("Sesión cerrada al salir. Selecciona la ruta para reanudar")
        } else inventory()
    }

    private fun closeRoute(removed: Boolean = false) {
        generation.next()
        notes.invalidate()
        opening = false
        session.disconnect(removed)
        try {
            receiverPort?.close()
        } catch (_: Exception) {
            journal.add("—", "ERROR", "Cierre de monitor fallido")
        }
        receiverPort = null
        try {
            device?.close()
        } catch (_: Exception) {
            journal.add("—", "ERROR", "Cierre de dispositivo fallido")
        }
        device = null
        ble.release()
        mutable.value =
            mutable.value.copy(
                selectedPort = null,
                receivePort = null,
                ports = emptyList(),
                receivePorts = emptyList(),
            )
    }

    override fun close() {
        if (!disposed.compareAndSet(false, true)) return
        handler.post {
            try {
                stopScan()
                closeRoute()
                manager?.unregisterDeviceCallback(callback)
            } finally {
                worker.quitSafely()
            }
        }
    }
}
