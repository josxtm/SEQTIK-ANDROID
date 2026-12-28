# SQST-GUI-005 · Dictamen técnico
**GO para instalar la candidata QA virtual; PARTIAL para cierre integral:** no se han realizado instalación, launcher físico, gestos del sistema ni reproducción acústica en tablet. No se desbloquea F04 ni ninguna ampliación 1.0.

| Requisito | Dictamen | Evidencia |
|---|---|---|
| G33 | PASS empaquetado / físico pendiente | PNG original 1.159.987 bytes SHA-256 a0bfacc6910038858045d19f2e1137d1d205488aae0586f1ce0a00a43ef4eae1, cinco densidades y adaptive-icon, splash de Android. Verificación pixel-exacta del remuestreo. |
| G34 | PASS virtual | Scan-line, alternar, reanudar después de navegación manual, ayuda sin mutar. |
| G35 | PASS virtual | Rectángulo, selección acumulativa y por pista, desplazamiento de grupo con Snap común, límites MIDI/TIK, colisión atómica, transposición, operaciones, cancelación/pinch, Undo/Redo, VEL. Drum conserva instrumentos. 7 casos específicos. |
| G36 | PASS virtual | Se corrigió switch(lane%6) de R4 que seguía asumiendo dos pistas de percusión. Mapeo por función/nombre y motor; prueba de reordenamiento y pistas legacy. |
| G37 | PASS lógico / físico pendiente | Preferencia local, toggle, reentrada/foco, comportamiento barras transitorias mediante gesto Android previsto por API. No emular gesto físico del sistema. |
| G38 | PASS virtual | Mixer vertical y MASTER fijo, textos técnicos trasladados a Recursos, rutas y cálculos intactos. |
| G39 | PASS virtual | Controles de seguimiento y marcas de cabezal/final, prueba de píxeles continuo/discontinuo/color. |
| G40 | PASS virtual | 16/32 numeración real consecutiva a escala legible, regla superior compás/pulso, rangos consecutivos al alejarse. Resolución musical intacta. |
| G41 | PASS virtual / señal física pendiente | REPOSO/PAUSA/PREPARANDO/PLAY/FINALIZANDO, métricas N/D si no hay publicación real, medidores SILENCIO cuando dato cero medido. No se creó señal. |
| G42 | PASS virtual / físico pendiente | Ventanas propias, 12 acciones principales, 6 tarjetas iniciales y más según proyecto, 10 motores/62 presets realmente seleccionados, ajustes con Switch/SeekBar, X/Atrás, confirmación y guardado/apertura. El host no ejecuta preescucha ni consulta real de parámetros de tablet; la UI de parámetros se prueba con valores neutrales. |

## Evidencias verificadas
- **66/66** pruebas JUnit Robolectric API 36, 76.313 s en la ejecución consolidada final. 46 regresiones R4 + 20 nuevos casos (2 fullscreen, 6 visual/estado, 6 selección, 5 menús, 1 menú Grupo). Primera prueba parcial 13/13. Primera consolidación 64/65: un fallo en fixture tras cerrar diálogo por coordenadas fijas y relayout. Se adaptó a geometría real del View y mantuvo la aserción de selección. Sustitución de Stream.toList por bucle para API 31. Recompilado y nueva suite final; no sumar repeticiones.
- **27/27** controles Edit neutral con stubs mínimos y lógica real, **24/24** viewport neutral. No son pruebas físicas ni cuentan como inferencias/audio.
- **74 PNG** auténticos del Canvas Android virtual/diálogos decor en 1920 × 1200, dimensiones e integridad comprobadas, ambos temas. Capturas de estados neutrales de transporte y pruebas UI, no capturas de la tablet ni métricas inventadas. No se afirma que la máscara específica del launcher físico haya sido comprobada.
- APK 1.379.000 bytes; SHA-256 `079deef7b64099d230bd496c4c33645b5e66aa2c4b777ad059578fcdb2d80ec8`. Firma v3 RSA3072 cert SHA-256 `186178715f0c435a313827f67b6fa30f7f1dcf20a960c0b6cb3f01cc0733596c`, zipalign 16KiB verificado; APK inspección CRC, DEX, catálogo, permisos.
- libns.so idéntica a R4 `09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469`. Assets R4 idénticos, cinco APK históricas SHA verificados; sin cambios en algoritmos DSP, Output, Sampler, TransportCycle, Plan, music, motores o recursos sonoros. 10 motores/62 presets, 4 partes/8 voces nativas, 24 PCM. No hay ficheros WAV/PCM en APK, ni permisos INTERNET, backup/cloud o captura de audio.
- Identidad independiente R5, no desinstalar anteriores. Certificado R4 efímero no recuperable, entorno disponible no persistente/firmante seguro. No se publicaron secretos. Template actualización mantiene guardia de certificado R4.
- Sin Codex, sin hardware, sin audio fuera de tablet, sin costes adicionales, sin flujos nuevos ni cambios main o fusiones.

Pruebas, incidencias y hashes: `evidence/gui-r5/`, `GUI-R5-SHA256SUMS`; protocolo físico: `GUI-R5.md`; iconografía: `ICONOS-R5.md`.
