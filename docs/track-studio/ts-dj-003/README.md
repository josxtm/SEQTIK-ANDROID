# TS-DJ-003 · Ingreso sintético para Track Studio V0.3

Módulo de DOTJAV para la única candidata de CODEXJAV. Base V0.2 #52, commit
1b8395b22e7fc1b328a999a2a9ec91bfc4c5e7ad. Es una entrega del módulo, no una
segunda candidata, aprobación de TS-03 ni habilitación de TS-05 real.

## Integración

Copiar por SHA únicamente track-studio/ingress.mjs y, si conviene, reutilizar
track-studio/tests/ingress-fixture.mjs en el ensamblador del shell. La fixture
exporta bytes, context, receipt y expected. El recibo del ejemplo tiene un SHA
literal de custodia sintética; el módulo vuelve a calcularlo. No generar el
recibo desde los bytes arbitrarios aportados por un operador y no aceptar un
contexto, recibo, callback de hash o estado procedente del JSON entrante.

    await ingestSyntheticBatch(bytes, receipt, context, previousState?)
      // { ok, status, state, diagnostic:{code} }
    reprojectSyntheticState(previousState, context)
      // mismo resultado; síncrona. No ejecuta admisión.
    orderedSyntheticPreview(batch.rows)
      // copia ordenada de geometría, sin MIDI ni edición

Omitir previousState solo al iniciar una sesión. Retener el estado devuelto
por el módulo, no deserializarlo. Publicar en el shell el nuevo estado solo
tras ADMITTED o REPROJECTED y **serializar** admisiones/revisiones de tempo:
dos operaciones async desde el mismo estado son propuestas independientes,
no una transacción global ni persistencia. DUPLICATE devuelve la misma
referencia, al igual que REJECTED y CONFLICT. No hay excepción de negocio que
obligue a repoblar la vista. Renderizar únicamente datos permitidos con DOM
seguro; el módulo no certifica el contexto HTML.

## Estructuras cerradas

| Estructura | Campos |
| --- | --- |
| Envelope JSON | schema literal seqtik.synthetic-ingress/v1, batchId, projectId, baseRevision, producer, assets, alignment, observations |
| Producer | module literal synthetic-test, runId, fixtureId, fixtureRevision. Coincidencia exacta con contexto. |
| Asset | id, byteSha256 (minúsculas, 64 hex), sampleRate (8000–192000), channels (1–2), frameCount (1–2^40). Solo descriptor sintético: no PCM ni licencia inferida. |
| Alignment | assetId, anchorSourceFrame, anchorProjectSample. Una ancla registrada por cada asset; origen/destino explícitos, sin autoalinear. |
| Observation | id único en lote, assetId, trackId MIDI registrado, startFrame y endFrame exclusivos [start,end), pitch 0–127, velocity 1–127 o null, confidence [0,1] o null, selectionState CANDIDATE o BLOCKED_FOR_SELECTION. Si confidence es null se exige BLOCKED_FOR_SELECTION; ningún valor se eleva a nota elegida. |
| Receipt separado | synthetic:true, principal ASCII confiable, rawSha256. Coincidencia contra bytes exactos y principal del contexto. No dentro del JSON. |
| Contexto del shell | synthetic:true, principal, producer, assets, alignment, project y opcional sha256(bytes). Callback confiable async/síncrono que devuelve hex minúscula, solo si falta Web Crypto; no fallback sin verificación. |
| Project confiable | id, revision, tempoRevision, sampleRate, durationSamples independientes del tempo, ppqn:960, durationTicks (1–1024 compases de 3840), tempoMap lista ordenada de tick+bpm decimal, trackIds MIDI. No importar Project Core por esta API. |

IDs ASCII, 1–128 caracteres; sin URI, texto de UI libre, rutas o blobs.
Límites: 16 MiB de bytes, 16 contenedores de profundidad con raíz 1,
4 millones de nodos JSON, 128 assets, 64 pistas registradas, 65.536
observaciones por pista/lote, y 262.144 filas retenidas y 64 lotes por
sesión. UTF-8 obligatorio sin BOM, sin sustitución de caracteres
inválidos, pares sustitutos JSON válidos y claves decodificadas únicas
en cada objeto. Rechaza tokens fraccionales/exponentes en enteros,
incluidos los cuatro campos G01 aunque la clave se codifique escapada.

