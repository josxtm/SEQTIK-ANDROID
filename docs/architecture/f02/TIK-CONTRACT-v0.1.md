# SEQTIK — F02 · Contrato preliminar del motor TIK
Rev. 0.3 | 2026-12-09 | Dirección técnica | CONGELADO PARA IMPLEMENTACIÓN JVM
Fuente normativa: SEQTIK-F00-v1.0.zip, 01-ESPECIFICACION-MAESTRA.md §§3–5 y 02-PLAN-MAESTRO-Y-PRUEBAS.md. No sustituye F00. F01 ACCEPTED_SOFTWARE / WAITING_PHYSICAL; este documento no cierra F01. No incluye código de aplicación, firmware ni recursos originales.
 
## 1. Alcance y dependencias
F02: núcleo JVM puro, reloj inyectado, cálculo temporal, scheduler determinista y transporte musical; sin dependencia de Compose, Android MIDI, Bluetooth ni USB. F03 integra el router y dispositivos; F04 editor; F05 cabezales y transformaciones completas; F06 SMART. El motor deberá admitir N cabezales sin fijar 4 u 8 en estructuras internas. Los casos con varios cabezales son vectores de contrato, no una declaración de implementación F05.
 
## 2. Contratos lógicos propuestos (nombres orientativos)
- Clock.nowNs(): Long, monotónico; FakeClock controlable y sin sleeps en tests.
- Project/Phrase/Note/Head/Route: modelo F00, PPQN=960; frases y eventos identificados con IDs estables. Nota [startTick,endTick), start>=0, duration>0, end<=lengthTicks, pitch 0..127, velocity 1..127. Rechazar entrada inválida de forma atómica; transposición fuera de rango omite nota y diagnostica. Para Alpha no aceptar notas que crucen fin de frase.
- Rate(p,q): enteros positivos reducidos por MCD; soportar 1/4, 1/2, 1, 2, 4, 2/3, 3/2. Posición temporal exacta racional; evitar acumulaciones de redondeos y comprobar overflow. BPM positivo, validado; rango comercial no decidido aquí.
- TransportCommand: Play, Pause, Stop, SetTempo; comandos serializados, identificados, con instante efectivo y resultado. Mute/Solo/route se incorporan según fase.
- PlannedEvent: absoluteNs, logicalTick (racional), routeId, channel 1..16, pitch, velocity, kind, ownerId, generationId, sequence. Convertir canal a 0..15 solo en el adaptador MIDI. RouteId lógico, no Android device ID.
- EventSink: entrega confirmada o fallo; la confirmación no acredita recepción física. Diagnóstico de estado incierto cuando un envío no tiene resultado fiable.
- TransportSnapshot: estado, tempo, posición, generación, cabezales y contadores; solo lectura, no determina el reloj. UI puede consumir a su ritmo.
- Scheduler: cola ordenada, ventana anticipada y parámetros inyectables. El hilo UI no genera notas. No entregar eventos futuros al adaptador por defecto hasta validar cancelación/latencia F03; separar planificación de despacho.
 
## 3. Semántica temporal
Tiempo musical global g(t) = g0 + (t-t0)*BPM*960/(60*10^9). Cambiar tempo reancla en el valor racional exacto en el instante de cambio. Para una cabeza, avance de recorrido u = phase + g*p/q; al cambiar rate, conservar posición anclando u y g. No usar reloj de pared, timers gráficos ni sumar periodos redondeados. Convertir cada evento absoluto a ns mediante floor al final (error matemático menor que 1 ns, sin garantía de despacho real). Usar representación racional exacta o equivalente comprobada, incluyendo límites y desbordamientos.
 
Para frase L ticks y nota fuente [s,e):
- FWD: intervalo de recorrido [s,e) repetido cada L.
- REV: [L-e,L-s) repetido cada L.
- PING: periodo 2L; [s,e) en ida y [2L-e,2L-s) en vuelta. Fusionar intervalos contiguos del mismo owner en extremo (incluido wrap circular) para no duplicar ataque; no fusionar notas distintas aunque compartan pitch.
- phase es desplazamiento sobre el recorrido de la dirección, no sobre coordenada gráfica de pitch. Normalizar al periodo. Al iniciar/reanudar dentro de una nota activa, sintetizar On en el instante inicial y programar Off en frontera; si exactamente en Off, no sintetizar On de esa nota.
- Gate variable, swing, probabilidad y ratchet no son requisitos del núcleo F02. El gate unitario conserva la duración; el contrato se ampliará en F05/F09.
 
