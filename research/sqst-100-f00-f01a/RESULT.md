# SQST-100-F00-F01A — Dictamen de consolidación y preparación
**GO documental / preparación F01A. NO GO implementación funcional F01, APK ni cierre 1.0.** Base R7 fijada, rama de investigación nueva, ningún archivo de producto modificado.

## A — Auditoría diferencial
- SYNC #5 leído: 437 comentarios al momento de consulta; último relevante Dirección [8148976204](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8148976204), evidencia exacta R7 [8137477702](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8137477702). No confirmación explícita de dueño para aceptación física R7 localizada; no inferirla de R2/R5/R6.
- HEAD de research/sqst-gui-007 coincide 2789b3b4cc5640c642d416082ce8f88ab63bbb9c. Árbol no truncado 943 entradas. 102/102 manifiesto R7 nuevos SHA256 y Git blob SHA1 recalculados desde bytes remotos; 23/23 extra de arquitectura/informes cotejados con tree Git SHA1. [Registro](r7-blob-verification.log). 8 APK, todas CRC sin errores y hashes de manifiesto PASS. R7 1.391.300 bytes SHA b05b239c9266302db8838d4569039b68a216e2a74085c9e3d1445c78730acfd7, DSP 09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469 igual a R3–R6. Firma v3 y alineación 16 KiB declaradas en registro R7 autenticado por hash; no apksigner actual, no re-firma. 34/34 final histórico (53,923 s, 17 nuevas+17 G43–48); 56 capturas auténticas virtuales (53 R7,3 R6 diagnóstico); archivos de evidencia incluidos en manifest. 66 regresiones anteriores acreditadas R6 no repetidas ni sumadas. Matriz [G01–G54](G01-G54.md). No acceso a proyectos reales.
- R7 defecto G49: R6 arrastre notewise alargó 240/360 a 720/840, R7 mueve tick960/1380 ->1440/1860 y pitch60/64 ->62/66, conserva duración y velocity70/90. Evidencia histórica relectura, no nueva ejecución de UI.

## B — Protección y firma
[PROJECT-PROTECTION.md](PROJECT-PROTECTION.md): estrategia diferenciada de firma QA persistente, importación/exportación/migración/recuperación local, autosave. Clave R7 efímera eliminada; no recuperación ilícita, no se ha creado una nueva clave. No afirmar update cross-cert. No hay exportación de .seq entre sandboxes en R7; copia independiente/restauración de proyectos y muestras locales todavía no acreditada. Requisito crítico previo a implementación F01. No desinstalar nada ni mover datos del propietario.

## C — Expediente DOCK F08
Recuperación real privada desde Drive, no metadatos solos: 71.263 bytes, SHA256 9e2c5615b2a82a32b7aad7fa8173a201963300cf74c78891f24924cb7f5c3294, CRC19/19, manifiesto18/18. Histórico 22/22 control y 13/13 armonía según directiva; no se repiten ni se declaran de esta campaña. Archivo incluye Ledger/Clock/Admission, contrato runtime/PLAY y patch, catálogo 52 filas (39 PASS_SMOKE_VIRTUAL, nueve FX, cuatro otros), licencias, harmony/progression y pruebas. Inventario y semánticas en [CORE-DESIGN.md](CORE-DESIGN.md). No binarios .dock ARM64 ni ejecución firmware; sin publicar paquete privado o multimedia. H06 continúa bloqueado, F06 aparcada. No se recuperó multimedia histórica innecesaria.

## D — Nueva comprobación imprescindible del core (sin audio)
6/6 expectativas reproducidas con clases exactas R7 y Plan guard stub; 2 controles correctos y 4 brechas de integración: OFF desconocido lanza, tokens se repiten entre sesiones, 33 gates provocan excepción tras dispatch parcial, y **colisión PCM de acorde con token compartido** produce release prematuro de una voz aún retenida (refs64=1, 2 voces release, sin sample ni render). F08: 5/5 expectativas (2 correctas, 3 brechas: owner único no admite acorde sin ID por pitch, timeout no-op, falta de límite de dueños). Las expectativas son diagnóstico, no 11 PASS funcionales. No se ha modificado ni reparado código R7/F08. [Logs](r7-core-probe.log), [F08 log](f08-core-probe.log), [reproducción](probe-r7.py), [F08](probe-f08.py), [casos de futura aceptación](CASES.json). Diseño con NoteId por pitch+epoch/source/route, owner único, refcount físico, cierre idempotente, admisión de grupos, clock exacto 40 ticks/pulse, fail-safe y persistencia en archivo aparte, sin sustituir el transporte.

## Puertas y siguiente bloque
| Puerta | Resultado |
|---|---|
| F00 integridad de binarios/fuentes y expediente | PASS |
| F00 matriz y arquitectura | GO documental |
| F00 firma persistente y migración acreditadas | BLOCKED clave R7 efímera / entorno firmante sin acreditar / transferencia local no implementada |
| F00 aceptación física R7 | NOT_EXECUTED / pendiente confirmación propietario |
| F01A planificación y pruebas diferenciales | GO |
| F01 funcional/1.0 | NO GO hasta aceptación R7, estrategia protección acreditada, bloqueos resueltos/documentados y autorización Dirección |
| H06/F06 | BLOCKED / PARKED |
Plan [Roadmap maestro 30 mejoras](ROADMAP-R1.md). Siguiente bloque propuesto SQST-100-F00B: recibir aceptación física del propietario sobre APK exacta, acordar custodia firmante estable y acreditar protección (sin desinstalación; si falta capacidad de exportar, intervención específica autorizada), ratificar gates. Solo después de Dirección iniciar F01B con ledger/clock y regresiones neutrales de CASES; más adelante Project Manager/autosave; una APK por hito, no ahora. Cero audio, hardware, cambios MAIN, fusiones, workflows, CODEXJOS, pagos ni cambios de permisos. No escalar polifonía.
