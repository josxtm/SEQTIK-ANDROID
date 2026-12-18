# SQ-TS-MA-PILOT-002 · Informe de implementación

18/12/2026 · CODEXJAV · [Contrato](README.md) · [Registro sanitizado](run.txt) · [Huellas de entradas generadas y tamaño en bytes](fixtures.sha256)

Base #60 `2ec1faa4304458cd49dcf8477e8423fb0ce9697d`. Código y pruebas ejecutados en `52debe4198396e061d2c8003d59eba3a632721c3`. El commit posterior solo añade informe, guía, salidas y manifiestos. Node 24.22.3, Playwright 1.62.1 y Chromium gestionado 156.0.8078.79 en Linux. Interfaz autónoma de 35 366 bytes, SHA-256 `ed46164c8701b75c94959d9f73352afc249b7081922a0e3a04b9d97677e90aa6`.

| Caso | Resultado de implementación | Evidencia |
|---|---|---|
| A01 | PASS | Dos huellas, identidad original, conteos y estado congelado |
| A02 | PASS | UTF-8, claves escapadas y repetidas, prototipos, campos, números y cotas |
| A03 | PASS | Caducidad, cruce de recibos, identidad, geometría, origen, clase y referencias |
| A04 | PASS | Duplicado, renovación, conflicto de contexto, bytes y revisión, integridad previa |
| A05 | PASS | 1e-07, -0, FIN exacto, FIN periódico por ambos lados, duración informativa y colapso |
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
| V07 | PARCIAL | PASS offline en memoria en ambos tamaños, CSP por hash, cambio durante digest, rechazo, duplicado, recarga, 0 solicitudes adicionales y 0 errores vigilados. file:// bloqueado antes de la aplicación en ambos tamaños |
| V08 | PARCIAL | Ingreso 42/42, CJ/V03 28/28, MA 10/10 en memoria. Runner original 6/7 etapas, MA directo bloqueado. Auditoría independiente de DOTJAV pendiente |

## Reproducción del control V08

Desde track-studio/, con los tres originales **sintéticos** ya autorizados, indicar MA_PILOT_DIR en el entorno privado. Usar un TMPDIR privado. Ejecutar `CHROMIUM=/usr/bin/chromium node verify-ma.mjs`. El runner de #60 copia los archivos a un espacio aislado. No se regeneran los originales ni se sobrescriben las capturas históricas. En este host finalizó con código 1 en MA_BROWSER por `ERR_BLOCKED_BY_ADMINISTRATOR` al navegar al documento local. Ninguna aserción de UI directa llegó a ejecutarse. En RP04 el runner directo devolvió 2 por la misma política.

Para comprobar MA en memoria, conservar la ruta absoluta de [ma-memory.mjs](ma-memory.mjs) y ejecutarlo con Node desde el subdirectorio track-studio del espacio temporal que imprimió el runner. Mantener Playwright resoluble y CHROMIUM definido. El adaptador de prueba cambia solo la URL y la entrega del documento, restringida a la navegación principal interceptada, y elimina su copia temporal al terminar. Mantiene los controles de integridad, los casos y las aserciones. No acredita file://. El HTML MA coincide con el aceptado, SHA-256 `8916050d369aaa3f5b55d109307f7cd0d093c4f906def8cf9f48b6dda291ea8d`. Se verificaron también navegación lógica 2472/2472, escenarios 20/20 y DOM 54/54. El control de versiones para esta rama es `git diff --exit-code 2ec1faa4304458cd49dcf8477e8423fb0ce9697d HEAD -- . ':(exclude)rp/**'` desde track-studio/. Comprobar `sha256sum -c rp/SHA256SUMS` desde ese directorio.

## Alcance y custodia

Paquete sintético de regresión recuperado en lectura privada de la cuenta designada, 11 465 bytes, SHA-256 `430d34e52fd59ecb92b64f4c667c67714c1c7e80266f6616f702553f0b69ab6d`. CRC y tres pines del productor verificados antes del uso. Repositorio limitado a código, casos sintéticos propios, informes y huellas. Sin originales, HTML de regresión, capturas ni localizadores privados. Custodia persistente de los nuevos artefactos PENDING_ARCHIVE, sin escritura en almacenes. No se atribuye cierre de réplica ni auditoría.

**Pendiente** ejecutar ambas rutas file:// en un host ya autorizado compatible y recibir la revisión de DOTJAV. Sin afirmación sobre dispositivos, otros navegadores o precisión musical. RP05 REAL_IMPORT_BLOCKED_CONDITIONS. No se realizó inferencia, reproducción, salida MIDI, acceso a archivos musicales reales, cambios de Android, CI, despliegue o fusión.
