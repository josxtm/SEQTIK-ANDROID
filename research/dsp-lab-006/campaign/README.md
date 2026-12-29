# Campaña física común · pendiente de autorización

Un solo protocolo para los cuatro motores en la misma tablet y el mismo host privado. No instalar componentes ni iniciar esta campaña desde el repositorio. Registrar una copia de [acta](receipt.json) por caso y corrida. Usar solo identificadores técnicos, sin datos personales ni volcado de audio. Los controles A0/A1 requieren autorización. B–D quedan reservadas a la tablet física autorizada y al host privado revisado con el candidato 006. El binario 005 permanece sellado y fuera del proceso.

## A0 · Identidad y aislamiento

1. Confirmar autorización, revisión del host, modelo, estado térmico, API ≥24, arm64-v8a, tamaño de página y proceso nuevo. Registrar el SHA-256 en destino y comparar con [manifiesto](../SHA256SUMS). Revisar origen de la biblioteca y clase Java, mapa de módulos y cargador antes y después de la carga. Si faltan datos o se detectan proveedores legacy, Felucca, rutas externas o dobles cargas, detener.
2. En un único proceso privado y un hilo de plataforma, comprobar la resolución de LabBridge y JNI_OnLoad, sin catálogo ni Output real. Registrar CheckJNI si está disponible. Si falla el enlace, parar y descartar el proceso. No buscar bibliotecas alternativas.
3. Repetir A0/A1 en tres procesos fríos independientes de la misma sesión de pruebas. No reciclar handles entre procesos. Si se pierde el hilo propietario, terminar el proceso de prueba y empezar en frío.

## A1 · Solo controles y planificación

- Abrir claves 2, 5, 3 y 4 a 44100, programa 0. Confirmar cuatro identificadores positivos distintos y lectura de identidad. Clave 1, otro rate o programa → BAD. Quinta reserva → BUSY. Operar con clave cruzada → BAD. Desde segundo hilo → OWNER o BUSY si coincide con una llamada en curso.
- Aplicar los controles y casos negativos de [Controls.java](../tests/Controls.java) usando las llamadas públicas del host. No copiar su mecanismo de carga de escritorio. Exigir que ningún off atrasado de BASS303 corte lógicamente la última nota. Revisar independencia de release y close. Cerrar y volver a abrir el mismo motor, comprobar handle anterior → CLOSED. Repetir con cuatro instancias de una misma clave, sin inferir capacidad musical.
- Con un búfer centinela directo, nativo y alineado, probe de los cuatro motores debe devolver 13 pasos para 128 frames, 25 para 256 y 100 para 1024. El contenido debe quedar íntegro. Rechazar duplicado, stale, tamaño 33, límite insuficiente, solo lectura y desalineación. Ninguna llamada a render en A. Un PASS de A1 acredita únicamente carga ART y controles de la revisión probada.

## A2 · Admisión de sesión, sin salida

- Conservar nombres y firmas de las dos clases de src, sin ofuscación. Confirmar que arm sin permiso devuelve SEALED. Comprobar rechazo del permiso sin autorización, sin foco o en configuración menor de 600 dp. Verificar caducidad a 30 s, pérdida de foco, pausa, destrucción y stop antes de arm. Rechazar permutaciones de MIX4 y grupos parciales. Un intento consume el permiso. Cerrar todos los contextos tras cada prueba.
- Para cada serie B o C abrir un perfil limpio. Un operador autorizado verifica modelo físico, ruta, hash, proceso exclusivo y salida inicialmente silenciada. Solo entonces invoca TabletConsent.confirm desde la actividad enfocada. El propietario llama a LabBridge.arm una vez dentro de la ventana. Preservar el mismo arreglo y un ByteBuffer exclusivo. Cronometrar todo JNI. Límite de sesión de 900 s incluido el calentamiento. Sin renovación automática.
- Disponer de parada física y un interruptor del host que silencie, descarte la cola pendiente y llame a stop incluso desde otro hilo. Repetir ante cambio de ruta, pérdida de foco, interrupción, error, excepción o señal de peligro. Descartar siempre el destino si render no devuelve OK. Nunca reutilizar datos anteriores. Registrar meter(0..5) antes de cerrar. Cerrar todos los contextos en su hilo y abrir estados limpios tras cada parada. No reanudar una serie cortada. El host debe impedir el envío tardío de un bloque ya entregado al perder el permiso.

## B · Paridad musical en tablet, futura

Exigir A0–A2 de este mismo SHA antes de B. Revisar primero protección de memoria y salida. Empezar con escucha física silenciada, sin efectos externos, volumen inicial mínimo y limitación de seguridad después de la captura de métricas. Solo memoria transitoria para comparar. Detener por señal, NaN, infinito, clipping o nivel inseguro. No guardar PCM, WAV ni muestras.