## 4. Transporte y seguridad
STOP: serializar comando, incrementar generación, cancelar cola propia, liberar notas conocidas a través del router disponible y restablecer posición inicial; no confiar en mensajes futuros ya enviados. PLAY desde STOP inicia fase reproducible. PAUSE conserva posición exacta y silencia; PLAY desde PAUSE reanuda con On de notas vigentes. Repetir STOP/PAUSE es idempotente. SetTempo conserva fase y notas activas, invalida futuro y recalcula sus Off sin duplicar On. Comandos simultáneos se ordenan por secuencia de aceptación; el procesamiento de eventos con igual instante usa un orden estable. Si dos eventos se cuantizan al mismo ns, ordenar por tiempo racional; para frontera lógica idéntica Off antes de On, después ID estable y secuencia.
 
El núcleo emite intenciones con ownership; F03/F05 implementan arbitraje por destino/puerto/canal/pitch. On del primer propietario emite ataque físico; On superpuesto añade propietario sin retrigger por defecto; Off de propietario no final no emite Off físico; Off final sí. Una frontera exacta Off/On sin otros dueños sí permite reataque. PANIC limpia notas conocidas por ruta y usa CC123/CC120 según política documentada de router, con aviso de canal compartido. Un destino desconectado no puede recibir Off: marcar incierto, descartar su cola y exigir limpieza segura al reconectar antes de reproducir. No alterar otros destinos. No emitir SysEx de fabricante por defecto.
 
Ante retraso no reproducir ráfaga de ataques históricos: reconciliar con la posición actual, mantener/liberar propietarios vigentes y registrar omisiones. Limitar tamaño/ventana de cola; fallos explícitos, no pérdida silenciosa. Política de umbral de retraso pendiente de revisión y mediciones. La evidencia de latencia física se registra en F03/F10; no inferirla de tests JVM.
 
## 5. Vectores golden de referencia (sin Android)
Convención: eventos relativos al origen 0, fase 0 salvo indicación, gate=1, canal lógico 1. Para las pruebas temporales, los valores se calculan directamente con aritmética entera exacta y floor. No son resultados de tests del motor.
 
T01a: 240 ticks a BPM 60/120/180 = 250000000 / 125000000 / 83333333 ns. A BPM 180, eventos 240,480,720 ticks = 83333333,166666666,250000000 ns. Tras 21600 pasos de 240 ticks (30 min), 1800000000000 ns exactos.
T01b: BPM 120, frase 4 compases L=15360; duración de paso 240 ticks y periodo FWD:
- 1/4: 500000000 ns; ciclo 4 compases 32000000000 ns
- 1/2: 250000000 ns; ciclo 4 compases 16000000000 ns
- 1/1: 125000000 ns; ciclo 4 compases 8000000000 ns
- 2/1: 62500000 ns; ciclo 4 compases 4000000000 ns
- 4/1: 31250000 ns; ciclo 4 compases 2000000000 ns
- 2/3: 187500000 ns; ciclo 4 compases 12000000000 ns
- 3/2: 83333333 ns; ciclo 4 compases 5333333333 ns
T01c: 120 BPM desde 0 hasta 500000000 ns -> 960 ticks; cambio a 60 BPM, a 1500000000 ns -> 1920 ticks. Sin reinicio de fase.
T02a: L=960, nota [120,360); FWD On120 Off360; REV On600 Off840; PING On120 Off360 On1560 Off1800 (periodo 1920). BPM120, FWD On 62500000 ns, Off 187500000 ns. REV On312500000 ns, Off437500000 ns.
T02b: L=960, nota [720,960), PING fusiona [720,1200): un On720, un Off1200; no nuevo ataque en 960. Nota [0,240) PING fusiona [1680,2160) en frontera circular; al iniciar u=0, On sintético y Off240.
T02c: fase 240, FWD nota [120,360): On sintético a t=0 y Off tras 120 ticks. En fase 360 no On inicial de esa nota.
T03: pitch 127 + transpose 1 y pitch 0 - transpose 1 -> omisión con diagnóstico; pitch 128 de entrada -> rechazo; velocity 0 de entrada -> rechazo en modelo musical (el adaptador interpreta Note On velocity 0 recibido como Off).
T04 (contrato router): mismo route/channel/pitch: A[0,480), B[240,720) -> On0, Off720; C y D pueden repetir patrón sin Off intermedio. Dos notas distintas [0,240),[240,480) sin otros dueños -> On0, Off240, On240, Off480. Verificar que cambiar puerto o canal cambia la clave de ownership.
T05 (contrato SMART MONO posterior): A On60, B On64, B Off, A Off -> On60, Off60, On64, Off64, On60, Off60; recuperar A solo si sigue activa; prioridad última nota, desempate estable. Política provisional a validar con TD-3-MO.
T06a: On activo, futuros eventos generación G; STOP -> G+1, Off conocido, cola antigua descartada, posición 0. PLAY nuevo no despacha eventos de G. STOP repetido no añade ataques.
T06b: PAUSE en tick240 con nota [120,480) -> Off; resume en tick240 -> On inmediato, Off en tick480. SetTempo a mitad de nota no provoca On extra y recalcula su Off.
T06c (integración router): cambio de ruta/mute/solo elimina ownership anterior; cambios musicales se aplican en frontera definida; desconectar A no altera B. Probar resultados por ruta.
 
