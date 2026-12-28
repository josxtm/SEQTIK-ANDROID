# SQST-GUI-004 — Matriz de aceptación diferencial

**Base:** GUI R3 `1070ac2a04cdcf07262381b830649a91a4116d58`.
**Alcance:** exclusivamente interfaz R4, no desarrollo 1.0, sin audio fuera de la tablet.

| Puerta | Comprobación virtual / código | Estado de aceptación |
|---|---|---|
| G25 | Mixer vertical por canal, nombre/instrumento/color, fader/PAN/M/S, master fijo y scroll; persistencia, límites y mailbox durante PLAY neutro | PASS virtual; escucha pendiente |
| G26 | Controles de edición/figuras/zoom ocultos en Mixer; navegación y controles generales conservados, editor al volver | PASS virtual |
| G27 | Tres estados, barra logarítmica y pico de ventana, L/R, clip real del sumador, caducidad; fixtures de metadatos separados de las capturas | PASS lógico/UI; PARTIAL medición física |
| G28 | Teclas negras/blancas por semitono, ancho y nombre/octava, resaltado, llamadas de preescucha y liberación mediante stub neutro | PASS virtual; preescucha acústica pendiente |
| G29 | Tres jerarquías visuales con escala adaptada a separación, compases y pulso; no cambia cuantización ni resolución | PASS virtual |
| G30 | VEL plegable, redimensionable, edición individual de notas sucesivas/simultáneas, valor MIDI, undo/redo y cancelación, piano/drum | PASS virtual |
| G31 | Papelera persistente y acción X separada; ayuda larga sin ejecutar destructivos, cancela en desplazamiento/multipuntero; cortar al portapapeles mediante menú explícito | PASS virtual |
| G32 | Diagnóstico de recursos, ventanas y N/D/histórico, partes/voces, contadores y p99; ninguna medición inferida de eventos | PASS lógica/UI; PARTIAL tablet |
| G33 | PNG aprobado no adjunto en directiva, ni localizado como original inequívoco; no se hizo sustitución | BLOCKED_MISSING_ORIGINAL |

## Evidencias de ejecución

- Primera compilación de clases y suite integrada: **45/45**; la prueba adicional de decoración del diálogo de Recursos se incorporó a la suite final. No se suman ejecuciones repetidas.
- Verificación del paquete: firma v3, CRC ZIP, alineación 16 KiB, una única biblioteca ARM64, DEX y catálogo 10/62. SHA de biblioteca idéntico a R3; assets iguales; sin archivos de audio, ni permisos Android, backup, captura de audio o cleartext. Cuatro APK históricas intactas.
- APK: `SEQTIK-STUDIO-GUI-R4-arm64.apk`, 1.193.742 bytes, SHA256 `194cca590918658261220b8f323ca48850ac32a30acdb6c01e2fb30d4be9da7b`.
- Certificado QA SHA256 `a4dd25b049f27febcf0fdec6e1877d7369a62c07296430aadb626beae945fa93`. Paquete independiente R4; no actualización in-place de R3. No desinstalar versiones anteriores.
- Geometry neutral `TestViewportR3`: 24/24.
- Sin pruebas acústicas, físicas, de launcher oficial ni de transferencia de proyectos entre sandboxes. Las pruebas del diagnóstico emplean valores neutros declarados, no mediciones de tablet. Capturas de Android Canvas virtual; para Recursos se compone la decoración real del diálogo Android sobre el Canvas, sin usar datos de señal sintéticos en la captura. El contexto de pruebas sin manifiesto usa los estilos plataforma oscuro/claro de respaldo; el APK mantiene los estilos de diálogo R3.
- **Suite final exacta: 46/46 PASS en 100,28 s, proceso exit 0** (32 regresiones de R3 adaptadas sólo a geometría y flujo de ayuda/diagnóstico, 14 nuevos controles). Primera suite 45/45 no se suma.
- **33/33 PNG 1920 × 1200 íntegros, 15 pares de paletas**, incluyendo Mixer, desplazamiento de canales, recursos, Pistas, Piano Roll, Drum Grid, Teclado, escalas y VEL plegado/redimensionado. Verificación pixelaria de MASTER inmóvil mediante comparación de región y revisión visual representativa en ambos temas (capturas virtuales).
- G33 se mantiene pendiente, no se ha generado ni sustituido icono. Todas las ampliaciones 1.0 permanecen en STAND BY.

**Dictamen:** GO QA virtual para instalar y probar R4 de forma independiente, **PARTIAL** para aceptación integral de GUI por dependencia G33 y validación física acústica/recursos. Sin fusiones ni alteraciones de otros módulos.
