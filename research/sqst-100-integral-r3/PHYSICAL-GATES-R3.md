# Única validación agrupada de SEQTIK STUDIO 1.0 (NO ejecutada)
Coste 0. Solo FM1-TABLET-REF-001, datos de prueba, sin red/audio fuera de tablet, sin flashear. Aprobar primero alcance de única APK y firma conforme FIRMA-FINAL.md. No generar APK en R3.
| Puerta | Procedimiento breve | Criterio / estado |
|---|---|---|
| P00 | Instalar versión estable al lado de R13, restaurar una copia de prueba, abrir/guardar/reabrir, verificar R12.1 dos recuperaciones repetidas | Sin sobrescritura, DSP/ícono/ABI y certificate pin; pendiente físico |
| P01 | Piano Roll/Drum Grid, editar/Undo, selección, zoom, Mixer, R7→R13; PLAY/STOP/PAUSE/Panic, nota compartida, gates | Sin regresión ni notas colgadas; pendiente |
| P02 | XCHORD, arpegiador editable, Swing/Humanizer/Generative, clips 1/2/4 compases/repeticiones/silencio final, curva/interpolación, Undo/guardado | Score v2/TIK960 y resultado persistido, audio solo tablet; pendiente |
| P03 | SAF local no sincronizado: .seq/MIDI/Score, provocar nombre existente, cancelar, simular falta de espacio sin borrar datos propios, verificar relectura y confirmar stage/rename | No sobreescritura; provider real y carreras externas no acreditadas por fake |
| P04 | WAV local: composición de prueba en tablet; comprobar temporización frame/tail/PCM16, parar antes de publicar, SHA/relectura local; mover pista durante selector, trim/reset de WAV propio | No perder original, no subir WAV. Gate de almacenamiento confirmado antes de habilitar exportación; pendiente |
| P05 | MIDI: prueba local CC y luego, solo admisión específica USB/virtual, dispositivo identificado y puertos correctos; conectar/desconectar, hotplug y callback tardío, STOP/Panic, distintas fuentes/pitch compartido, saturación, TX sin eco, Clock 24PPQN y pérdida de reloj | No abrir puerto físico hasta autorización, sincronía real pendiente |
| P06 | BIG SCREEN HELLO/INFO/full/partial, timeout, reconexión con versión/protocolo comprobados; solo tras admisión P05 | No afirmar RX/TX físico por frame sintético, no Bluetooth |
| P07 | FX por efecto: bypass exacto, estabilidad, latencia/recursos/acústica en tablet, parámetros y límites | Gate cerrado; no incluir lib candidata en APK estable sin aceptación |
| P08 | KEYS comparar fuente host original→44100 (ataque y fase de rate, máximo lookahead, host efectos); SCINTILLA únicamente con origen/licencia y patch autorizados; CS1 medir serial vs original, bloque 256→128/latencia, estabilidad y memoria | Candidatos no seleccionables; no ampliación 4/8/24. Pruebas acústicas separadas exclusivamente tablet |
| P09 | STEMS/FREEZE: demostrar taps aislados/semántica seca vs FX, recomposición o diferencia declarada, cancelación, render y hash local, restauración preservando ediciones y proyecto | B: stock buses/limiter/voice-pool compartidos; fake receipts no son stems |
| P10 | M02 técnico/firma final: comprobar certificado exacto, code monotónico y luego futura actualización estable sin desinstalar | Reutilizar custodia F00C; no clave nueva ni secreto por chat |
| P11 | RP05 real/Analyzer, H06/F09, DOCK F06, 1.1 | Fuera de alcance o bloqueados. No activar |
## Recomendación
GO de consolidación virtual del código R3. NO_GO a habilitar funciones pendientes de aislamiento, derechos o hardware. Solicitar a Dirección una **única APK final de alcance estable** tras aprobar; no empaquetar candidatas nativas/FX, ni conectar MIDI físico, ni Freeze/Stem; WAV local permanece tras puerta de privacidad tablet. No prometer "30/30" físicas ni una campaña 1.1.
