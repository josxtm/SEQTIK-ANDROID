# SQ-TS-MA-PILOT-002 · Informe de implementación

18/12/2026 · CODEXJAV · [Contrato](README.md) · [Registro sanitizado](run.txt) · [Huellas de entradas generadas y tamaño en bytes](fixtures.sha256)

## Corrección de A05 · RP03 sintético

[RP-COORD-005](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7846515748) · [RP-COORD-007](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7854368883) · [Manifiesto](SHA256SUMS)

Base #60 `2ec1faa4304458cd49dcf8477e8423fb0ce9697d`. En el HEAD anterior `db036c25fa1c3c155525f530e5e704bd5764481d` reproduje el rechazo de los cuatro inicios con cero negativo y la admisión de duración cero. El [dictamen de DOTJAV](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7845697382) identifica ambos defectos. La corrección y las pruebas están en `aa0fbf8835ccb43bb63874f8af5ecd9d1c4d496e`. Solo cambian `clock.mjs` y `adapter.test.mjs` en ese commit. El siguiente actualiza exclusivamente documentación, registro y manifiesto.

**A01–A10 PASS de implementación** en dos procesos limpios de Node 24.22.3 en Linux, 10/10 en cada uno, sin omisiones. SHA-256 del estado mixto idéntico en ambos, `191f7d96c3174bb48b9afa49e7b6e91c379107b86d78f921fae5eeac08620bcf`. Se cotejaron tamaños y SHA-256 de las diez entradas sintéticas de los cinco escenarios, 10/10 sin cambios. Dictamen independiente de RP03 pendiente.

A05 usa bytes JSON con lexemas explícitos y recibos recalculados. Admite `-0`, `-0.0`, `-0e-07` y `-0.000000000000000000e+18` al inicio, conserva el lexema y rechaza el cero final. Comprueba duración nula, `0.111`, `1e-18` y `1.2300e+01` sin desplazar el fin. Rechaza duración ausente, cero con o sin signo, valores negativos, cadenas, exponente malformado, `1e-19` y excesos de cifras. Para cada rechazo se comprueba la identidad del estado anterior no vacío, tanto en el resultado como en el adaptador. El límite periódico de 441001/44100 s mantiene el rechazo de `10.000022675737` y admite `10.000022675736` con `exactEnd=false`.

HTML corregido de 35 531 bytes, SHA-256 `5fb9cc99e6a3e5d4b9cfcd389098ed57f74373446433f462457fa13790b26b47`. Regresión propia en memoria con Playwright 1.62.1 y Chromium gestionado 156.0.8078.79. La aprobación de RP04 queda separada de la validación lógica.

| Caso | Resultado de implementación | Evidencia |
|---|---|---|
| A01 | PASS | Dos huellas, identidad original, conteos y estado congelado |
| A02 | PASS | UTF-8, claves escapadas y repetidas, prototipos, campos, números y cotas |
| A03 | PASS | Caducidad, cruce de recibos, identidad, geometría, origen, clase y referencias |
| A04 | PASS | Duplicado, renovación, conflicto de contexto, bytes y revisión, integridad previa |
| A05 | PASS | D01 y D02.1, ceros con signo, duración positiva o null, FIN exacto y periódico, colapso y rechazo atómico |
| A06 | PASS | Anclas con fase distinta, redondeo firmado y en dos etapas, deriva y fuera de rango |
| A07 | PASS | Mapa 141/138.5/173.125, empates, continuidad y residuos, colapso y fin de mapa |
| A08 | PASS | Mismo índice en clases distintas, cuarentena malformada, sin deduplicación por tiempo |
| A09 | PASS | Mutación del llamante, cambio A→B→A y segunda solicitud resuelta antes que la primera |
| A10 | PASS | 10/10 en dos procesos limpios, misma huella y dos duplicados conservan referencia |
| V01 | PASS en memoria | Entrada separada con proyecto, revisión, escenario y tempo |
| V02 | PASS en memoria | Filtros, nulos y motivo de cuarentena |
| V03 | PASS en memoria | Inicio, fin detectado, frames, muestras, ticks, residuos y bloqueos sin localización |
| V04 | PASS en memoria | Tempo alternativo mantiene regla, cursor y valores de origen |
| V05 | PASS en memoria | Vacío, uno, mixto, FIN, 8192 IDs en orden comprobados en 164 páginas |
| V06 | PASS en memoria | Zoom, desplazamiento, extremos, foco y teclado en 1024×768 y 1440×900 |
| V07 | PARCIAL | PASS offline en memoria en ambos tamaños, CSP por hash, cambio durante digest, rechazo, duplicado, recarga, 0 solicitudes adicionales y 0 errores vigilados. file:// NOT_RUN en este cambio por bloqueo administrativo previo |
| V08 | NOT_RUN / BLOCKED_HOST | Sin repetición de #60. Pendiente ejecución independiente con originales sintéticos en un host autorizado compatible |

## Límites, historial y custodia

El [registro anterior](https://github.com/josxtm/SEQTIK-ANDROID/blob/db036c25fa1c3c155525f530e5e704bd5764481d/track-studio/rp/run.txt) conserva las regresiones de #60 y el bloqueo de navegación local `ERR_BLOCKED_BY_ADMINISTRATOR`. Esos resultados corresponden al SHA anterior. No se repitió la navegación directa ni se cambiaron políticas. La ejecución independiente de V01–V08 sigue pendiente. La [guía](README.md) permite reproducir las comprobaciones del nuevo adaptador y del HTML. Desde track-studio/ comprobar `sha256sum -c rp/SHA256SUMS`.

Custodia de nuevos artefactos PENDING_ARCHIVE. Solo datos sintéticos, sin regeneración de originales, acceso a archivos musicales reales, inferencia, hardware, emuladores, audio, MIDI, Android, cambios de permisos, CI, despliegue o fusión. RP05 REAL_IMPORT_BLOCKED_CONDITIONS.
