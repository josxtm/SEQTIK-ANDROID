# F03-A · router MIDI experimental

CODEXJAV. Contrato y habilitación fijados en [BASELINE.json](BASELINE.json). Rama apilada sobre F02 canónica PR #9; contiene F01 como ancestro. No se modifica ninguna de esas ramas. F04–F11 no implementadas.

## Arquitectura y garantías observables

`tik-core` conserva EventSink legacy/CONFIRMED/UNCERTAIN y sus 40 regresiones. La alternativa IntentSink devuelve admisión lógica Recorded/RouteRejected con recordId y época, nunca una afirmación de entrega. Rechazo de A no produce FAULT global; una excepción interna sí. Thread por identidad sustituye threadId (API36). PlannedEvent añade `reconstructed` para distinguir reconciliación de un ataque nuevo: PANIC/Rearm no debe resucitar notas de PAUSE; pausa normal conserva la reconstrucción del contrato F02. Los deltas TIK se revisan por separado.

`router-core` solo depende de TIK/JVM. Un escritor independiente por sesión/puerto real, un send en vuelo. Alias comparten arbitraje/cola; un owner es productor + identidad de nota, independiente de generación musical (un cambio de tempo no pierde su Off). Clave física: sesión/puerto/canal/pitch. Primer owner envía On, último Off; tercero activo evita cortar. Registro de intención, admisión, reserva, entrada y resultado con reloj lógico exacto, época, generación musical y generación de enlace. Salida framework no acredita recepción ni silencio.

Reserva y controles se serializan bajo un monitor breve sin I/O. PANIC invalida pendientes afectados y conserva claves posiblemente intentadas; cleanup separado después del retorno. STOP/PAUSE solo afectan a TIK; manual independiente sobrevive. PAUSE conserva elegibilidad de reconstrucción de notas nuevas; PANIC la elimina. Play no rearma. Un Off con clave equivocada no olvida la nota original. Shared es la política Android; sin CC automáticos. API exclusiva de núcleo exige política explícita (ensayos fake; ningún perfil físico acreditado).

Watchdog monotónico configurable, 250 ms por defecto. Declara incertidumbre y desarma, **no cancela** Android ni introduce otro escritor. Retorno tardío conserva generación y no rearma. Tras cleanup verificable a nivel framework puede rearmarse explícitamente; destino desaparecido o limpieza incierta permanece bloqueado. No hay mecanismo que afirme identidad por nombre BLE ni que borre cuarentena por reconectar. La aplicación muestra el motivo y exige comprobación del instrumento. No se garantiza tiempo de retorno de un driver bloqueado.

Límites: 8 TX, 256 pendientes + 1 vuelo por TX, 1024 owners/continuidades por destino; no se aumenta tope TIK global. Cleanup acotado a claves conocidas/posibles fuera de cola normal. Cuarentenas, incluso cerradas con claves inciertas, retienen plaza. Trazas circulares: 8192 entradas; monitor UI: 100 eventos RX + 12 TX, muestra últimos 30. No confundir el monitor truncado visualmente con el parser musical.

`MidiInput`: sesión/token; 64 fragmentos de hasta1024 bytes, valida offset/count sin overflow, running status, fragmentación, realtime intercalado, On0→Off. System common cancela running status. Otros mensajes no se reenvían; SysEx sin almacenar payload, límite4096 bytes; overflow invalida continuidad completa y requiere recuperación explícita. Sin eco. Android admite como máximo8 sesiones de dispositivo y un RX por sesión.

## Android

MIDI Probe F01 sigue disponible. «Abrir Router F03» espera al cierre de Probe; retorno a Probe solo sin sesiones F03, para no duplicar un puerto en cuarentena. Selección USB/BLE asíncrona con generación; callbacks tardíos cierran fuera del ejecutor musical. La apertura agotada retiene plaza hasta el callback; no se abre una segunda copia. Apertura TX/RX y cierres en pool acotado, send/close TX en su escritor; TIK exclusivamente en HandlerThread propietario. RX ofrece fragmentos en cola acotada y agrupa drains pendientes. Recuperar RX cierra el receptor anterior antes de abrir otro.

Interfaz: dispositivos, TX/RX, canal, Rearmar, C4 On/Off, PANIC local/global, Play/Pause/Stop y ayuda. Play usa frase diagnóstica fija C4/120BPM y fotografía las rutas/canales actuales; Stop y nuevo Play aplican cambios. No es piano roll ni editor de cabezales. Un TX por dispositivo en esta UI; el núcleo admite alias y destinos independientes. Para cambiar TX, cerrar y volver a seleccionar. No sincronía externa ni Ableton Link/FM1 LINK.

Foreground solamente: pump10ms no acredita precisión física; UI100ms. Salir detiene pump/transport y solicita cleanup/cierre. No se hace join, interrupt ni cierre concurrente de un TX bloqueado. El coordinador y pool de cierre permanecen disponibles para callbacks tardíos/cuarentenas hasta morir el proceso; no ejecutan pump en background. No se promete servicio background, recovery automático ni silencio al matar proceso.

Toolchain conservada: JDK21.0.7+6, Gradle8.11.1, AGP8.9.2, Kotlin2.1.20, SDK35/build-tools35.0.0, minSdk31 provisional. APK0.3.0-f03/versionCode3, paquete `org.mwave.seqtik.probe`, firma diagnóstica debug. Icono oficial intacto SHA25645167b3d8c45a91771ed60886ee14b7071b961ff680fd32f0abab2fd7f620ebd.

## Incidencias y límites

- Hardware USB/BLE/tablets pendiente de Jose; nada aquí acredita latencia, compatibilidad de instrumentos, recepción o silencio físico.
- No rearme de destino desaparecido con claves inciertas; cuarentena conservadora. Reiniciar proceso tampoco acredita silencio: revisar el instrumento antes de otra prueba.
- Credenciales/firma debug varían por entorno. No se afirma identidad binaria local/CI. La incidencia histórica F02 de contenedor JAR local/CI sigue abierta; no afecta comparación de código ni se borra con F03.
- Archivo externo y MASTER FILE INDEX son responsabilidad DOTJOS mediante #4. La entrega F03 genera manifiesto nuevo; no repetir F00/F01/F02 ni declarar copias verificadas sin evidencia.
- Decisión de aceptación software y revisión B/C pendientes tras publicación. Ninguna fusión autorizada.
