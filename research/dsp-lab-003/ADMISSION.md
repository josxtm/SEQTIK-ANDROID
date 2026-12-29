# Admisión ART y prevención de colisiones

**Estado actual HOLD.** Diseño para una ejecución posterior autorizada por el propietario. No hay cargador, componente Android registrado ni ruta al mezclador en este trabajo.

## A0 · Identidad y aislamiento antes de cargar

1. Usar una tablet autorizada, proceso de laboratorio recién creado, 64 bits, ABI arm64-v8a, Android API ≥24. Registrar versión, modelo sin identificador personal, tamaño de página, PID local, nombre de proceso, class loader y único hilo propietario. Exigir que exista un host privado de prueba autorizado. Si falta, parar. No modificar la aplicación ni instalar nada como parte de este expediente.
2. Verificar en destino el archivo privado inmutable contra el [ELF F04](../dsp-lab-002/evidence/elf.txt) y el commit 1317d83dc04f1ae672bdf3b1d731105c10522fd6. SHA-256 obligatorio `c7cc31260000b1f2d22176bae0b61c01c22eff127c8d6e1a3cd9cab1b465d786`, SONAME libns_bass303.so, LOAD 16 KiB, libc/libdl, RELRO/NOW/NX. Rechazar rutas externas, reemplazables, enlaces y cualquier discrepancia. Usar la clase NativeSynth idéntica a [F04](../dsp-lab-002/src/NativeSynth.java), sin renombrado, ofuscación ni inicializador.
3. Verificar origen y lista de bibliotecas del proceso y del cargador antes de cargar. No admitir Felucca, otros proveedores, precargas JNI, duplicados ni mapas desconocidos. Si no puede demostrarse la exclusividad, detener. Un nombre de archivo distinto o un segundo class loader no resuelve el riesgo. Registrar ausencia de salida de audio. Reservar un único propietario. En una sesión futura, el host autorizado cargaría solo el artefacto validado mediante el cargador estándar de Android, comprobando de nuevo la ruta mapeada y el origen. Nunca intentar otra biblioteca después de un error de enlace.
4. Capturar únicamente resultados técnicos. Si hay SecurityException, UnsatisfiedLinkError, fallo de enlace, excepción JNI, señal, timeout o cambio de propietario, cerrar el proceso y marcar FAIL. Separar ausencia de autorización o de datos (HOLD) de fallo observado (FAIL).

## A1 · Solo controles

Desde el hilo propietario, tras A0, el host llamaría una vez a [ArtControls.runOnceAfterAdmission](art/ArtControls.java). La clase no carga bibliotecas, no llama a render0 y no crea salida. Verificar **299 comprobaciones** por proceso, calculadas como 7 iniciales + 4 × (3 de selección + 60 de parámetros + 8 de notas/errores) + 1 release + 4 off + 1 cierre + 2 terminales. Guardar índice, retorno esperado/obtenido y excepción en el primer fallo. Un cierre fallido obliga igualmente a terminar el proceso.

Repetir en tres procesos fríos independientes y dejar tres actas. En cada uno, comprobar el retorno de los ocho métodos de control, ausencia de errores JNI y de carga cruzada. Usar CheckJNI si ya está disponible y anotarlo. El noveno método, render0, sigue sin probarse en ART. Los códigos de retorno no observan internamente la envolvente, el timbre ni la transición de pitch. Una futura aceptación A1 solo acredita controles. No reutilizar el singleton tras close. Abrir la fase musical en otro proceso solo tras autorización independiente.

## Registro propuesto

[providers.json](providers.json) reserva identificadores y prefijos. [plan.py](plan.py) modela una concesión exclusiva sin llamadas al sistema. La clave lógica de un sonido sería (proveedor estable, revisión de esquema, motor local, programa local). El ID 303 no reserva un índice de Felucca. Conservar los IDs y proyectos existentes de Felucca. Rechazar versiones desconocidas sin seleccionar otro motor por defecto. Los nombres de proveedores previstos no son nombres de biblioteca cargables.

| Riesgo | Regla de diseño |
|---|---|
| F04 y Felucca exponen los mismos nueve Java_org_mwave_seqtik_nativeprobe_NativeSynth_* | Mientras sean legacy, solo uno por proceso nuevo. En F05 aislar BASS303 del proceso que usa Felucca. |
| Dos conjuntos ns_* y estado singleton | A futuro una sola biblioteca puente con una clase ProviderBridge y un único JNI_OnLoad que hace RegisterNatives. Compilar núcleos como C privado, sin native_jni.c individuales. Ocultar símbolos con visibilidad hidden y lista de exportación solo JNI_OnLoad. Renombrar también los ns_* en origen con los prefijos reservados para evitar conflictos durante el enlace. |
| Estado o callbacks cruzados | Tabla inmutable de operaciones C versionada con tamaño de estructura, schema, rate, bloque máximo, partes, parámetros, init/select/ready/set/note/render/release/close y contexto explícito. Ningún puntero crudo en Java. Handle (slot, generación), validación de hilo, generación e identidad antes de cada operación. Eliminar punteros globales de los proveedores adaptados. |
| Cambio durante nota, cola o callback | Un Output.owner y un proveedor activo por sesión. Estado libre → reservado → listo → drenando → cerrado. Bloquear eventos nuevos durante drenaje, esperar fin de colas y callbacks, invalidar generación antes de liberar. Ante fallo, silenciar la ruta futura y cerrar, sin conmutación automática. Para legacy siempre finalizar proceso. |

Antes de una integración futura exigir comprobación de mapa de enlace, ausencia de JNI duplicado, reflexión de firmas, pruebas de token obsoleto, doble cierre, selección con voces activas, sesión cruzada y fallo parcial. La simulación actual usa un token opaco por reserva y cierre terminal. No demuestra un puente implementado ni sustituye la inspección de mapas en tablet.
