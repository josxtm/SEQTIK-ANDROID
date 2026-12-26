package org.mwave.seqtik.lab

import DeliveryStatus
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipFile

class LabActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor { Thread(null, it, "StockLab", 8L shl 20) }
    private var image: ByteArray? = null
    private var current: Output? = null
    private var playGate = CountDownLatch(1)
    private var foreground = false
    private var revision = 0L
    private lateinit var root: LinearLayout
    private lateinit var state: TextView
    private lateinit var monitor: TextView
    private lateinit var file: Button
    private lateinit var init: Button
    private lateinit var play: Button
    private lateinit var stop: Button
    private lateinit var panic: Button
    private lateinit var accepted: CheckBox
    private lateinit var size: Spinner
    private lateinit var velocity: SeekBar
    private lateinit var gain: SeekBar
    private val keys = mutableListOf<Button>()
    private val held = mutableSetOf<Int>()

    private fun row() = LinearLayout(this).also { root.addView(it, -1, -2) }
    private fun label(text: String, sp: Float = 15f) = TextView(this).also {
        it.text = text
        it.textSize = sp
        it.setTextColor(Color.rgb(208, 227, 240))
        root.addView(it)
    }
    private fun LinearLayout.cell(view: View) = addView(view, LinearLayout.LayoutParams(0, -2, 1f))
    private fun LinearLayout.button(name: String, action: () -> Unit) = Button(this@LabActivity).also {
        it.text = name
        it.isAllCaps = false
        it.setPadding(2, 2, 2, 2)
        it.setOnClickListener { action() }
        cell(it)
    }
    private fun slider(name: String, minValue: Int, limit: Int, value: Int, change: (Int) -> Unit): SeekBar {
        val line = row()
        val caption = TextView(this)
        caption.text = "$name · $value"
        line.cell(caption)
        return SeekBar(this).apply {
            min = minValue; max = limit; progress = value
            line.addView(this, LinearLayout.LayoutParams(0, (44 * resources.displayMetrics.density).toInt(), 2f))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(view: SeekBar, level: Int, user: Boolean) {
                    caption.text = "$name · $level"
                    change(level)
                }
                override fun onStartTrackingTouch(view: SeekBar) {}
                override fun onStopTrackingTouch(view: SeekBar) {}
            })
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.rgb(12, 21, 33))
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val edge = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(edge.left, edge.top, edge.right, edge.bottom)
            insets
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (12 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        scroll.addView(root)
        setContentView(scroll)
        label("SEQTIK STUDIO   /   Instrument Lab", 19f)
        label("STOCK 0.6.0 · ARM64 · intérprete · una sesión", 13f)
        state = label("Selecciona Felucca 1.8.4 local").apply { setTextColor(Color.CYAN) }
        file = row().button("Firmware local · verificar SHA-256") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                type = "*/*"
            }, 1)
        }
        accepted = CheckBox(this).apply {
            text = "Dispositivo y ensayo autorizados · 15 s PCM máx."
            setOnCheckedChangeListener { _, _ -> idle() }
        }
        root.addView(accepted)
        val setup = row()
        size = Spinner(this).apply {
            adapter = ArrayAdapter(this@LabActivity, android.R.layout.simple_spinner_dropdown_item, blocks)
        }
        setup.cell(size)
        init = setup.button("Inicializar") { initialize() }
        play = setup.button("Play") {
            play.isEnabled = false
            state.text = "Arranque en curso · esperando PCM"
            playGate.countDown()
        }
        val controls = row()
        stop = controls.button("Stop") { cancel() }
        panic = controls.button("Panic") {
            held.clear()
            current?.commands?.panic()
        }
        velocity = slider("Velocity", 1, 127, 80) {}
        gain = slider("Volumen %", 0, 100, 15) { current?.volume = it / 100f }
        keyboard()
        monitor = label("PCM estéreo F32 · 44 100 Hz nominal\nSin muestras recibidas", 14f)
        idle()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun keyboard() {
        val names = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
        for (octave in 0..1) {
            val line = row()
            for (i in 0..5) {
                val index = octave * 6 + i
                val pitch = 60 + index
                val key = line.button(names[index]) {
                    // Accessibility click is a brief, generation-scoped audition.
                    val run = current ?: return@button
                    if (!held.add(pitch)) return@button
                    note(pitch, true)
                    root.postDelayed({ if (current === run && held.remove(pitch)) note(pitch, false) }, 300)
                }
                key.contentDescription = "MIDI $pitch"
                key.setOnTouchListener { v, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            if (held.add(pitch)) note(pitch, true)
                            v.isPressed = true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (held.remove(pitch)) note(pitch, false)
                            v.isPressed = false
                        }
                    }
                    true
                }
                keys.add(key)
            }
        }
    }

    private fun note(pitch: Int, on: Boolean) {
        val run = current ?: return
        if (run.commands.offer(Note(run.gen, pitch, if (on) velocity.progress else 0, on)) == DeliveryStatus.FULL) {
            held.clear()
            keys.forEach { it.isEnabled = false; it.isPressed = false }
            state.text = "FULL · Panic y cierre"
        }
    }

    private fun idle() {
        if (current != null) return
        file.isEnabled = true
        size.isEnabled = true
        accepted.isEnabled = true
        init.isEnabled = image != null && accepted.isChecked
        stop.isEnabled = false
        play.isEnabled = false
        panic.isEnabled = false
        keys.forEach { it.isEnabled = false; it.isPressed = false }
        held.clear()
    }

    @Deprecated("Local document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 1 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        if (uri.scheme != "content") return
        read(uri)
    }

    private fun read(uri: Uri) {
        val token = ++revision
        image = null
        accepted.isChecked = false
        idle()
        file.isEnabled = false
        state.text = "Verificando…"
        worker.execute {
            val result = runCatching { checkNotNull(contentResolver.openInputStream(uri)).use(::firmware) }
            runOnUiThread {
                if (token != revision || isDestroyed) return@runOnUiThread
                image = result.getOrNull()
                state.text = if (image == null) "Error · requiere Felucca 1.8.4 original" else "Felucca 1.8.4 · SHA-256 verificado"
                idle()
            }
        }
    }

    private fun initialize() {
        val bytes = image ?: return
        if (!foreground || !accepted.isChecked || current != null) return
        val gen = generations.incrementAndGet()
        val block = blocks[size.selectedItemPosition]
        val run = Output(gen, block) { info ->
            runOnUiThread {
                if (current?.gen == gen && current?.stop?.get() == false) {
                    state.text = "PCM recibido · sesión $gen"
                    monitor.text = info
                    keys.forEach { it.isEnabled = current?.commands?.lost == 0L }
                    panic.isEnabled = true
                }
            }
        }
        run.volume = gain.progress / 100f
        current = run
        val gate = CountDownLatch(1)
        playGate = gate
        listOf(file, size, accepted, init).forEach { it.isEnabled = false }
        stop.isEnabled = true
        state.text = "Verificando motor…"
        monitor.text = "STOCK 6aa02258 · JNI ${ENGINE_SHA.take(12)}"
        worker.execute {
            var status = "Sesión $gen cerrada"
            try {
                val factory = LabFactory(bytes) {
                    check(!run.stop.get() && android.os.Process.is64Bit())
                    ZipFile(applicationInfo.sourceDir).use { apk ->
                        val entry = checkNotNull(apk.getEntry("lib/arm64-v8a/libsqst.so"))
                        check(entry.size in 1..8388608)
                        check(apk.getInputStream(entry).use { digest(it.readBytes()) } == ENGINE_SHA) { "SHA-256 JNI" }
                    }
                    check(!run.stop.get())
                    System.loadLibrary("sqst")
                }
                factory.open(contract(gen, block)).use { session ->
                    runOnUiThread {
                        if (current === run && !run.stop.get()) {
                            state.text = "Máquina creada · Play para arrancar"
                            play.isEnabled = true
                        }
                    }
                    check(gate.await(60, TimeUnit.SECONDS)) { "Espera de Play agotada" }
                    if (!run.stop.get()) run.stream(session)
                }
            } catch (e: Exception) {
                status = "Error · ${e.javaClass.simpleName} · ${e.message.orEmpty().take(100)}"
            } catch (e: LinkageError) {
                status = "Error JNI · ${e.message.orEmpty().take(100)}"
            } finally {
                val finalStatus = status
                runOnUiThread {
                    if (current === run && !isDestroyed) {
                        current = null
                        state.text = finalStatus
                        monitor.text = run.last.ifEmpty { "Sin PCM verificado" }
                        accepted.isChecked = false
                        idle()
                    }
                }
            }
        }
    }

    private fun cancel() {
        current?.let {
            it.stop.set(true)
            playGate.countDown()
            play.isEnabled = false
            keys.forEach { key -> key.isEnabled = false }
            state.text = "Cerrando sesión…"
        }
    }
    override fun onResume() { super.onResume(); foreground = true }
    override fun onPause() { foreground = false; cancel(); super.onPause() }
    override fun onDestroy() {
        revision++
        cancel()
        worker.shutdownNow()
        image = null
        super.onDestroy()
    }
    private companion object { val generations = AtomicLong() }
}
