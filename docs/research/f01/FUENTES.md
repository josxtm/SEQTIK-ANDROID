# Fuentes originales verificables

Consulta: 2026-12-09 UTC. Se distinguen Android/MIDI normativo, manual OEM, descripción pública de un autor y evidencia de laboratorio (aún no disponible). No redistribuimos archivos fuente de fabricantes.

## Android y MIDI

- A1. Android [MidiManager](https://developer.android.com/reference/android/media/midi/MidiManager), API 23/33, listado y apertura BLE.
- A2. Android [paquete android.media.midi](https://developer.android.com/reference/android/media/midi/package-summary), direcciones, escaneo MIDI y mensajes. El ejemplo de permiso es histórico: contrastar A6.
- A3. Android [MidiDevice](https://developer.android.com/reference/android/media/midi/MidiDevice), [MidiDeviceStatus](https://developer.android.com/reference/android/media/midi/MidiDeviceStatus), [MidiOutputPort](https://developer.android.com/reference/android/media/midi/MidiOutputPort) y [MidiInputPort](https://developer.android.com/reference/android/media/midi/MidiInputPort).
- A4. Android [USB host](https://developer.android.com/develop/connectivity/usb/host), rol/permisos de acceso USB bruto.
- A5. AOSP [MIDI](https://source.android.com/docs/core/audio/midi) y [MIDI CTS](https://source.android.com/docs/compatibility/cts/cts-midi), soporte y comprobaciones de plataforma, no homologación de SEQTIK.
- A6. Android [permisos Bluetooth](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions) y [búsqueda BLE](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices).
- A7. Android [MidiReceiver](https://developer.android.com/reference/android/media/midi/MidiReceiver), buffer, reloj, envío y errores; Java [System.nanoTime](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/System.html#nanoTime()).
- A8. Android [BLE en segundo plano](https://developer.android.com/develop/connectivity/bluetooth/ble/background) y MIDI Association [BLE-MIDI 1.0](https://midi.org/midi-over-bluetooth-low-energy-ble-midi).
- A9. AOSP [arquitectura MIDI](https://source.android.com/docs/core/audio/midi) y Android [configuración/ciclo de vida](https://developer.android.com/guide/components/activities/activity-lifecycle).
- A10. Android [tipos de servicio desde Android 14](https://developer.android.com/about/versions/14/changes/fgs-types-required), `connectedDevice`.
- M1. MIDI Association [mensajes MIDI 1.0](https://midi.org/summary-of-midi-1-0-messages) y [tabla CC](https://midi.org/midi-1-0-control-change-messages), incluido modo de canal 120/123 y sustain 64.

## Equipos y firmware

- E1. M‑VAVE [FM‑1 OEM](https://www.m-vave.com/product?id=fm-1), ficha de conexiones y alimentación.
- E2. M‑VAVE [nota OEM V16](https://forum.m-vave.com/topic/23) y [descargas/implementación MIDI](https://www.m-vave.com/download); contrastar revisión, no instalar automáticamente.
- E3. DanZai [BANG BANG MIDI](https://danzaimusic.com/firmware/bangbang/readme/midi/) y [audio USB](https://danzaimusic.com/firmware/bangbang/readme/record-usb-audio/).
- E4. DanZai [manual STEPPA 1.0.1, MIDI y audio](https://danzaimusic.com/firmware/steppa/install/#16-midi-and-usb-sound).
- E5. JIANT [manual ES](https://juanjiant-bit.github.io/JIANT/docs/guide/manual.es.html), secciones de MIDI y Bluetooth.
- E6. Arturia [MiniLab 3 hardware](https://www.arturia.com/products/hybrid-synths/minilab-3/overview), [FAQ puertos](https://support.arturia.com/hc/es/articles/6189475866396-MiniLab-3-Preguntas-Generales) y [conexiones](https://www.arturia.com/images/products/minilab-3/cheatsheet-minilab3.pdf).
- E7. Behringer [TD-3-MO QSG](https://cdn-media.empowertribe.com/0bb5115060fa46eabc939cefcac50001/QSG_BE_0718-ABX_TD-3-MO_WW.pdf), conexiones e inconsistencia de revisión; contrastar contra la etiqueta.
- E8. Zoom [LiveTrak L6, documentación oficial ES](https://zoomcorp.com/manuals/l6-es/), puertos, modos OUT/THRU y energía.

## Referencias funcionales

- F1. Alexandernaut [Classic](https://alexandernaut.com/fugue-machine-classic/) y [controles de cabezales](https://alexandernaut.com/fugue-machine-classic/main-features/).
- F2. Alexandernaut [Rubato](https://www.alexandernaut.com/fugue-machine-rubato/), [manual](https://alexandernaut.com/fugue-machine-rubato/manual/) y [roadmap](https://alexandernaut.com/fugue-machine-rubato/roadmap/).
- F3. auxdemux [Kollatz](https://auxdemux.itch.io/kollatz), página del desarrollador.
- F4. JIANT [manual ES oficial del autor](https://juanjiant-bit.github.io/JIANT/docs/guide/manual.es.html), secuenciador, FUGUE y MIDI; versión pública observada V10.8.99.