Comparar en orden de frame y con estados limpios a 44100 Hz. Referencia independiente de la misma revisión C, idénticas tablas, semilla, programa, ganancia, afinación y partición de bloques. Sin otra biblioteca JNI legacy en el proceso. Si falta referencia, la paridad queda HOLD. Para cada motor usar 128 y 256 frames, eventos en la misma frontera absoluta múltiplo de 256 y misma secuencia de controles. Registrar número de diferencias, primer frame divergente, pico, RMS, DC, error máximo, RMS del residuo y diferencia L/R. Investigar divergencias reproducibles en igual configuración antes de aceptar. Separar comparación numérica de juicio auditivo y de paridad con hardware.

| Perfil | Casos mínimos y criterio |
|---|---|
| BASS303 | Usar [casos de F05](../../dsp-lab-003/TABLET.md) con la ganancia de 006. Omitir selección en M5 y sustituir M6 por MIX4. Gate, accent 99/100, slide con solape, off antiguo, ambas ondas y 12 parámetros. Comparar cola, retrigger y drive. |
| SLOOP | Mismos 16 descriptores de ensayo y semilla de F04. Notas frontera 34/35/82/83, seis disparos y séptimo para robo, choke 46 por 42/44, off de percusión y decaimiento. Variar afinación, decay y crush de uno en uno. Verificar ausencia de saltos por doble avance de CTL. |
| Prophet | INIT. Comprobar ocho offsets en mínimo, cero y máximo, legato, cinco voces nominales y sustitución con la sexta. Revisar respuesta del filtro, deriva, DC y cola frente a la misma ruta serial. |
| CZ-1 | INIT y setters bloqueados. Revisar ataque, liberación, retrigger, afinación y fin de envolventes. No atribuir a INIT la cobertura de otros tonos ni de dos líneas audibles. |
| MIX4 | Abrir una parte por motor en orden 2,5,3,4. Repetir cada secuencia en solo con el mismo estado inicial y comparar con la suma en ese orden. Dejar una parte sin eventos desde INIT y verificar que las demás conservan la suma de referencia. No interpretar release como corte instantáneo. |

Empezar con los cuatro solos. Medir picos por parte, DC, RMS y cola. Probar después MIX4 con [eventos de control](events.csv) desde INIT y orden de fila, cotejar la suma de los cuatro solos con idéntica cadencia. Usar solo las filas del motor correspondiente para cada solo. Comprobar doble mono y la [escala de 006](../README.md) antes de escuchar. No compensar un motor débil elevando la salida. Los extremos de parámetros y las pruebas de fallo permanecen silenciados. Si la cola no permanece por debajo de −90 dBFS durante 1 s en una ventana de 10 s, investigar. La cola se mide sin nuevos eventos. No declarar paridad entre cadencias a partir de una sola, especialmente por la limpieza de estados de BASS303 al final del bloque.

## C · Rendimiento y estabilidad de la misma campaña

Usar [matriz vacía](performance.csv). Cinco perfiles por dos cadencias por tres repeticiones, 30 corridas propuestas. Alternar orden, volver a temperatura inicial y conservar actas de las interrupciones. Medir solo el candidato, sin ejecutar la referencia en paralelo. Repetir events.csv cada 88064 frames sin reiniciar los estados entre ciclos y filtrar por perfil. Anotar la fase del ciclo al iniciar la medición. La carga es una comparación repetible, separada de las pruebas de máximos de B. No asumir polifonía simultánea máxima. Registrar tamaño de buffer, ruta física y remuestreo. No confundir tiempo de CPU con latencia física.

- Calentar 30 s y medir al menos 600 s y 26460000 frames por corrida. Usar reloj monotónico y contadores preasignados. Sin logs ni asignaciones en el callback. Medir DSP y total desde despacho hasta entrega no bloqueante. Calcular p99 por rango ceil(0,99 × N) al final, sin promediar percentiles. Registrar máximos y cambios de ruta.
- Criterios propuestos del [protocolo previo](../../dsp-lab-003/TABLET.md). Plazo = frames / 44100. p99 total ≤50 % del plazo (1,451 ms o 2,902 ms aproximadamente), máximo ≤100 %. Cero underruns, plazos incumplidos, eventos perdidos, rechazos inesperados, no finitos, clips, notas retenidas y caídas. Si un contador no existe, marcar HOLD. La matriz nueva tiene perfiles distintos y no se pasa al evaluador anterior.
- Revisar PSS inicial y final en reposo equivalente, tendencia, GC, carga y térmica. Pausar ante estado térmico ≥3 o cualquier pérdida de ruta. Revisar crecimiento sostenido o incremento >8192 KiB. No eliminar resultados adversos.

## D · Dictamen

Separar resultados por motor y mezcla para carga ART, controles, paridad, escucha y rendimiento. Fallo observado → FAIL, falta de datos o autorización → HOLD. Conservar actas técnicas y hashes. Una eventual aceptación no activa integración, catálogo ni publicación.
