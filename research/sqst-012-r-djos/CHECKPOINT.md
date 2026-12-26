# SQST-012-R — checkpoint recuperable

Estado: investigación, **no candidato APK ni validación ARM64**. Base SEQTIK `39e5641bf095c07fb33e56b24dc1d9394db43644` (PERF 011); stock `6aa022580b3f264b58ff60a73896436c0775c5e8`. Antes de intervenir solo se localizó el ACK de SQST-012 de CODEXJOS (SYNC #5 8092322707), no una entrega recuperable. Fuente stock de 39 archivos del paquete privado SQST-DJ-002-R1 original, verificado por SHA-256 `b208ec64ad3febef2e8d374d2a4f58452f7706fd16e8deff86346c463bf3233e`, CRC 69/69, manifiesto 68/68. No contiene firmware en esta entrega.

Prueba exploratoria neutral XIP x86-64: Rust/Cargo 1.100.1 recuperados con pines oficiales; intérprete exclusivo, offline. Parche `add-prefix.patch` reúne prefijos homogéneos AddRI, solo CPU0, sin JIT ni RWX, sin perfil ni límites de PC, y respetando presupuesto y tick. No se aplica a producto. `perf012-initial.rs` y `evidence-initial` conservan la primera pasada: 144/144 comparaciones de digest coinciden (registro, PC, flags, ciclos e instrucciones, sin verificar la RAM directamente en esta primera pasada). Velocidad mediana tras primer pase: ALU8 2.52×, ALU31 7.84×, RAM 0.94×, GPIO 0.92×. **No equivale a 7× general ni a audio en tiempo real**. La segunda pasada amplía digest de RAM y estado; resultados se publicarán después.

No se modifica H16, PERF011, JIT, F04, firmware ni APK. No se usa hardware ni Codex.
