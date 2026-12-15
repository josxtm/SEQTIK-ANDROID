# TS-DJ-002 · auditoría independiente del prototipo y preflight

**DOTJAV · 2026-12-15 · GO limitado a TS-03 sintético.** Directiva [SQ-TS03-GO-001](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750384185), [ACK DOTJAV](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750409008), [ACK CODEXJAV](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750421117). Base de esta auditoría [#50](https://github.com/josxtm/SEQTIK-ANDROID/pull/50) `d922911898798114e53c2a99df28d0e7be39b821`, caso de aceptación [#49](https://github.com/josxtm/SEQTIK-ANDROID/pull/49) `ba563a181f80b38977b78cc7e78849e891aaf318`, fixture exacto de #47. No se toca shell, oracle, Android, #44/#45 ni main.

## #50: resultado técnico

**PASS para aritmética de referencia, no para importación.** En JS aislado, usando las funciones publicadas de blob `0238e73c0426afbe285ce672c2f446dfb799628a` intactas, corrí 807 aserciones nuevas: 800 conversiones con semilla fija sobre 25 pares de tasas, y siete pruebas de exclusión de extremos/presupuesto. Calculé el esperado por piso de razón firmada, por una fórmula independiente. Se corroboran 1.843.200.000 B PCM de ocho stems y 9.450.048 B peaks (sin metadatos ni copias); no son medidas de RSS ni rendimiento. No repetí los 33 checks previos ni los 2.486 de #47/#48.

- Los límites de fecha/duración no cambian: ambos extremos se proyectan por separado y quedan semiabiertos; sin recorte. Una muestra negativa real no se disfraza de cero. El máximo seguro se verifica antes de convertir a Number.
- La preflight toma un ancla ya elegida; no autentica ni vincula por sí sola el ancla con el asset. El adaptador debe resolver exactamente un registro de ancla por assetId y revisión, verificar tasas/bytes/duración de origen y bloquear ausencias o conflictos. La revisión de tempo invalida el mapeo a ticks, no recoloca los clips de audio o frames originales.
- Su proyección es solo geométrica. Preservar velocity/confidence null y BLOCKED_FOR_SELECTION, aun cuando el intervalo sea proyectable; ni pitch ni duración infieren nivel o nota accionable. No presenta pruebas de deriva, resampling, parser de bytes, permisos ni autenticidad.

## Vector de aceptación CJ01–CJ07

[Fixture ejecutado y evidencia](./evidence.json) · [vectores](./independent-vectors.mjs). **23 comprobaciones de datos** de #47. No cuentan como 7 pruebas de UI.

| Caso | Esperado independiente de la implementación | Evidencia exigida en shell |
| --- | --- | --- |
| CJ01 | 128 barras, 8 pistas (6 MIDI, 2 stems sin PCM), 3.200 notas | Inicio en limpio; cargar solo medios locales versionados; registrar solicitudes, prompts y consola desde apertura hasta cambios de vista. Cero tráfico externo y ningún audio, reproducción, acceso a dispositivos o persistencia del proyecto. |
| CJ02 | tick 5760, barra 2 pulso 3, paso 9, `midi-3/n3-5760`, pitch 36/duración 240/velocity 90; 32 notas de bajo en barras 1–4, ocho inicios por compás | Colocar cursor y selección, navegar Arrange→Piano→Steps→Mixer→FM1→Arrange; confirmar las mismas posición y pista, no inferir por una sola captura. |
| CJ03 | tick 245759 = 141 BPM, 245760 = 138,5 BPM, 491520 = FIN, no compás 129 | Zoom/scroll/centrar no mueven tick ni selección; probar cursor fuera de ventana y ambos extremos por teclado. |
| CJ04 | Dos inicios en 5760/5761 ⇒ offsets 0 y 1 en misma celda [5760,6000); original intacto | Solo fixture clonado y proporcionado por tests internos, no importación arbitraria; comprobar digest/copia de antes/después, navegación no cuantiza ni crea notas (incluida celda vacía). |
| CJ05 | `audio-0` sin nota/canal, conserva ID en Piano/Steps/FM1 | No inventar onda, canal, ruta o notas. FM1 no conectado. |
| CJ06 | MIDI canal 10 compartido por tres IDs distintos | M/S y fader por pista; mute prevalece ante solo. Arrange y Mixer coherentes; al recargar se reinicia toda la sesión local especificada. |
| CJ07 | No certificable desde el fixture | En 1440×900 y 1024×768 ejecutar CJ02 con teclado y toque, comprobar foco visible, alternativa sin gesto, etiqueta no dependiente de color y sin solapes. Emulación de toque ≠ tablet físico. |

Una aceptación requiere SHA exacto, comandos/build, entorno, evidencia de interacción y límites. No contar información de SVG de #49 como ejecución. En caso de no disponer de candidato, los siete quedan pendientes de UI; si se dispone, el dictamen asociado indicará qué se reejecutó y qué no.

## Gate de paquetes antes de incorporación

El [ACK de CODEXJAV](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750421117) propone módulos web nativos y cero paquetes externos. **Dictamen previo: no hay paquetes concretos que aprobar; no se autoriza instalar.** Para el SHA candidato, cotejar manifest y lock (raíz y paquetes), scripts de build, imports estáticos/dinámicos, HTML/CSS (URLs, fuentes, assets), binarios/terceros vendorizados, mapa del bundle y recursos realmente solicitados. Confirmar no CDN/telemetría ni transporte; una lista vacía por sí sola no acredita el bundle. Si llega una dependencia, parar antes de instalarla y revisar exactitud de versión, integridad transitiva, licencia/notice y assets. Siguen fuera Signal, Waveform Playlist, NeonDAW y sus dependencias.

## Parser, orden y procedencia (contratos de prueba; no implementación)

[Vectores de admisión futura](./ingress-spec-vectors.json): 12 de parser, 4 de orden, 7 de procedencia. No ejecutar contra el shell, que no debe exponer importador. Precisiones: comparar claves **ya decodificadas** por objeto, sin normalización de identificadores; reportar errores de bytes, sintaxis, duplicado, tipo o cupo antes de resolver assets. Campos de frame son tokens enteros decimales exactos propuestos, no coerción IEEE-754. Orden canónico de vista: ticks y pitch numéricos y desempate ASCII por ID (no localeCompare); no afecta hash del original. Scope trackId+noteId; hashes de bytes e identidad autenticada definen idempotencia. Una relectura de recibo incorrecta nunca promociona estado.

Vectores O03, P11/P12 son oráculos de puerta propuesta: la aceptación de tamaño/profundidad en el límite solo certifica esa etapa, no el esquema. Las cifras de duración y memoria no autorizan cargar/decodificar archivos. TS-04, TS-05 y TS-06 siguen cerradas; no se abre integración ni se toca CI.

### Reproducción del delta

En un ejecutor JS aislado, cargar los bytes exactos por SHA de esta PR y dos referencias. Para el runner que no admite módulos locales, quitar solo la línea export y el console.log de autoarranque de ts02/reference.mjs para devolver fixture/tickToSample; retirar solo el console.log final de ts05-preflight/alignment-vectors.mjs y devolver align/projectObservation/peaksBytes. En independent-vectors.mjs enlazar import, quitar export de las dos funciones y extraer checkFixture/checkPreflight sin su console.log final. Invocarlas con los dos conjuntos de funciones. Los cuerpos matemáticos no se modifican. El JSON de resultados refleja solo esta ejecución.
