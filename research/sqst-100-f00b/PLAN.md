# F00B plan aprobado (derivado de PROJECT-PROTECTION.md)
Base documentación 4dfe7b26c7c747963b6769c411965ba0df7d376f, R7 2789b3b4cc5640c642d416082ce8f88ab63bbb9c. Consentimiento físico preliminar (propietario 28/12/2026); no equivalencia acústica. No cambiar core.
1. Test-first archivo Plan-v2 estricto, ZIP/manifest, referencias y límites, publicación local no-overwrite, recuperación con interrupción y sellado externo. Sin WAV creados; fixture neutro opaco con validador de prueba separado de Plan.wav real.
2. Añadir clases puras Java a ns-studio/src, adaptación mínima a menú existente con SAF estrictamente primary:Documents/SEQTIK-PROJECTS, confirmación sin sincronización, zip + recibo. Validar entradas antes de publicar; resolver la restauración por .seq nuevo y archivos por hash, .seq último como punto visible de commit. No confiar en rename SAF. Ningún acceso a sandbox ajeno.
3. Preparar firma permanente vía manifiesto candidato y verificador público de certificado, sin emitir APK ni llave.
4. Preparar harness P0 y diseño concreto en research/sqst-100-f00b/p0; no tocar Live/Output/Sampler/TransportCycle. F01B queda pendiente de Dirección.
5. Tests neutrales JVM y pruebas estáticas de adapter (compilar si hay API Android disponible), resultados y hashes, una commit aislada y SYNC #5.
