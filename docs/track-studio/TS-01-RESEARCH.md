# SEQTIK TRACK STUDIO — TS-01 / investigación y contrato candidato
Estado: READY_FOR_REVIEW (documental). 2026-12-15. Responsable de propuesta: DOTJAV/B.
Autorización de investigación: conversación con Javier. No equivale a habilitación de implementación Android ni a modificación del alcance F00.

## Alcance y aislamiento
Propuesta de visor/editor de canciones completas para MUSIC ANALIZER, STEPPA y FM1 EMULATOR LAB. Mantener GUI oscura V0.2 aprobada como dirección visual: arreglo, piano roll, pasos, mixer, routing FM1 y comparación original/stem/notas/reconstrucción. No sustituir SEQTIK Android, ni modificar #44/#45, CI, permisos, main, firmware o puente universal. Referencia de coordinación: [SYNC scope split](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7716888080). La estabilización Android sigue independiente. No copiar material musical privado a GitHub.
 
## Evidencia estática fijada por SHA
| Proyecto | SHA | Evidencia inspeccionada | Decisión provisional |
|---|---|---|---|
| Signal | a1d10635d214bfbb2f3a895975ea3e54c204f23e | [README de piano roll](https://github.com/ryohey/signal/blob/a1d10635d214bfbb2f3a895975ea3e54c204f23e/app/src/features/piano-roll/README.md), [canvas](https://github.com/ryohey/signal/blob/a1d10635d214bfbb2f3a895975ea3e54c204f23e/app/src/features/piano-roll/components/canvas/PianoRollCanvas.tsx): GLCanvas, ghost tracks, transformaciones de scroll, estado y gestos acoplados a hooks | Spike de renderizado y selección; no importar app completa ni asumir componente plug-and-play |
| Waveform Playlist | c0f7ab5c5b6675d187ca1395097dc1f29d310995 | [useWaveformDataCache](https://github.com/naomiaro/waveform-playlist/blob/c0f7ab5c5b6675d187ca1395097dc1f29d310995/packages/browser/src/hooks/useWaveformDataCache.ts): generación de peaks en worker, caché por AudioBuffer, reintentos limitados, limpieza | Spike de peaks/zoom; preferir peaks precalculados por backend para canciones largas, sin segundo transporte |
| NeonDAW | 81eef8ae073bd600adeed531670167b02a7dacb5 | [ChannelStrip](https://github.com/XanthanL/neon-daw/blob/81eef8ae073bd600adeed531670167b02a7dacb5/src/components/Mixer/ChannelStrip.tsx): referencias a Fader, Knob, LevelMeter, store y audio/FX | Referencia UX; reconstruir controles desacoplados de Tone.js y store propio |
| SEQTIK Android #44 | 8186d2151d834e1224e1138d2af5b98001383902 | [ProjectJson](https://github.com/josxtm/SEQTIK-ANDROID/blob/8186d2151d834e1224e1138d2af5b98001383902/tik-core/src/main/kotlin/org/mwave/seqtik/project/ProjectJson.kt), [PhraseEditor](https://github.com/josxtm/SEQTIK-ANDROID/blob/8186d2151d834e1224e1138d2af5b98001383902/tik-core/src/main/kotlin/org/mwave/seqtik/editor/PhraseEditor.kt), [PianoRollScreen](https://github.com/josxtm/SEQTIK-ANDROID/blob/8186d2151d834e1224e1138d2af5b98001383902/app/src/main/java/org/mwave/seqtik/probe/editor/PianoRollScreen.kt) | Preservar ProjectJson v1; adaptador explícito de fragmentos |

Los tres upstream declaran MIT en sus repositorios; revisar LICENSE fijada, atribución, assets, licencias transitivas y lockfiles antes de incorporar código. Inspección parcial de fuentes, no build ni auditoría integral. SEQTIK GPLv3; decisión de distribución pendiente. 
ProjectJson v1: PPQN 960, exactamente una frase 1–8 compases 4/4 (3840 ticks/compás), máximo 4096 notas, 1–4 cabezales, hasta 8 rutas lógicas, JSON máximo 2 MiB. No persiste dirección física, sesión o estado armado. PhraseEditor valida pitch 0..127, velocity 1..127 y duración dentro de frase. No extender el esquema v1 silenciosamente.

## Arquitectura candidata
React/TypeScript como cliente de laboratorio independiente (no decisión final Android). ProjectCore puro y versionado; RenderView adapters; Analysis import; Transport adapter; FM1 routing adapter. Audio/nota/step comparten cursor y mapa de tempo. Ningún widget inicia reproducción o conexiones por sí solo. Reloj monotónico autoritativo durante reproducción; mapa tempo para convertir ticks a muestras y viceversa. Datos audio a frecuencia de origen; peaks multirresolución con worker/servidor, sin guardar PCM en JSON. Importación de análisis inmutable y capa de correcciones reversible. En MVP: no conexión real, reproducción local autorizada posterior, no auto-arm, no envío MIDI automático. Adaptador de FM1 futuro solo capacidades admitidas por EMULATOR LAB; ninguna ampliación de permisos.

## Contrato candidato TS-PROJECT v0.1
Namespace independiente de SEQTIK v1. Ejemplo sintético, no canción real ni contrato congelado:
```json
{
  "schema": "seqtik.track-studio",
  "schemaVersion": 1,
  "id": "ts-synthetic-001",
  "ppqn": 960,
  "durationTicks": 30720,
  "tempoMap": [{"tick": 0, "bpm": "141"}],
  "meterMap": [{"tick": 0, "numerator": 4, "denominator": 4}],
  "tracks": [
    {"id": "kick", "kind": "midi", "name": "KICK", "channel": 10,
     "notes": [{"id": "k1", "startTick": 0, "durationTicks": 120, "pitch": 36, "velocity": 100}]},
    {"id": "bass", "kind": "midi", "name": "ACID BASS", "channel": 1,
     "notes": [{"id": "b1", "startTick": 240, "durationTicks": 240, "pitch": 36, "velocity": 96, "confidence": 0.87}]},
    {"id": "stem-bass", "kind": "audio", "name": "BASS STEM",
     "clips": [{"assetId": "synthetic-asset-001", "startSample": 0, "sampleCount": 48000, "offsetSample": 0}]}
  ],
  "assets": [{"id": "synthetic-asset-001", "sampleRate": 48000, "channels": 1, "sampleCount": 48000, "status": "placeholder"}],
  "analysis": {"origin": "synthetic", "revision": "demo-001"}
}
```
Propuesta semántica: ticks enteros no negativos; BPM decimal positivo representado como string; eventos ordenados; fin exclusivo; muestras enteras en reloj de cada asset con offset de clip en timeline de audio de frecuencia explícita (definir en TS-02 antes de congelar); confidence [0,1] opcional y no inventar si ausente; IDs estables; MIDI y audio no confundidos. Definir curva pitch bend/CC, mapa tempo/métrica, procedencia de notas, clips, hash assets, revisiones y límites de memoria. El ejemplo no se debe reproducir como archivo real: asset placeholder.
Exportador: seleccionar pista y ventana de 1–8 compases 4/4 a 960 PPQN, rebasar ticks a cero, tratamiento explícito de notas que cruzan frontera (MVP rechaza y reporta; no recortar en silencio), rechazar tempo variable o métrica no soportada, mapear hasta 4 cabezales y rutas lógicas, generar ProjectJson v1 mediante adaptador validado. No guardar datos TS en v1 ni convertir confidencias en velocity.

## Backlog y puertas
| ID | Entrega | Criterio |
|---|---|---|
| TS-01 | Auditoría estática / documento | SHA y rutas fijadas; límites y licencias; revisión D/C |
| TS-02 | Contrato y fixtures sintéticos | JSON schema + validación + mapa tiempo; exportación de ventana sin pérdida silenciosa; sin material privado |
| TS-03 | Shell GUI V0.2 aislada | Arrange/Piano/Steps/Mixer/FM1 y comparación, datos reales del fixture, un cursor, sin salida MIDI |
| TS-04 | Spike visual externo | Signal/peaks/controles, dependencias fijadas, prueba tablet y escritorio, medir rendimiento y memoria |
| TS-05 | Importación MUSIC ANALIZER | Trazabilidad y confianza, comparación original/corrección, importación local autorizada |
| TS-06 | Playback y routing | Contratos EVENT DRIVE/EMULATOR LAB aprobados; emulación admitida, Stop/Panic y no auto-arm |
| TS-07 | Validación STEPPA | métricas de precisión y corpus autorizado; diferenciar síntesis de recuperación original |

Pruebas candidatas TS-02/03: a 141 BPM, 960 ticks = 60/141 s; 3840 ticks = 240/141 s; conversión reversible con tolerancia de una muestra al mapear a PCM con redondeo explícito; 128 compases, 8 pistas, zoom/pan conservan cursor; misma posición entre arreglo y piano roll; editar una nota no altera evidencia original; undo/redo; invalidar rutas físicas; exportador rechaza 9 compases, pitch 128, notas cruzadas y tempo variable. Metas de rendimiento se medirán en dispositivo de referencia, no afirmar FPS todavía.
 
## Estado
Inspección estática parcial realizada. No se ejecutó código, no se instalaron dependencias, no se construyó aplicación ni se validó latencia o audio. Próximo paso: revisión de dirección/DOTJOS y autorización de spike independiente TS-02/03, sin afectar CI P0 ni APK existente.