## 6. Puerta de aceptación F02
- Tests JVM con FakeClock y EventSink de memoria, sin hardware ni sleeps.
- Vectores golden, casos límite, pruebas de propiedades sobre tiempos monotónicos y ausencia de deriva; cuantificar duplicados, omisiones, overflow y eventos obsoletos.
- T01–T03 y T06 núcleo; T04/T05/T06c se conservan como contratos de integración, no PASS hasta implementación de router/SMART. Documentar cobertura y exclusiones.
- Pruebas independientes de Android; CI reproducible, SHA commit y resultados reales. No declarar F01/F03 físicos superados.
 
## 7. Consolidación de fronteras (normativa para revisión v0.2)
Prevalece esta sección ante ambigüedad de §§3–4. Referencias: revisión B 7542217762, auditoría C 7542917965 y decisión D 7541917814.
- Procesar comandos aceptados en un instante antes de despachar eventos musicales coincidentes, por secuencia de aceptación. STOP/PAUSE liberan una vez cada identidad activa y suprimen nuevos On de la frontera; repetirlos no añade liberaciones. SetTempo en PLAY conserva posición y consume la frontera exactamente una vez, con Off antes de On para igual tick. No duplicar eventos ya consumidos.
- En PAUSE el tick queda congelado; SetTempo solo modifica tempo de reanudación. PLAY emite un único On total por identidad vigente en intervalo semiabierto, incluso en inicio exacto; ninguno en fin exacto.
- PING [0,L) mantiene la misma identidad activa a través de giros y wraps hasta STOP/PAUSE; dos IDs distintos del mismo pitch no se fusionan.
- T06d: A[120,240), B[240,480), mismo pitch, 120 BPM. En tick240 (125000000 ns), STOP/PAUSE: solo Off A, ningún On B; repetir comando no añade Off. Variante SetTempo 120→60: Off A y On B una vez, Off B a 375000000 ns absolutos.
- T06e: nota [120,480), PAUSE tick240, SetTempo 60; esperar 1 o 10 s virtuales conserva tick240; PLAY: un On inmediato, Off 250000000 ns después. Inicio exacto: un On total; fin exacto: ninguno.
- T02d: L=960, PING [0,960), rate1, BPM120: On inicial, ningún Off/On en 500000000,1000000000,1500000000 ns; STOP libera una vez. Control de IDs distintos contiguos del mismo pitch: intenciones separadas.
- F02 admite intenciones por identidad/generación, no acredita arbitraje físico. T04/T05/T06c excluidos de aceptación ejecutable. BPM comercial, capacidad/ventana de cola y umbral de retraso productivo quedan explícitamente fuera de congelación hasta propuesta A y revisión B/C; exigir validación positiva, rechazo explícito de overflow sin wrap, límites configurables y fallo diagnosticado sin pérdida silenciosa. No atribuir PASS a políticas aún sin expectativa congelada.
- CI JVM reproducible con FakeClock y EventSink, sin sleeps; verificar identidad/generación, fronteras y exclusiones. Los valores nuevos son expectativas aritméticas, no resultados del motor. Implementación pendiente de revisión de esta revisión por A/B/C y autorización D.