## G01–G04 y evidencia musical

- G01/#55: análisis léxico antes de convertir. G02/#51/#55: estructura
  estricta, campos completos, tipos/cotas, IDs, anclas y descriptor
  registrados. No se toca un lote previamente admitido ante error en su
  última fila. A igualdad de digest se comprueban recibo/contexto antes
  de devolver DUPLICATE; mismo principal+lote, digest válido distinto:
  CONFLICT. Una alteración con recibo viejo se rechaza por hash antes.
- G03/#50/#56/#57: asset, ancla, descriptor de productor, reloj y
  observaciones originales quedan congelados. A 44.1→48 kHz los
  frames [882,1764) con ancla 441→1000 dan [1480,2440). El redondeo
  exacto usa empate hacia +∞; fuera de rango o colapso se conserva el
  diagnóstico, no se recorta ni añade duración. #47 define 960 PPQ y
  mapa por tramos. En un cambio de tempo solo se refresca la vista
  temporal; horas de audio no se mueven. No corregir rollover con una
  revisión que conserva el mismo ID de tempo pero cambia su contenido.
- G04: el SHA-256 liga el recibo sintético a los bytes exactos; duplicidad
  no sustituye validación. Las huellas de asset del ejemplo son
  descriptores de ficción fijados, no verificación de WAV, autenticación
  ni cadena de custodia real. El módulo declara NOT_ESTABLISHED para
  autenticidad. El contexto es autoridad local del shell, no una CA.
- #54 y #57: el shell usa geometría y clipping de ventana, no notas
  promovidas a Project Core. El módulo conserva pitch 0–127 y no añade
  notas a pistas vacías. Devuelve PREVIEW_ONLY o NO_PROJECTION,
  TICK_COLLAPSE / OUTSIDE_TEMPO_VIEW; conserva residuos y FIN.
- Vectores #51: P01–P12 reproducidos (incluyen pruebas de parser);
  O01/O02 pasan como orden de vista. O03 es salida MIDI y no se ejecuta;
  O04 no reaudita Project Core ni el DOM. V01–V06 cubren el equivalente
  sintético aplicable: V03 solo verifica el descriptor de un asset
  ficticio; V05 rechaza revisión previa y no implementa overlays. V07
  (recibo de emulador) queda fuera. Los controles #57 se contrastan con
  tres filas sintéticas y casos de borde; no se ejecuta otra suite vieja.

## Coherencia con MUSIC ANALIZER

El [contrato candidato #48](https://github.com/josxtm/SEQTIK-ANDROID/pull/48)
separa tempo estimado de reloj del proyecto y admite null. El
[resultado científico 312](https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/cc3651e6e1e1b148cf19b5b3789dc044ac90a8e5/fm1-music-analizer/docs/phase17f-dotjav/RESULT-312-DOTJAV.md)
mantiene confidence:null/BLOCKED_FOR_SELECTION y no inventa notas. V0.3
preserva ese significado y rechaza el literal productor music-analyzer:
no se inspeccionó ni admitió una exportación real, no se acordó un formato
con el equipo productor ni se cambió su código. Para TS-05 real faltan
identidad autorizada, custodia, bytes/header de WAV, verificación de
alineación sin drift, licencias y gate de Dirección.

## Reproducción

Desde raíz, Node 24, sin npm instalados:

    node --check track-studio/ingress.mjs
    node --test track-studio/tests/ingress.test.mjs
    sha256sum -c docs/track-studio/ts-dj-003/SHA256SUMS

El README y las pruebas no describen Android, hardware ni integración del
shell como validados. Para V03-03, el shell debe conservar la vista tras
lote inválido y evitar solapes asíncronos. Para V03-04, debe invalidar la
vista por tempo sin mover muestras ni promover null. V03-05, V03-06 y
V03-07 deben comprobarse en el HTML exacto de CODEXJAV y sin red; no se
infieren del PASS del módulo.
