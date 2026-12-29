# Campaña física común · pendiente de autorización

Un solo protocolo para los cuatro motores en la misma tablet y el mismo host privado. No instalar componentes ni iniciar esta campaña desde el repositorio. Registrar una copia de [acta](receipt.json) por caso y corrida. Usar solo identificadores técnicos, sin datos personales ni volcado de audio. Los controles A0/A1 requieren autorización. Las fases B–D exigen autorización para render en tablet y otro artefacto revisado. La biblioteca de esta entrega está cerrada al render por diseño.

## A0 · Identidad y aislamiento

1. Confirmar autorización, revisión del host, modelo, estado térmico, API ≥24, arm64-v8a, tamaño de página y proceso nuevo. Registrar el SHA-256 en destino y comparar con [manifiesto](../SHA256SUMS). Revisar origen de la biblioteca y clase Java, mapa de módulos y cargador antes y después de la carga. Si faltan datos o se detectan proveedores legacy, Felucca, rutas externas o dobles cargas, detener.
2. En un único proceso privado y un hilo de plataforma, comprobar la resolución de LabBridge y JNI_OnLoad, sin catálogo ni Output real. Registrar CheckJNI si está disponible. Si falla el enlace, parar y descartar el proceso. No buscar bibliotecas alternativas.
3. Repetir A0/A1 en tres procesos fríos independientes de la misma sesión de pruebas. No reciclar handles entre procesos. Si se pierde el hilo propietario, terminar el proceso de prueba y empezar en frío.

## A1 · Solo controles y planificación

- Abrir claves 2, 5, 3 y 4 a 44100, programa 0. Confirmar cuatro identificadores positivos distintos y lectura de identidad. Clave 1, otro rate o programa → BAD. Quinta reserva → BUSY. Operar con clave cruzada → BAD. Desde segundo hilo → OWNER o BUSY si coincide con una llamada en curso.
- Aplicar los controles y casos negativos de [Controls.java](../tests/Controls.java) usando las llamadas públicas del host. No copiar su mecanismo de carga de escritorio. Exigir que ningún off atrasado de BASS303 corte lógicamente la última nota. Revisar independencia de release y close. Cerrar y volver a abrir el mismo motor, comprobar handle anterior → CLOSED. Repetir con cuatro instancias de una misma clave, sin inferir capacidad musical.
- Con un búfer centinela directo, nativo y alineado, probe de los cuatro motores debe devolver 13 pasos para 128 frames, 25 para 256 y 100 para 1024. El contenido debe quedar íntegro. Rechazar duplicado, stale, tamaño 33, límite insuficiente, solo lectura y desalineación. Ninguna llamada a render en A. Un PASS de A1 acredita únicamente carga ART y controles de la revisión probada.

## B · Paridad musical en tablet, futura

Repetir A con el nuevo binario, conservar su SHA y cotejarlo con sus fuentes. Revisar primero protección de memoria y salida. Empezar con escucha física silenciada, sin efectos externos, volumen moderado y limitación de seguridad después de la captura de métricas. Solo memoria transitoria para comparar. Detener por señal, NaN, infinito, clipping o nivel inseguro. No guardar PCM, WAV ni muestras.

Comparar en orden de frame y con estados limpios a 44100 Hz. Referencia independiente de la misma revisión C, idénticas tablas, semilla, programa, ganancia, afinación y partición de bloques. Sin otra biblioteca JNI legacy en el proceso. Si falta referencia, la paridad queda HOLD. Para cada motor usar 128 y 256 frames, eventos en la misma frontera absoluta múltiplo de 256 y misma secuencia de controles. Registrar número de diferencias, primer frame divergente, pico, RMS, DC, error máximo, RMS del residuo y diferencia L/R. Investigar divergencias reproducibles en igual configuración antes de aceptar. Separar comparación numérica de juicio auditivo y de paridad con hardware.

| Perfil | Casos mínimos y criterio |
|---|---|
| BASS303 | Reutilizar [M1–M7 de F05](../../dsp-lab-003/TABLET.md). Gate, accent 99/100, slide con solape, off antiguo, ambas ondas y 12 parámetros. Comparar cola, retrigger y drive. |
| SLOOP | Mismos 16 descriptores de ensayo y semilla de F04. Notas frontera 34/35/82/83, seis disparos y séptimo para robo, choke 46 por 42/44, off de percusión y decaimiento. Variar afinación, decay y crush de uno en uno. Verificar ausencia de saltos por doble avance de CTL. |
| Prophet | INIT. Comprobar ocho offsets en mínimo, cero y máximo, legato, cinco voces nominales y sustitución con la sexta. Revisar respuesta del filtro, deriva, DC y cola frente a la misma ruta serial. |
| CZ-1 | INIT y setters bloqueados. Revisar ataque, liberación, retrigger, afinación y fin de envolventes. No atribuir a INIT la cobertura de otros tonos ni de dos líneas audibles. |
| MIX4 | Abrir una parte por motor en orden 2,5,3,4. Repetir cada secuencia en solo con el mismo estado inicial y comparar con la suma en ese orden. Silenciar por aislamiento de prueba y verificar que no cambian las demás. No interpretar release como corte instantáneo. |

Verificar la escala **antes** de escuchar. La propuesta usa 1/4 fijo y un divisor 32768 para enteros. Comprobar por separado el dominio de cada motor y el margen con solapes. La suma no tiene limitador. Mantener el mismo conjunto de handles durante cada serie, ya que las partes omitidas no avanzan. Contabilizar frames de cola hasta reposo, con tope de observación de 10 s y revisión si no converge.

## C · Rendimiento y estabilidad de la misma campaña

Usar [matriz vacía](performance.csv). Cinco perfiles por dos cadencias por tres repeticiones, 30 corridas propuestas. Alternar orden, volver a temperatura inicial y conservar actas de las interrupciones. Medir solo el candidato, sin ejecutar la referencia en paralelo. Fijar por perfil cronología, número de notas simultáneas, ráfagas de eventos, duración de solape y controles. No asumir polifonía simultánea máxima. Registrar tamaño de buffer, ruta física y remuestreo. No confundir tiempo de CPU con latencia física.

- Calentar 30 s y medir al menos 600 s y 26460000 frames por corrida. Usar reloj monotónico y contadores preasignados. Sin logs ni asignaciones en el callback. Medir DSP y total desde despacho hasta entrega no bloqueante. Calcular p99 por rango ceil(0,99 × N) al final, sin promediar percentiles. Registrar máximos y cambios de ruta.
- Criterios propuestos del [protocolo previo](../../dsp-lab-003/TABLET.md). Plazo = frames / 44100. p99 total ≤50 % del plazo (1,451 ms o 2,902 ms aproximadamente), máximo ≤100 %. Cero underruns, plazos incumplidos, eventos perdidos, rechazos inesperados, no finitos, clips, notas retenidas y caídas. Si un contador no existe, marcar HOLD. La matriz nueva tiene perfiles distintos y no se pasa al evaluador anterior.
- Revisar PSS inicial y final en reposo equivalente, tendencia, GC, carga y térmica. Pausar ante estado térmico ≥3 o cualquier pérdida de ruta. Revisar crecimiento sostenido o incremento >8192 KiB. No eliminar resultados adversos.

## D · Dictamen

Separar resultados por motor y mezcla para carga ART, controles, paridad, escucha y rendimiento. Fallo observado → FAIL, falta de datos o autorización → HOLD. Conservar actas técnicas y hashes. Una eventual aceptación no activa integración, catálogo ni publicación.
