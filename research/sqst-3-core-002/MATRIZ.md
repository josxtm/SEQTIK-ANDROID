# CORE-002 · matriz diferencial
| Bloque | Estado | Evidencia y límite |
|---|---|---|
| A estado explícito | PASS prototipo | 761 objetos inventariados, 368 por contexto incl.36 static local, 393 const calificadas, 7099 refs AST y 3 rebases. Auditoría LLVM 0 accesos runtime a templates host/ARM. |
| A algoritmos/stock | PRESERVADOS | Fuente preprocesada exacta + transformación de referencias; sin alterar algoritmos, constantes, orden, catálogo o .so stock. No equivalencia de render aún. |
| B ABI lifecycle | PASS control host | create/init/config/ready/E/on/off/release/reset/close, handles generacionales, owner ajeno, rollback inyectado host, 65ª reserva rechazada. No render API; no JNI producto. |
| B FX/RNG | PASS control host | fingerprint estado/control stock, RNG original, 3 rebases reales; sentinel FX A no toca B; no salida ni ejecución FX acústica. |
| C host 1/2/4/8/16 | PASS | 2542 aserciones; además 32/64 control-only, cuatro hilos simultáneos. Pruebas originales no repetidas. |
| C sanitizadores | ASan/UBSan PASS, LSan no disponible | Clang instrumentación + GCC runtime, 2542; LSan ptrace denegado, sin certificar ausencia de fuga; PSS normal tras cierre. |
| C Android ARM64 | PASS compilación/ELF | NDK r27c, AArch64 DYN, API31, 16KiB 4 LOAD, 13 exportaciones C2, no renderer ni hooks host. No ART/tablet. |
| D plan/ventanas | PASS control prototipo | 30 aserciones adapter CORE001, gate preflight 8/rack, generación, rechazo atómico. No ampliar Plan100k producto. |
| D FMX UP007 | PASS auditoría estática / cap pendiente | WASM exactos, init alcanza memory.grow, process/note/reset no por grafo directo, no motor ejecutado. Política cap antes de admitir, sin WAMR nuevo. |
| E puerta física | PREPARADA | Render adapter ulterior autorizado, 1 rack contra stock y escalado secuencial/parallel, protocolo T60, aborto y P0. |
| Producción | NO-GO | ARM64 ejecución y acústica no acreditadas; no APK ni cuotas nuevas. |
