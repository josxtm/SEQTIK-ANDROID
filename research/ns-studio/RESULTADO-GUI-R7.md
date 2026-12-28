# SQST-GUI-007-RESULT · R7

**GO QA virtual / PARTIAL cierre integral (tablet pendiente).** Base exacta GUI R6 `c5733de130834059587304b46baafb9d841b35a1`; rama `research/sqst-gui-007`. Sin certificación acústica/física.

APK `SEQTIK-STUDIO-GUI-R7-arm64.apk`, 1.391.300 bytes, SHA256 `b05b239c9266302db8838d4569039b68a216e2a74085c9e3d1445c78730acfd7`. CRC ZIP, firma v3 y alineación 16 KiB PASS. Certificado QA SHA256 `e1abd49cad9833ee0301f33529290dbf60a98512d7affc17a6b93946d09860b5`. Paquete separado `org.mwave.seqtik.nativestudio.r7`, versionCode9 / 3.0-gui7, API31–36, arm64-v8a. No desinstalar anteriores ni borrar proyectos. Firma R6 efímera no disponible; clave R7 efímera eliminada; sin migración automática entre sandboxes. Modo update exige certificado R6 exacto.

## Reproducción independiente del defecto

Se ejecutó exactamente el código base R6, sin aplicar parches a sus clases, y la misma prueba MotionEvent sobre R7 final. Copias de notas obtenidas con botones Copiar/Pegar; no se llama directamente al método de movimiento. Arrastre desde 10 ticks antes del borde derecho, +480 ticks y +2 semitonos; equipo virtual a 1920×1200. 
| | Posiciones | Duraciones | Alturas MIDI | Velocidades |
|---|---|---|---|---|
| Antes ambas | 960, 1380 | 240, 360 | 60, 64 | 70, 90 |
| R6 después (FAIL) | 960, 1380 | 720, 840 | 60, 64 | 70, 90 |
| R7 después (PASS) | 1440, 1860 | 240, 360 | 62, 66 | 70, 90 |

La raíz es `Roll.down` asignando edge incondicionalmente en Piano a partir de 22%/17px, incluso con grupo seleccionado. El desplazamiento resultante en `Roll.move` se interpreta como resize sin transposición y `Edit.shifted` lo propaga. Además el hit-test por tick no siempre coincide con el cuerpo mínimo dibujado. Se da prioridad al movimiento del grupo desde cualquier parte seleccionada, se limita el resize individual a tiradores realmente distinguibles y se agrega guardia de resize colectivo explícito. El fallo R6 **no se oculta**: `evidence/gui-r7/g49-r6-reproduction.log` 1/1 FAIL en 18,711s (expected240 actual720), imágenes `r6-g49-{before,preview,after}.png`. R7 misma prueba PASS, `r7-g49-{before,preview,after}.png`.

| Puerta | Dictamen | Evidencia propia / límites |
|---|---|---|
| G49 | PASS virtual | Arrastre real de grupo pegado, diagonal, temporal/tonal en Piano, Pistas y Drum temporal, 4 escalas 25/100/800/1600, notas cortas/largas, conservación de atributos, Snap común, previsualización, Undo/Redo, límites y cancelación. Pistas mantiene grupo por pista activa, sin cambiar instrumento ni alterar otra pista. |
| G50 | PASS virtual | Tiradores visibles solo con ancho/alto distinguible; note corta, fila densa, borde cortado priorizan mover. Group priority incluso arrastre en trash/split, toque conserva modo; duración de grupo por acción explícita. CANCEL/pinch no escriben. |
| G51 | PASS virtual | Dos dedos vertical/horizontal y pinch con bloqueo de eje; scrollbar MIDI 1–127; −/+ Oct, semitonos, tecla y fila alineadas, preescucha ruta neutral. Timer 120ms desplaza vista al arrastrar grupo en bordes, UP/CANCEL detienen; proyecto inmutable hasta confirmación. Solo scroll vertical no deshabilita seguimiento horizontal. |
| G52 | PASS virtual (17/17 R6) | Solo pruebas G43–G48: barra/pegado/duplicado, menú 12 en 4 columnas, Escucha previa/Ajustes sin recortes, preferencias, mixer escalas numéricas, fine/doble tap, scroll proporcional, MASTER fijo. Se adapta índice de cuarta tarjeta nueva y etiqueta R7 sin eliminar las comprobaciones. No se repiten 66 pruebas históricas previas. |
| G53 | PASS virtual | TRIO→ARP LEAD asignado realmente en pista llamada DRUMS, icono teclado; cambio de nombre no altera motor, notas, parámetros, M/S, volumen/pan. Long hold/menú, cancelación, Undo/Redo y guardar/reabrir mediante widgets reales. |
| G54 | PASS visual virtual | Grupos 4+4+2, centros y 40×40 zonas lógicas no reducidos, estados y ayuda larga conservados. |

**34/34** PASS JUnit/Robolectric Android API36 final en 53,923 s, exit0: 17 regresiones R6 G43–G48 y 17 pruebas nuevas (reproducción 1, edición 8, scroll 5, iconos/rename/separadores 3). Primera ejecución R7 33/33; final añade control de tiradores invisibles en filas densas, sincroniza VEL con previsualización y confirma que navegación exclusivamente vertical no suspende seguimiento horizontal. No sumar ejecuciones preliminares. 56 PNG 1920×1200 verificados con CRC (53 R7 más 3 R6 del diagnóstico original), ambos temas. Capturas auténticas Android Canvas y decor de ventana virtual; no dispositivo físico. No se ejecutó sonido ni medición acústica. Mantener la limitación física de teclado/input numérico del mixer de R6.

**Conservación:** libns.so SHA256 `09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469`, byte idéntico R6, assets y PNG original `a0bfacc6910038858045d19f2e1137d1d205488aae0586f1ce0a00a43ef4eae1` intactos. 10 motores / 62 presets, 4 partes / 8 voces nativas compartidas / PCM24, Score v2/TIK960/Runtime, Plan/Output/Sampler/MixerPanel y archivos musicales de código sin modificación; siete APK históricas (NS006 + R1–R6) intactas. Sin permisos nuevos, sin audio fuera tablet, sin CODEXJOS, merge, CI nueva o coste. No se inicia mejora 1.0; F04 bloqueada. El propietario debe validar físicamente ergonomía, sonido, insets, táctil y actualización.