## 8. Decisiones y revisión histórica
Propuestas añadidas por dirección: redondeo floor absoluto, phase en recorrido, fusión de intervalos de mismo owner en ping-pong, ausencia de retrigger por defecto, pausa con reataque de vigentes, despacho futuro desactivado inicialmente, reconciliación ante retraso. Revisar con CODEXJAV y DOTJAV antes de consolidar; DOTJOS audita la puerta. F01 no se modifica. Los tests golden aritméticos han sido comprobados por dirección (8 comparaciones exactas); el motor aún no se ha ejecutado. Pendientes: rangos BPM, ventana/umbral del scheduler, política definitiva de reconexión y medición hardware.

## 9. Congelación v0.3 — núcleo JVM experimental (SQ-DIR-20261209-0900)
Normativa sobre §§2–8 para F02-A. Revisiones A 7543925094, B 7543524200, C 7544221460. Dirección ratifica configuración inyectable de banco: BPM 1–1000 inclusive, máximo tres decimales exactos; ventana 100000000 ns; 4096 eventos pendientes; 1024 propietarios activos; aviso si retraso >20000000 ns. No rango comercial ni garantía de rendimiento. Validar configuración y entradas atómicamente, acotar complejidad numérica, racionales exactos y conversión Long comprobada. No entrega futura al sink.
- Fecha debida = floor(t absoluto racional) <= nowNs; exactamente debida si igual, vencida si menor. Orden entre eventos de igual ns por tiempo absoluto racional, luego Off antes de On para tiempo racional idéntico, ID estable y secuencia. Comandos aceptados para ese ns preceden al despacho musical de ese ns, por secuencia de aceptación; STOP/PAUSE suprimen On coincidentes y liberan una vez. SetTempo consume frontera cuantizada una sola vez; conservar registro de consumo e identidad al regenerar. No volver a emitir un evento consumido aunque su tiempo racional sea posterior al entero ns de despacho.
- Si existen eventos vencidos, reconciliar pertenencia musical actual sin ráfagas históricas; usar la misma convención de frontera cuantizada para pertenencia y despacho, incluyendo los eventos exactamente debidos una sola vez. Mantener propietarios vigentes, liberar los que ya no lo estén, incorporar una vez los vigentes ausentes. Aviso de retraso independiente de esta política. Registrar omisiones.
- PLAY inicial: comprobar capacidad de plan y propietarios antes de emitir On; capacidad+1 rechaza sin On parcial. Agotamiento durante PLAY: fallo controlado, invalidar futuro, liberar una vez propietarios conocidos fuera de la cola musical llena, exigir nuevo PLAY tras corregir causa. Sink incierto: diagnóstico y no certificar silencio ni reenviar a ciegas.
- T01d: extremos BPM aceptados; cero, negativos, fuera de rango y precisión excedida rechazados sin mutación; overflow Long explícito. T06f: capacidad exacta y +1 para cola y propietarios, rechazo inicial sin On, saturación en PLAY con liberaciones fuera de cola, generación obsoleta no despachada. T06g: salto FakeClock sobre notas terminadas y una vigente, sin ataques históricos; aviso a umbral−1, umbral y umbral+1, misma reconciliación; sink incierto diagnosticado. T06h: tiempos racionales distintos en mismo ns (p.ej. 100+1/4 y 100+3/4), ambos debidos a 100, orden racional, no despacho a 99 ni repetición a 101; comando STOP/PAUSE a 100 precede ambos. Probar SetTempo coincidente sin doble despacho y frontera exacta de pertenencia. Expectativas, no PASS.
- Autorización limitada a núcleo JVM F02-A, rama propia de CODEXJAV, CI reproducible FakeClock/EventSink sin sleeps, T01–T03/T06 núcleo y nuevos casos. B/C revisarán delta y código exacto; cualquier contradicción bloquea aceptación y se corrige antes de continuar alcance dependiente. T04/T05/T06c, Android, arbitraje físico, latencia, rango comercial, UI y almacenamiento de proyecto excluidos. F01-H permanece WAITING_PHYSICAL. No fusión.
