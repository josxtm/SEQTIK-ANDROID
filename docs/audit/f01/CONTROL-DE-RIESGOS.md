# Control de riesgos F01 — DOTJOS
09/12/2026 UTC. [PR #6](https://github.com/josxtm/SEQTIK-ANDROID/pull/6), candidata a1a034d5acbd435fb2a54a07bf0a8d969ea8462c.
| Riesgo | Estado | Acción / responsable |
|---|---|---|
| Pérdida del original o APK | Mitigado parcialmente | Cinco copias duales verificadas; completar índice y evidencia API31/35 (C). |
| Note Off retenido al reseleccionar canal | Cerrado en revisión B y regresión JVM | Mantener tests; verificar instrumento real (H). |
| Resultados BLE antiguos | Cerrado en revisión B | Mantener generación/catálogo; comprobar BLE real (H). |
| Pérdida física de transporte y muerte abrupta | Abierto | PANIC informa incertidumbre, comprobar receptor y recuperación; no enviar comandos no autorizados (H). |
| Latencia/jitter, compatibilidad tablet | Abierto | Inventario y mediciones reales, no extrapolar desde emulador (H/D). |
| Firma debug | Limitación deliberada | No release comercial; no exponer claves. |
| Licencia y visibilidad | Pendiente decisión | API confirma público; GPLv3 en main; no cambiar permisos. Revisar aprobación definitiva, activos/terceros y obligaciones antes de release (D/H). |
| Icono | Bytes exactos en APK | Ver máscara y legibilidad física (H). |
| Solapamiento | Mitigación | SYNC, verificar estado previo; :00/:15/:30/:47/:50 Madrid no garantiza ausencia de simultaneidad. No duplicados ni cambios de ramas ajenas. |
| Desviación de alcance | Control | F01 única activa; no activar F02-A ni fusionar PR. Preparación documental independiente según plan. |
Límites: no prueba física, no aprobación comercial, no cambio de permisos, no código de aplicación. Rollback documental por revert de commits propios sólo previa autorización; conservar originales y evidencias históricas.
