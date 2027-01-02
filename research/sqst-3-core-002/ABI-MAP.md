# ABI experimental Felucca context ABI 1
La biblioteca ARM64 tiene 13 entradas públicas C2_1 exclusivamente control-only. Las 3 entradas adicionales del banco host (sentinel FX, RNG step, fault injection) no existen en ARM64; probe_* no se exporta. Sin entrada render. ID de contexto opaco de 64 bits, 7 bits slot+1 y serial monotónico; cliente no debe decodificar ni persistirlo. Owner TLS token único, arena explícita heap inicializada fuera de PLAY; TLS active es solo enlace prestado por llamada, no almacena DSP. Acceso ajeno STALE/OWNER, fallo init/reset invalida, 65ª reserva rechazada. La vida del hilo dueño exige cierre explícito de todos sus handles antes de salir; no se autoriza recuperación forzada por hilo ajeno. Diagnóstico inspect recorre la arena completa y es exclusivamente fuera de ruta crítica.
| JNI stock (15 verificadas CORE001) | Correspondencia propuesta/actual en experimental |
|---|---|
| boot() | create + init control-only, original ns_boot y fixture que asienta solo splash; futura reproducción requiere init original sin fixture |
| select(part,engine,preset) | config por contexto; selección de distinto motor deja NOT_READY hasta frontera DSP real, que no se ejecuta en CORE002 |
| ready(part) | ready(handle,part), mismo guard |
| setE(part,index,value) | param(handle,part,index,value), mismas guardas y rangos |
| noteOn(part,n,v) | note_on, propietario por contexto |
| noteOff(part,n) | note_off, mismo guard |
| render0(buffer,n) | NO EXPORTADO; siguiente etapa con buffer preasignado y reloj original, solo tablet |
| release() | release(handle), solo gates de esa instancia, cola original no evaluada |
| close() | close(handle), terminal; reset genera nueva identidad, no restaurar handle obsoleto |
| voices() | inspect.voices, conteo stock de activos, no polifonía medida |
| parameter(part,idx) | futura descripción/readback tipo original, no implementación JNI nueva |
| control(part,slot,v) | futuro wrapper de field() de controls.c (ADSR/FX) con binding, no inventar campos |
| liveControl(part,index,v) | futuro wrapper original en fronteras bloque, no implementación RT aún |
| mixPart(part,vol,pan,mute) | futuro wrapper original de level/PAN, mezcla común, preservar refcount |
| partPeak(part) | futuro wrapper pre-pan/bus original en owner; no medición audio ahora |

API C2 no se conecta a Output, JNI ni producto. Al implementar render, debe preservar una ruta stock P0, secuencia de comandos, Score v2/TIK960, timestamps, FxRack, sampler, FMX y master; parámetros no soportados rechazar explícitamente. Fallo físico parcial no se revierte con estado musical inventado: STOP/Panic, liberar todas las rutas de la sesión, invalidar epoch, conservar proyectos. No realizar dispatch real hasta que cada contexto esté preparado y todos los recursos del acorde estén reservados.
