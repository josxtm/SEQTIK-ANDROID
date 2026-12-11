package org.mwave.seqtik.probe

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.mwave.seqtik.probe.editor.EditorViewModel
import org.mwave.seqtik.probe.editor.PianoRollScreen
import org.mwave.seqtik.probe.midi.AndroidMidiController
import org.mwave.seqtik.probe.router.*
import org.mwave.seqtik.probe.project.ProjectFilesViewModel
import org.mwave.seqtik.probe.project.ProjectFilesDialog
import org.mwave.seqtik.probe.ui.ProbeScreen
import org.mwave.seqtik.probe.ui.SeqtikTheme
import org.mwave.seqtik.probe.ui.ShellTransport

class ProbeViewModel(application: Application) :
    AndroidViewModel(application), DefaultLifecycleObserver {
    val midi = AndroidMidiController(application)

    val router = RouterController(application)
    val headConfiguration = HeadConfiguration()
    var routerMode by mutableStateOf(false)
        private set

    private var foreground = false
    var switching by mutableStateOf(false)
        private set

    fun switchMode() {
        if (switching) return
        if (routerMode) {
            // Never let legacy Probe reopen a physical destination still owned/quarantined by F03.
            if (router.state.value.rows.isNotEmpty()) return
            router.foreground(false)
            headConfiguration.clearRoutes()
            routerMode = false
            midi.foreground(foreground)
        } else {
            switching = true
            midi.suspendForRouter {
                routerMode = true
                switching = false
                router.foreground(foreground)
            }
        }
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        foreground = true
        if (routerMode) router.foreground(true) else midi.foreground(true)
    }

    override fun onStop(owner: LifecycleOwner) {
        foreground = false
        midi.foreground(false)
        router.foreground(false)
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
        midi.close()
        router.close()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app always uses a dark scheme; system bars must keep light foreground icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val model: ProbeViewModel = viewModel()
            val editor: EditorViewModel = viewModel()
            val files: ProjectFilesViewModel = viewModel()
            var filesOpen by rememberSaveable { mutableStateOf(false) }
            var editorMode by rememberSaveable { mutableStateOf(true) }
            BackHandler(enabled = editorMode) { editorMode = false }
            val state by model.midi.state.collectAsStateWithLifecycle()
            val routerState by model.router.state.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val permissions =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    if (model.routerMode) {
                        if (it.values.all { granted -> granted }) model.router.scan()
                    } else model.midi.permissionResult(it.values.all { granted -> granted })
                }
            SeqtikTheme {
                if (filesOpen && model.routerMode && !editorMode && !model.switching) {
                    ProjectFilesDialog(files, editor.draft, model.headConfiguration.heads,
                        routerState, editor.busy) { filesOpen = false }
                }
                // MaterialTheme alone does not provide a matching root content color.
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = editorMode && !model.switching, enabled = !model.switching,
                            onClick = {
                                if (!editorMode) {
                                    if (model.routerMode) model.router.stop()
                                    editorMode = true
                                }
                            }, label = { Text("▦ Editor") }, modifier = Modifier.testTag("nav-editor"))
                        FilterChip(selected = !editorMode && model.routerMode, enabled = !model.switching,
                            onClick = {
                                if (!model.routerMode) model.switchMode()
                                editorMode = false
                            }, label = { Text("↔ Conexiones") }, modifier = Modifier.testTag("nav-connections"))
                        FilterChip(selected = !editorMode && !model.routerMode && !model.switching,
                            enabled = !model.switching && (!model.routerMode || routerState.rows.isEmpty()),
                            onClick = {
                                if (model.routerMode) model.switchMode()
                                editorMode = false
                            }, label = { Text("⌁ Diagnóstico") }, modifier = Modifier.testTag("nav-diagnostic"))
                        if (model.routerMode && !model.switching && !editorMode) {
                            TextButton(onClick = { filesOpen = true }, modifier = Modifier.testTag("nav-projects")) {
                                Text("▤ Proyectos")
                            }
                        }
                    }
                    if (model.switching) Text("Cerrando diagnóstico…", style = MaterialTheme.typography.labelSmall)
                    else if (!editorMode && model.routerMode && routerState.rows.isNotEmpty())
                        Text("Cierra las rutas para volver al diagnóstico.", style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp))
                    if (editorMode && !model.switching) {
                        PianoRollScreen(
                            editor,
                            if (model.routerMode) routerState.status else state.status,
                            { editorMode = false },
                            { if (model.routerMode) model.router.panicAll() else model.midi.panic() },
                        )
                    } else {
                    if (model.routerMode && !model.switching) {
                        ShellTransport(routerState, model.router::play, model.router::pause,
                            model.router::stop, model.router::panicAll)
                    }
                    if (model.routerMode)
                        RouterScreen(
                            routerState,
                            model.router,
                            editor.draft,
                            editor.busy,
                            model.headConfiguration,
                            onScan = {
                                val required =
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_SCAN,
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                    )
                                if (
                                    required.all {
                                        context.checkSelfPermission(it) ==
                                            PackageManager.PERMISSION_GRANTED
                                    }
                                )
                                    model.router.scan()
                                else permissions.launch(required)
                            },
                        )
                    else
                        ProbeScreen(
                            state,
                            model.midi,
                            onScan = {
                                val required =
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_SCAN,
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                    )
                                if (
                                    required.all {
                                        context.checkSelfPermission(it) ==
                                            PackageManager.PERMISSION_GRANTED
                                    }
                                )
                                    model.midi.scan()
                                else permissions.launch(required)
                            },
                            onSettings = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                )
                            },
                        )
                    }
                }
                }
            }
        }
    }
}
