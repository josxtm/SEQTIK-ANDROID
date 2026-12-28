# Expediente L6-STUDIO-F02-F05 · V0.2.0

Estado de ingeniería pendiente de aceptación física. Rama feat/l6-studio-f01-f02 en josxtm/SEQTIK-ANDROID, carpeta L6-STUDIO. No se modifican las fuentes del secuenciador ni main. No hay merge, permisos nuevos, firmware ni servicios contratados.

| Entrega | Evidencia |
|---|---|
| Referencia de recuperación | [078a999](https://github.com/josxtm/SEQTIK-ANDROID/commit/078a999) V0.1 intacta |
| F02 | [47949e5](https://github.com/josxtm/SEQTIK-ANDROID/commit/47949e5) motor, estado, protocolo y pruebas |
| F03–F04 | [205f043](https://github.com/josxtm/SEQTIK-ANDROID/commit/205f043) vistas e instrumentación |
| F05 | [bb5f22e](https://github.com/josxtm/SEQTIK-ANDROID/commit/bb5f22e) controles de seguridad. [7f5e8ed](https://github.com/josxtm/SEQTIK-ANDROID/commit/7f5e8ed) APK final con icono de encendido vectorial. [Huellas](../SHA256SUMS) |

## Matriz funcional

D = documentada en las fuentes o evidencia de operador. I = implementada. S = probada en simulación. F = validada físicamente por el operador en V0.1, exclusivamente para el subconjunto indicado. NS = no soportada en esta entrega. P = pendiente. Un ensayo del codificador no acredita actuación del dispositivo.

| Función | D | I | S | F | NS / P |
|---|---|---|---|---|---|
| MidiManager USB, RX OUT1 / TX IN1, canal 1 | Sí | Sí | Dobles | Sí | P V0.2 |
| Identificación por producto y puertos, selección y reconexión | Sí | Sí | Candidatos, retirada y callback obsoleto | — | P reenchufe y etiqueta Android |
| MUTE | Sí | 6 | CC y RX | CH1 RX 0/127 y TX 127 con LED | P resto |
| LEVEL | Sí | 6 | CC y RX 117 | RX CC83 | P V0.2 y escala física |
| HIGH, MID FREQ, MID, LOW | Sí | 24 | CC | — | P mesa |
| AUX1, AUX2, EFX, PAN | Sí | 24 | CC | — | P mesa |
| MONO CH3/4, USB CH5/6 | Sí | 4 | CC | — | P ruteo |
| Hall, Room, Spring, Delay, Echo y COMP | Sí | CC117/119 | CC | — | P límites reales |
| Panel, mezclador, editor, consola | Sí | Sí | Ver GUI | — | P ergonomía tablet |
| Lectura canal y mapa real | Sí | Sí | Captura MIT y conflictos | — | P 1.20. Escritura de tabla NS |
| FX Decay/Tone/Dwell/Time/Feedback/Repeat | Sí | 10 | Límites, vector Delay, ACK y lectura | — | P 1.20 |
| AUX pre/post por tira | Sí | 12 | Codificación y límites | — | P 1.20 |
| Pads, nombre, nota, modo, nivel | Sí | Lectura, pulso, ajuste unitario | Nombre WAV y límites | — | P disparo y edición física. Sustituir WAV NS |
| Escenas A/B/C | Sí | Recuperar con confirmación | PC RX | — | P PC TX físico. Grabar escenas NS |
| LFO en 54 destinos | Local | Tres formas, parada global | Límites, saturación y parada | — | P latencia y tráfico real |
| Pila, apagado, control MIDI, OUT | Sí | Lectura | Instantánea | — | NS escritura |
| Modo Multi Track/Master Only | Sí | Ajuste unitario | Límites | — | P 1.20 |
| Transporte REC, TAP, 48 V, master, monitor, retornos analógicos | Panel | Informativo | — | — | NS control remoto acreditado |
| microSD y transferencia USB | Parcial | Deshabilitada | — | — | NS. El cambio de modo interrumpe audio/MIDI |
| Sincronía MIDI Clock de pads | Solo L6max en referencia | Deshabilitada | — | — | NS en perfil original |
| Medición de señal | — | Sin vúmetros | — | — | NS datos de nivel de audio |

## Pruebas y alcance

- JVM con aserciones. 1.548 vectores de la base original y pruebas de flujo MIDI fragmentado. Dos dispositivos homónimos, rutas independientes, rechazo de cruce, ocupación, cierre y aperturas tardías. Banco extendido de 66 CC, recepción 117 sin eco, PC RX, tres ondas, 54 moduladores, coalescencia, límite de 40 CC/s y parada. Instantánea y nombre desde captura MIT, rechazo de L6max, valores fuera de rango, identidad distinta, cambio concurrente y vencimiento. Se recorrieron 35 ajustes individuales mediante transacciones simuladas, con ACK incorrecto intermedio y relectura.
- Compilación con JDK 21, API 35 y mínimo 23. Firma de desarrollo verificada v1/v2/v3. Certificado SHA-256 común 5633f7632abaf5773acf72996cef5ce6a23ce89e0d4a381cfa969f74fd0d950c. Manifiesto sin uses-permission. Dispositivo de prueba virtual Android 9 API 28 x86_64, 1280×800, emulación por software. Instalación de V0.1 y actualización V0.2 correctas. Una captura inicial mostró un bloqueo de com.android.systemui, registrado en logcat. No se miden tiempos ni fluidez en ese entorno.
- Instrumentación Android ejecutada desde un segundo APK. La primera prueba conjunta falló en el borde del fader. Se movió la sonda al interior y se desglosaron los errores. Una segunda ejecución falló al guardar en un directorio no disponible. Se corrigió el destino y se repitió la prueba. El resultado PASS comprueba inicio sin valor, inyección B0 53 75 y B0 5D 7F, píxeles de fader y MUTE, navegación mediante eventos táctiles, selector HIGH, seis páginas del editor y persistencia de 117 al volver a mezcla con LFO parado. Renderizado de la vista Android a 1200×720. Capturas del banco, sin conexión física: [MIXER](mixer117.png), [HARDWARE](hardware.png) y [EDITOR](editor.png).
- Bloqueos documentales y límites de atribución en [FUENTES](FUENTES.md). Sin prueba directa del editor ZOOM, sin hardware conectado al entorno y sin dictamen independiente. No hay aceptación automática.

## Una sola sesión de validación física

Usar una tira de prueba sin señal, monitores bajos y una mezcla prescindible. Fotografiar valores iniciales. No cambiar firmware, archivos ni grabación. Si ocurre un cambio inesperado, detener LFO, desconectar la app y restaurar el ajuste desde la mesa.

1. **Conectar y recibir.** Actualizar V0.1. Verificar USB 1 ⇄ 1 sin cambios espontáneos. Girar LEVEL de CH1 hasta aproximarse a 117. Comparar MIDI, MIXER y HARDWARE → LEVEL. Comprobar que la altura acompaña al número y que no hay TX al recibir.
2. **Control y memoria visual.** En CH1 probar MUTE con el LED y restaurar. Mover ligeramente PAN, EQ, AUX y EFX. Cambiar de vista y comprobar que el valor viaja con la tira. Comprobar una tira estéreo y que las adyacentes no cambian.
3. **Editor.** Cerrar cualquier otro editor. Pulsar LEER L6. Registrar resultado, CC83/93 o mapa real, efecto, AUX y pads. Si falla, omitir cambios de editor y adjuntar la consola. Solo en mezcla de prueba, cambiar un parámetro de efecto un paso, verificar lectura y restaurar. No probar escenas sin copia de la mezcla. Opcional con escena y pad prescindibles, verificar un disparo y una recuperación confirmada.
4. **Parada y reconexión.** En PAN ya conocido, usar seno de profundidad 1. Detener, comprobar que cesa TX y restaurar PAN. Desconectar y reconectar USB. Confirmar que no reaparecen LFO ni envíos automáticos y que los valores quedan desconocidos hasta RX.

Devolver una sola ficha con modelo de tablet, Android, firmware, nombre USB, resultado de cada bloque, captura de MIXER y líneas MIDI del primer fallo. No enviar audios ni datos privados.
