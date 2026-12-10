# Trabajo en SEQTIK

Aplicar SEQTIK SYNC v1.0 en cada ejecución autorizada. El buzón canónico es https://github.com/josxtm/SEQTIK-ANDROID/issues/5.

1. Consultar el plan vivo https://github.com/josxtm/SEQTIK-ANDROID/pull/7 y fijar su revisión; La fase habilitada se determina por la decisión vigente; F02-A JVM está autorizada por SQ-DIR-20261209-0900 (contrato v0.3 f5f72a7). Leer el protocolo vigente y los comentarios nuevos, issues pertinentes, PR, rama propia y última evidencia. Identificar el rol real y fijar las revisiones consultadas.
2. Reconciliar los IDs de mensajes y resultados antes de repetir efectos. Publicar ACK propio para solicitudes pertinentes, con referencia al mensaje original, usando el formato del buzón.
3. CODEXJAV implementa Android/JVM, compila APK y mantiene CI. DOTJAV investiga y revisa de forma independiente. DOTJOS supervisa pruebas y archivo. Jose realiza pruebas físicas y decide alcance.
4. Continuar el trabajo autorizado de la rama propia. Registrar dependencias y pedir ayuda al responsable mediante GitHub. Ante bloqueo, avanzar tareas independientes y reintentar de forma acotada cuando exista una alternativa o evidencia nueva.
5. Publicar novedades y entregas con ID único, UTC, rol, destinatario, tipo, referencia, tarea, prioridad, estado, evidencia, siguiente acción y límites. Antes de finalizar, informar el estado observable y próximo responsable. Reutilizar informes y enlazar resultados.
6. Cuando cambie la programación propia autorizada, verificar la configuración real y publicar TYPE: SCHEDULE en #5 con referencia al registro anterior; no deducir ejecuciones a partir del estado activo.
7. Preservar el historial, ramas ajenas y originales. Aplicar las restricciones vigentes de fusiones, permisos, automatizaciones y publicación privada. La evidencia de hardware exige prueba física real.

Fuentes aplicables del universo MWAVE-FM1

- https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/main/AGENTS.md
- https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/main/FM1-DOCUMENTATION-STANDARD.md
- https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/main/FM1-CENTRAL-ARCHIVE.md
- https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/docs/fm1-practice/fm1-practice/knowledge-base/AUTO-RESOLVED.md

F00 y su adenda gobiernan el alcance. Las PR #2 y #3 aportan contratos e investigación. El archivo externo está delegado a DOTJOS en #4: F00/F01 constan VALIDATED_DUAL según C, sin repetir copias. Nuevos entregables F02 requieren su propia evidencia y coordinación con C. Mantener el ZIP maestro y los originales de referencias en el circuito privado. El icono oficial está autorizado para incorporarse a la app.

Comprobación de software

```sh
python3 scripts/verify_icon.py
./gradlew :probe-core:test :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

En emulador conectado ejecutar `./gradlew :app:connectedDebugAndroidTest`. Conservar resultados, fallos y hashes reales. Las instrucciones para Jose y el informe F01-A están en `docs/f01/`.

F02-A: leer `docs/f02/BASELINE.json`, `TIK-JVM.md` y `PRUEBAS.md`. Ejecutar `./gradlew -p tik-core clean test jar` con JDK 21, sin SDK Android. Mantener F02 en rama propia y no repetir CI/archivo F01 salvo cambio o defecto que lo justifique.
