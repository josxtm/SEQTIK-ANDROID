package org.mwave.seqtik.probe.router

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.media.midi.*
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.mwave.seqtik.router.OutputPort

/** Android MIDI handles at the boundary of RouterController's owner thread. */
internal interface RouterMidiDevice : AutoCloseable {
    val id: Int
    val name: String
    val txPorts: List<Int>
    val rxPorts: List<Int>
    fun openTx(number: Int): OutputPort?
    fun openRx(number: Int): RouterRxPort?
}

internal interface RouterRxPort : AutoCloseable {
    fun connect(receiver: MidiReceiver)
}

internal class MidiTarget(
    val id: Int,
    val label: String,
    val open: ((RouterMidiDevice?) -> Unit) -> Unit,
)

internal interface RouterMidiAccess {
    fun inventory(): List<MidiTarget>
    /** Deliver each notification on handler, in platform order. */
    fun observe(handler: Handler, added: () -> Unit, removed: (Int) -> Unit)
    fun stopObserving()
    fun openBluetooth(device: BluetoothDevice, callback: (RouterMidiDevice?) -> Unit)
}

@SuppressLint("MissingPermission") // RouterController checks permissions at BLE entry.
internal class AndroidRouterMidi(context: Context) : RouterMidiAccess {
    private val manager = context.getSystemService(MidiManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var observer: MidiManager.DeviceCallback? = null

    override fun inventory(): List<MidiTarget> {
        val all = if (Build.VERSION.SDK_INT >= 33)
            manager?.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).orEmpty().toList()
        else {
            @Suppress("DEPRECATION")
            manager?.devices?.toList().orEmpty()
        }
        return all.filter { it.type == MidiDeviceInfo.TYPE_USB || it.type == MidiDeviceInfo.TYPE_BLUETOOTH }
            .take(64).map { info ->
                val type = if (info.type == MidiDeviceInfo.TYPE_USB) "USB" else "BLE"
                val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty().take(48)
                MidiTarget(info.id, "$type · $name") { callback ->
                    manager?.openDevice(info, { callback(it?.let(::AndroidRouterDevice)) }, main)
                }
            }
    }

    override fun observe(handler: Handler, added: () -> Unit, removed: (Int) -> Unit) {
        val callback = object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(info: MidiDeviceInfo) = added()
            override fun onDeviceRemoved(info: MidiDeviceInfo) = removed(info.id)
        }
        observer = callback
        if (Build.VERSION.SDK_INT >= 33)
            manager?.registerDeviceCallback(MidiManager.TRANSPORT_MIDI_BYTE_STREAM, { handler.post(it) }, callback)
        else {
            @Suppress("DEPRECATION")
            manager?.registerDeviceCallback(callback, handler)
        }
    }

    override fun stopObserving() {
        observer?.let { manager?.unregisterDeviceCallback(it) }
        observer = null
    }

    override fun openBluetooth(device: BluetoothDevice, callback: (RouterMidiDevice?) -> Unit) {
        manager?.openBluetoothDevice(device, { callback(it?.let(::AndroidRouterDevice)) }, main)
    }
}

private class AndroidRouterDevice(private val device: MidiDevice) : RouterMidiDevice {
    override val id = device.info.id
    override val name = device.info.properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty()
    override val txPorts = ports(MidiDeviceInfo.PortInfo.TYPE_INPUT)
    override val rxPorts = ports(MidiDeviceInfo.PortInfo.TYPE_OUTPUT)

    private fun ports(type: Int) = device.info.ports.filter { it.type == type }.map { it.portNumber }

    override fun openTx(number: Int): OutputPort? = device.openInputPort(number)?.let { port ->
        object : OutputPort {
            override fun send(bytes: ByteArray) = port.send(bytes, 0, bytes.size)
            override fun close() = port.close()
        }
    }

    override fun openRx(number: Int): RouterRxPort? = device.openOutputPort(number)?.let { port ->
        object : RouterRxPort {
            override fun connect(receiver: MidiReceiver) = port.connect(receiver)
            override fun close() = port.close()
        }
    }

    override fun close() = device.close()
}
