# L6 STUDIO R05 · Informe para Dirección

[APK 0.5.0](../../entrega/L6-STUDIO-R05.apk) · [Huellas](../../SHA256SUMS) · [Pruebas JVM](jvm.txt) · [Base R03](https://github.com/josxtm/SEQTIK-ANDROID/tree/b2bd2bc/L6-STUDIO)

**Candidata a prueba física.** Se tomó como base el último commit disponible de L6-STUDIO, b2bd2bc. No se encontró una R04. El alcance corresponde al resumen recibido de 1000027092, 1000027095 y 1000027098. Los vídeos no estaban accesibles para contrastar fotogramas, tiempos o acciones individuales. No se ha certificado el comportamiento con la mesa.

**Instalación independiente.** La clave privada anterior no estaba disponible. L6 STUDIO R05 usa el paquete Android `studio.l6.r05`, versionCode 6 y un nuevo certificado de desarrollo. Se puede conservar R03. Las preferencias y el historial de R03 quedan separados. Cerrar R03 y otros editores antes de abrir USB en R05. El funcionamiento sigue siendo local, mediante MIDI nativo, sin permisos declarados, red, servicios de pago ni cambios en firmware o SEQTIK STUDIO. Rama separada, sin fusión.

## Cambios y límites

| Área | Comportamiento verificable |
| --- | --- |
| Selectores | Se conserva [el mapa y seguimiento de R03](../r03/README.md). HIGH, MID FREQ, MID, LOW, AUX 1, AUX 2, EFX, PAN y LEVEL seleccionan seis destinos cada uno. LOCAL cambia la vista sin escribir en la mezcla. SEGUIR CC infiere el banco por canal y CC recibidos, también en solo RX. Se excluyen CC ambiguos, LFO activos y ecos idénticos al último envío durante 600 ms. |
| Sincronización | Las tres vistas leen la solicitud desde que el usuario mueve el control. Antes había que esperar al envío. La cola agrupa el último valor de cada control y mantiene el máximo compartido de 40 CC/s. Una lectura durante la espera queda detrás de la solicitud local. Al cancelar antes de transmitir vuelve a verse la lectura. Tras el envío prevalece el próximo RX, aunque difiera del valor solicitado. |
| Indicadores | RX identifica un CC observado, que puede ser eco o automatización. El contador solo incluye lecturas actuales. ↑ marca una solicitud local, en cola o transmitida, hasta recibir un valor. El guion indica desconocido, ~ conserva una referencia histórica y × indica asignación inválida o ambigua. El historial nunca se transmite al conectar. |
| Mandos | Arrastre vertical relativo con umbral táctil Android, pulsación larga para escribir 0–127 y doble toque para aplicar la referencia. Un toque breve aislado no escribe. Sin valor inicial se evita un salto de ganancia. Para empezar, girar la mesa, mantener para fijar el valor o hacer doble toque. El fader absoluto admite arrastre desde el inicio. La zona de cada encoder HARDWARE mide 106 × 150 en el lienzo 1200 × 720 y cada fila de MIXER 149 × 46. |
| Botones | MUTE, MONO, USB y COMP con dato se invierten directamente también desde EDITOR → MIDI CC. Dos pulsaciones rápidas usan el valor en cola. Sin dato se elige explícitamente OFF u ON. Se mantienen las confirmaciones de escena y escritura de configuración. FX TYPE ofrece cinco opciones. |
| Legibilidad | Se separan cifras y anillos pequeños, se refuerza el contraste y se distribuyen los interruptores estrechos en dos líneas. Los pads muestran nota y dB junto al dato bruto. Se conservan ms de efectos y Hz del LFO. |

**Límite del protocolo.** No se ha acreditado un mensaje que comunique el botón físico aislado o permita encender su LED desde Android. Los anillos dibujados representan posiciones de control. USB 2 lee la configuración, sin proporcionar una instantánea completa de mezcla. La actividad RX no demuestra por sí sola el movimiento de un LED físico ni el resultado acústico.

**Referencia de doble toque.** Los [valores de Companion d97fb14](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/config/midiConfig.ts) son 64 para las cuatro bandas de EQ y PAN, 0 para AUX 1/2 y EFX, y 100 para LEVEL. Son valores iniciales documentados en ese software. No consta que LEVEL 100 corresponda a ganancia unitaria ni que sean valores de restablecimiento del firmware. El control LEVEL puede subir al hacer doble toque. Se mantienen números MIDI donde falta una conversión acreditada. En [pads](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/components/AdvancedSettings.vue), 0 indica −∞ y 1–59 equivalen al valor menos 49 dB. La convención de notas usa C3 = 60.

## Regresión y aceptación

La batería JVM con aserciones cubre 1.548 intercambios simulados, 108 rutas de banco en dos mapas, 66 controles con solicitudes y RX intercalados, 11 interruptores, 54 referencias, límites de LFO, 35 escrituras de configuración simuladas con relectura, reconexión, escenas, puertos y 38 capturas de Companion. Las cifras se refieren a conjuntos de pruebas con cobertura solapada.

**Android 9 API 28 · PASS.** [Registro Android](gui.txt) · [Firma y manifiesto](apk.txt). R03 y R05 quedaron instaladas simultáneamente. Se comprobó el repintado real de los nueve botones en ventana de 1280 × 776 y se detectó el diálogo CC83 por accesibilidad tras mantener pulsado LEVEL. En la superficie de 1200 × 720 se verificaron las tres vistas, seis pestañas del editor, la lectura 117 del fader, cambios de banco por CC, arrastre y liberación, cancelación, doble toque, pulsaciones MUTE, MONO y USB y desconexión. La instrumentación está separada de la APK entregada. Los valores de estas imágenes se inyectaron sin USB.

[HARDWARE](hardware.png) · [MIXER con solicitudes](solicitud.png) · [EDITOR](mapa.png)

Para repetir las pruebas desde L6-STUDIO, ejecutar `bash build.sh` y luego `bash gui/test.sh` en un emulador de ensayo sin USB. El contraste adicional se ejecuta con `python3 test/compare_companion.py /ruta/zoom-l6-companion` en la revisión d97fb14. La clave de desarrollo generada localmente se conserva fuera de Git.

### Verificación pendiente en una sesión con la L6

1. Con monitorización baja, anotar valores de partida. En HARDWARE recorrer los nueve bancos sin USB. Conectar, esperar el mapa y comprobar cada selector físico primero sin giro y después con un paso de encoder. Registrar origen, canal, CC y valor en MIDI. Repetir con SEGUIR CC apagado.
2. En MIXER y HARDWARE comparar anillos y fader con la mesa. Probar arrastre, pulsación larga y doble toque con niveles seguros. Contrastar ↑ con el siguiente RX. Verificar los once interruptores, FX y la vista MIDI CC. Restaurar los valores de partida.
3. Probar solo RX, reconexión y lectura de mapa. Comprobar que no se transmiten valores históricos. Probar pads y parada de LFO en una configuración de ensayo. Registrar modelo de tablet, Android, firmware y traza ante discrepancias.
