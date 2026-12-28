# SQST-GUI-003 · resultado de laboratorio

**GO para candidata QA; PARTIAL para cierre funcional integral; sin validación acústica ni física R3.**
Base: 60d304289add6fbac3eec79c6511f19c8de77a2b. APK R3: 1.181.454 bytes.
SHA-256: 6b94289ef2dc06fe50968d683ded98a45fef1a1d44d42ab433d519586c8299b9.
ELF ARM64: 09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469.
Certificado QA nuevo (v3): 66e691cd40b92affb3b2cc910a910017d962dbb5a93488e8c07fed8a0470c6bb.
Paquete org.mwave.seqtik.nativestudio.r3: independiente, R1 y R2 intactas. Las claves QA anteriores no están disponibles; no hay actualización in-place ni migración automática del sandbox.

| Puerta | Implementación / evidencia | Estado |
|---|---|---|
| G11 | DRUMS única por defecto, ocho instrumentos, proyectos antiguos sin fusiones, opción pista adicional. Test oldR2AndOneDrumKit / r3MixerAndKit. | PASS virtual |
| G12 | Ocho colores, celdas suaves, beat/subdivisión, velocidad y 16/32, capturas ambas paletas. | PASS virtual |
| G13 | Seguimiento con suspensión manual, mapa de épocas de AudioTrack y retorno por petición de bloque. Test rewindReleasesGatesAndMapsOnlyAfterQueue / r3ViewsAndControls. | PASS lógico/UI, cola real pendiente |
| G14 | Separación visual sin cambiar TIK, etiquetas cuando caben, dos notas contiguas y acorde visibles. | PASS virtual |
| G15 | Espectro estéreo sin cancelación por mezcla mono; lectura de picos nativos/PCM y L/R final de señal. Sin señal los indicadores no inventan datos. Código y control de metadatos PASS, no render ni señal en laboratorio. | PARTIAL, señal física pendiente |
| G16 | Mixer con vol/pan/M/S/maestro, cola segura, persistencia, N/D para rutas no preparadas, clipping final. Test mixMailboxAndNeutralBalance y r3MixerAndKit, C metadata PASS. | PARTIAL, aplicación acústica real pendiente |
| G17 | MotionEvent pinch/pan con anclaje, IDs y CANCEL, sin commit ni botones residuales en 3 vistas. | PASS virtual |
| G18 | R2 usaba límites enteros, el deslizador era desplazamiento y Drum ± cambiaba pasos. R3 usa única geometría continua y controles de escala; no afirmamos que todos los fallos físicos tengan una sola causa. | PASS virtual |
| G19 | 25..1600% exactos: 32,16,8,4,2,1,0.5 compases. | PASS virtual |
| G20 | Estado por vista, +/-/barra/pellizco/cifra sincronizados, reset y Todo. | PASS virtual |
| G21 | 1/2/4/8 compases, vacío, huecos, cruces/acordes, loop toggle, release/rewind, cola 2s; pruebas sobre eventos no audio. Edición estructural/REC usa snapshot hasta siguiente PLAY. | PASS lógico; reproducción física pendiente |
| G22 | Iconos Canvas cursor/lápiz/papelera/tijeras/doble documento/portapapeles/repetición/disquete. | PASS virtual |
| G23 | Estados exclusivos reales y sincronizados, ambos temas, preservación al cambiar vista. | PASS virtual |
| G24 | Modos, toggles, momentáneos, transporte, figuras; copiar separado de pegar; tras pegar se vuelve al cursor. | PASS virtual |

## Resultados reproducidos

- 32/32 JUnit/Robolectric API36 (22 TestStudioR3: 19 regresiones R2 adaptadas más 3 R3; 3 TestViewportTouchR3; 7 TestTransportR3) sobre clases de la compilación final: **45,231 s**, exit 0. Primer conjunto parcial: 24/25 por coordenada antigua 481 del tab Drum (se cambió a 382); registro conservado. Segundo conjunto 32/32 antes del fixture gráfico final; no se suman como casos nuevos.
- 24/24 controles de geometría Viewport independientes (Java neutral). 7 pruebas de transporte se ejecutaron también aisladas, no se suman a las 32.
- Compilación ARM64 NDK r27d real, 15 JNI exports, control C nativo de metadatos (sin boot/render): P_LEVEL original, P_PAN, mute, peak, límites, aislamiento por parte y guardas live R2 PASS. El inttoptr prohibido no aparece en IR. 
- 22 PNG Android Canvas/Robolectric 1920×1200, 12 específicos R3 y 10 regresiones de interfaz. Ambas paletas; no son fotos de tablet ni muestran niveles inventados. Revisadas visualmente las seis vistas representativas y geometría de todos los archivos. 
- APK: CRC, v3, zipalign 16KiB, arm64-v8a, DEX de Score/TIK/Runtime, catálogo original 10 motores/62 presets, assets iguales a R2. Sin permisos Android añadidos; backup, captura de audio y cleartext deshabilitados. Sin SAMPLE/GRAIN/SLICE. No hay ficheros de audio.
- Código original DSP y contrato upstream sin cambios. R2 LiveParams, Live, Edit, music, defaults, res, APK R1/R2/NS006 y las evidencias anteriores se preservan. Sampler amplía su mezcla existente sin crear motor; Spectrum analiza dos canales que ya existen.
- No se ejecutó una reproducción de audio, ni emulador FM1 ni hardware durante las pruebas. No CODEXJOS, no merges, workflows, cambios de permisos ni gastos. No se desbloquea F04.

## Limitaciones importantes

Los medidores muestran señal real cuando se produce localmente en tablet; el nativo mide pico mono pre-pan/bus, el PCM aportación postbalance/premaestro. Los buses son compartidos y su cola puede sobrevivir a Mute. El clip final no es garantía de ausencia de distorsión dentro del DSP. Las rutas no reservadas por límites de partes/voces / PCM no pueden habilitarse durante la reproducción; hay que parar y preparar. Las mezclas pendientes pasan a proyecto como ajuste solicitado, incluso si STOP cancela antes de hacerlo audible; el motor sólo aplica en frontera de bloque. Retorno/loop siguen audio ya encolado. Las notas nuevas REC se guardan pero el snapshot de la secuencia se actualiza al siguiente PLAY. Sin prueba de latencia, continuidad acústica, temperatura, consumo real ni recuperación de proyectos entre sandboxes. No desinstalar versiones previas.

Ver GUI-R3.md para instalación, gestos y protocolo local. Los registros de laboratorio y PNG están en evidence/gui-r3; los SHA-256 se fijan en GUI-R3-SHA256SUMS.
