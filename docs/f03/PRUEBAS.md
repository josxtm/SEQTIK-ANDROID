# Verificación F03-A

Ejecutar con JDK21 y SDK35 fijados:

```sh
python3 scripts/verify_icon.py
./gradlew :probe-core:test :tik-core:test :router-core:test :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

Aislamiento JVM sin SDK: `./gradlew -p router-core test :tik-core:test`.

Primera ejecución local: 16 Probe +40 TIK legacy +26 router/RX, cero fallos. APK y testAPK ensambladas, lint PASS. La prueba `rearmDoesNotReplayPausedHistoricalNoteButLaterFreshAttackCanResumeNormally` añade control sobre reconstrucción tras PANIC, conservando Pause/Play normal. Resultados finales se fijan por SHA y ejecución CI en la PR, sin incrustar hashes autorreferentes.

| Puerta / contrato | Prueba/evidencia |
|---|---|
| T04/T06 alias, colisión, Off→On y tercero | aliasesShareOwners…; contiguousOwners… |
| T06 STOP/PAUSE terceros, cola independiente | stopAndPauseScope…; TIK legacy; Android Play/Pause/Resume/Stop |
| T07–T09 aislamiento A/B | blockedWriterAAllowsTwinBTraceBeforeRelease; automaticWriterActuallyRunsOutsideControlMonitor |
| T12/T17 control antes/después reserva, doblePANIC | controlBeforeReservation…; reservationBeforeDoublePanic…; blockedWriter… |
| Incertidumbre y generación | watchdogDoesNotCancelFlight…; removedLinkNeverReceivesCleanup…; uncertainCleanup… |
| Capacidad exacta/+1 y limpieza separada | queueCapacity…; ownerCapacity…; defaultCapacityExactAndPlusOneStillCleans1024KnownKeys |
| Shared/exclusive | sharedPanicHasNoCc…; exclusivePolicy…; failedController… |
| No replay tras rearme | rearmDoesNotReplayPausedHistoricalNote… |
| Fallo por ruta ≠ FAULT global y tempo/owner | tikRejectedRouteDoesNotFaultOtherRouteAndTempoOffKeepsIdentity |
| T10 RX fragmentado/offset/running/On0 | 5 MidiInputTest: overflow/rangos/token/SystemCommon/SysEx incluidos |
| minSdk31, TIK enlazado | RouterAndroidTest en API31 y35: construir en HandlerThread, Play/pump/Pause/Play/Stop con puerto fake |
| UI/icono | 4 ProbeUiTest +RouterUiTest por API; capturas en artefactos CI |

Barreras CountDownLatch sin sleeps; timeouts5/10s son protección del test, no evidencia temporal. La traza B se compara con gemela **antes de liberar A**. TSV deterministas generados en `router-core/build/traces/`, campos de intención/puerto/generaciones/época/reserva/entrada/retorno. Reloj fake no acredita latencia.

`.github/workflows/router.yml` ejecuta JVM/build/lint y emuladores API31 teléfono/API35 tablet para la PR apilada sobre F02. No es automatización horaria. Fija source head SHA, publica APK, SHA256SUMS, COMMIT.txt, firma, XML y trazas con retención30d. Los seis tests instrumentados por API no se declaran PASS hasta ejecución real CI. Una APK compilada no sustituye esta puerta.

Resultados físicos separados en plantilla [INSTALACION-JOSE.md](INSTALACION-JOSE.md). DOTJAV revisa implementación/vectores; DOTJOS audita evidencias/archivo y separa software de hardware.

### Integración de apertura y cierre de la PR #14

`RouterControllerIntegrationTest` usa las entradas de producción de `RouterController`, su Handler Android, el parser RX, el router y su escritor TX. Inyecta el inventario USB, los callbacks de apertura, los puertos y la cola de trabajo de apertura/cierre. El servicio simulado entrega las notificaciones de inventario en el Handler registrado, igual que el adaptador Android.

| Intercalación | Evidencia comprobada por las aserciones |
|---|---|
| Retirada de A en OPENING, reaparición del mismo ID, callback con dispositivo o nulo | A carece de selección TX/RX y vínculo. Bind, monitor, Rearmar y Note On no abren puertos ni generan bytes. Antes del descarte B conserva su vínculo y canal armado y envía exactamente Note On/Off. |
| Descarte de apertura con cierre correcto, fallido o callback nulo | Se cuenta cada cierre, se observa la liberación o cuarentena y se intenta abrir de nuevo el mismo ID. El callback nulo libera sin cerrar un dispositivo. |
| Retirada ya encolada seguida de callback, inventario de nuevo presente | La retirada invalida en el turno en que Android la entrega al coordinador. La etiqueta de la sesión permanece sin vincular y el dispositivo retornado se cierra una vez. |
| RX conectado, desconexión entre adquisición de TX y publicación del vínculo | TX, RX y dispositivo se cierran una vez cada uno. Un mensaje del receptor antiguo después del cierre no llega al monitor. |
| Recuperación RX con fallo de cierre mientras se retira TX | Aunque el cierre posterior de TX y dispositivo tenga éxito, la identidad conserva CLOSE_UNCERTAIN, bloquea rearme y reapertura y descarta el RX tardío. |

Las barreras ordenan los callbacks y los contadores acreditan intentos sobre puertos simulados. Los XML de la ejecución por SHA identifican las pruebas ejecutadas en API31/API35. BLE directo abre por periférico Bluetooth y carece de ID MIDI solicitado antes del callback. Estas pruebas USB dejan pendientes esa intercalación BLE, el comportamiento de drivers, la recepción física y la latencia.
