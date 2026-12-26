# SQST-011 · prueba comparativa del propietario

Solo tablet ARM64 del propietario admitida, aislada y con supervisor y parada externa según [#68](https://github.com/josxtm/SEQTIK-ANDROID/pull/68). Una instancia en primer plano cada vez. Sin conexión al FM1 físico. Preservar el APK H16 de SHA-256 `37aa66adc047409cbd83d1c1e020f481463b7b9bc1db9121e4d9c7b03619ec51`. La nueva app termina en **PERF 011** y usa otro paquete. Verificar el SHA del fichero antes de instalar. No sustituir H16 ni instalar si falla la comprobación.

1. Anotar tablet, SoC, Android, salida de audio, volumen bajo, batería, temperatura y estado de ahorro energético. Misma ruta local de audio y mismas condiciones para las dos apps. Mantener el aislamiento. No cambiar las cuotas ni desactivar protecciones.
2. En cada sesión cargar el mismo Felucca 1.8.4 local verificado, seleccionar bloque, confirmar admisión, inicializar y pulsar Play. Primera comparación con **128**, como en el ensayo original. Tras el primer PCM pulsar la misma tecla 60 con velocidad fija 100 durante dos segundos y soltar. Repetir el mismo patrón temporal en cada prueba. No mantener notas al salir. No usar Panic dentro de una medición válida.
3. Dejar terminar. Registrar el monitor completo y la conclusión de sesión, incluso ante error. El límite es de 15 s de PCM o 60 s de pared. No contar como PASS un corte, timeout, Stop o resultado parcial. Ante fallo, calentamiento excesivo o bloqueo, parar y seguir el procedimiento de supervisión. No reintentar un cuelgue sin revisión.
4. Cerrar la app anterior y dejar estabilizar temperatura entre ensayos. Comparar H16 y 011 alternando el orden, tres pares por tamaño si el supervisor lo permite. Continuar con 256, 512 y 1024. No mezclar resultados de bloques distintos. Informar mediana y peor caso. Los bloques grandes aumentan la latencia de control y pueden ocultar picos.
5. Conservar en privado los registros brutos. Comunicar en SYNC solo métricas sin nombres de ficheros locales ni identificadores personales.

|Bloque|Presupuesto ms|Llamadas render/s a 44100|
|---:|---:|---:|
|128|2,902|344,53|
|256|5,805|172,27|
|512|11,610|86,13|
|1024|23,220|43,07|

Registrar por ensayo los frames enviados y presentados, host f/s, CPU, heaps, media/máximo de render, jitter, underruns, starved, cortes, RMS, pico, rail, MIDI, descartes, purgas, sonido observado y estado final. En 011 añadir las dos líneas de régimen.

- **Régimen** mide frames enviados por tiempo de pared tras el primer segundo de PCM, incluyendo espera de AudioTrack. **Render** estima capacidad con solo la suma de tiempos de render. El contador **tarde** usa el presupuesto exacto de cada bloque. **U +** mide el incremento de underruns desde el inicio del régimen hasta la última escritura registrada. No incluye el drenaje. H16 solo tiene métricas globales.
- **SoC** incluye las llamadas Machine.run, sus instrucciones y periféricos. **PCM** es el resto del intervalo interior Rust, incluida la cola y la conversión. **Puente** es render exterior menos ese intervalo, incluido JNI, validaciones y posible desalojo del hilo. **Salida** incluye diagnósticos, medidor, volumen y escritura con espera. Las medias son µs por bloque completo. La espera de salida es normal cuando el dispositivo limita al productor.
- Buscar ≥44100 f/s sostenidos, plazo de render con margen, cursor íntegro, sin pérdidas ni acumulación de underruns y sin anomalías musicales. Comprobar también la tasa global y la evolución durante la toma. El llenado y el vaciado pueden sesgar una ventana corta. Ni un pico de capacidad ni la cifra de formato acreditan reproducción continua. El límite de 15 s no certifica estabilidad térmica prolongada. F04 permanece cerrado.
