# SQST-GUI-006-RESULT · R6

**GO QA virtual / PARTIAL cierre integral (tablet pendiente).** No certificación física ni acústica. Base R5 exacta `3bb88a3f529c8fbd198a8dd400682313f516493d`, rama propia `research/sqst-gui-006`.

APK: `SEQTIK-STUDIO-GUI-R6-arm64.apk`, 1.387.204 bytes. SHA256 `0003914530fbb0069d63e0f5a662268a70cbd914ba57662dd46e5b712cd353e1`. Firma v3, CRC y alineación 16 KiB PASS. Certificado QA SHA256 `38bd9de6dc56b6be4f3280f090f18256c99b743aa3fe61e8a101e835099a6e88`. Paquete separado `org.mwave.seqtik.nativestudio.r6`, versionCode 8 / 3.0-gui6, min SDK 31, target 36, arm64-v8a. No desinstalar versiones previas. Firmante seguro persistente R5 no disponible, no publicación de clave/password, firma efímera eliminada. Ver protocolo en GUI-R6.md.

| Puerta | Dictamen virtual | Evidencia verificable | Pendiente físico |
|---|---|---|---|
| G43 | PASS | TestToolbarR6 4 casos, regresiones de edición: orden/estados, paste single/grupo, espera/cancelación, Snap/offsets, rechazo, Pistas destino confirmado, Drum, duplicado, atomicidad y Undo/Redo, pellizco | Táctil tablet y ergonomía |
| G44 | PASS | TestMenusR6 y TestAdaptiveR6: menú 12 acciones 4×3, todas dentro del viewport a 1920×1200 sin scroll, superficie menor adaptada con acceso a última acción, navegación anterior/siguiente y selector | DPI, fuente e insets reales |
| G45 | PASS | Escucha previa y fullscreen visibles y independientes, selector tema, seek 1–127; preferencias locales recuperadas al reabrir Activity, X/Atrás y proyecto local | Preescucha real solo tablet |
| G46 | PASS visual virtual | Tarjetas y separación real icono/texto >=8 dp, sol/luna vectoriales, + en duplicado, icono aprobado intacto; ambos temas, 62 presets conservados | Launcher y presentación física |
| G47 | PASS lógico/UI, PARTIAL físico | TestMixerR6: escalas derivadas de la función real, ajuste exacto, límites, Apply/Cancel, doble toque/no salto/arrastre, cancelación, pausa, mailbox PLAY, persistencia. L/R y puntos de medida R5 intactos | Señal real, latencia, toque físico y texto del campo de edición |
| G48 | PASS virtual | Proporción y último extremo por geometría, sin exceso=ausente, overflow fino ambos temas; flechas y deslizamiento; comparación de píxeles MASTER fija | Táctil tablet |
| G01–G42 | PASS regresión virtual | 66 regresiones preservadas, incluidos transport/loop, viewport, grupo, fullscreen, recursos, mixer y 62 presets. Se adaptan únicamente coordenadas/índices de nuevos controles y doble toque PAN, no se reescriben pruebas históricas. | Funciones acústicas/físicas previas no se recertifican |

**Resultados propios integrados**: ejecución final 83/83 JUnit Android virtual API36/Robolectric 4.16.1 en 93,541 s, exit 0 (66 regresiones + 17 nuevas: 4 toolbar, 7 menús, 1 superficie menor, 5 mixer). Primera ejecución 82/83, 111,825 s: CANCEL tras UP no cancelaba pendiente cuando la captura ya terminada; corregido antes de la guarda, sin omitir prueba. No se suman ejecuciones preliminares. 88/88 PNG auténticos de la ejecución virtual Android Canvas y decor de Dialog, 1920×1200, ambos temas, CRC PNG. No son fotos ni ejecución en tablet.

La inspección de la ventana numérica confirma que cabecera, slider y pasos ±1 muestran valor exacto; la representación del texto en el campo Android aparece vacía en el render virtual (getText, cambio, rango y Apply funcionan). Requiere verificación de teclado/visual en tablet; no se inventan píxeles. La nueva escala dBFS y mediciones permanecen vinculadas a la ruta original, sin emitir sonido ni falsificar mediciones. La evidencia PLAY es neutral de la cola de mensajes, no ejecución DSP.

**Conservación**: SHA256 de libns.so `09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469`, comparación binaria R5; activos intactos, PNG original `a0bfacc6910038858045d19f2e1137d1d205488aae0586f1ce0a00a43ef4eae1` y todas sus densidades y recursos idénticos. 10 motores / 62 presets, 4 partes / 8 voces nativas compartidas / PCM24, Score v2/TIK960/Runtime, Edit/Plan/Output/Sampler y límites sin modificación. Seis APK anteriores exactas (NS006/R1–R5). Sin permisos Android añadidos, backup/playback capture/cleartext desactivados, sin ficheros sonoros en APK. Ningún firmware, hardware, audio, CODEXJOS, merge ni workflow. F04 y mejoras 1.0 permanecen bloqueadas. Coste adicional 0 €.

Registros: evidence/gui-r6/ (compilación, tests-first, tests-final, auditoría, firma, integridad visual, protección, toolchain). Todos los archivos de entrega y APK históricas constan en GUI-R6-SHA256SUMS.
