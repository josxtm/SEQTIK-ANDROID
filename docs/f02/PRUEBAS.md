# Matriz de pruebas F02-A

Fuente ejecutable: [TikEngineTest.kt](../../tik-core/src/test/kotlin/org/mwave/seqtik/tik/TikEngineTest.kt). Cada fila describe aserciones reales, no pruebas físicas. Los nombres de método identifican los XML JUnit publicados por CI.

| Contrato | Cobertura automatizada |
| --- | --- |
| T01a | Floor 60/120/180 BPM; 240/480/720 ticks a 180; 21600 pasos (30 min) sin deriva acumulada |
| T01b | Siete velocidades 1/4, 1/2, 1, 2, 4, 2/3, 3/2: paso/ciclo y transporte |
| T01c | Reanclaje 120→60 BPM manteniendo 960/1920 ticks |
| T01d | Extremos, precisión, valores inválidos rechazados sin mutación; overflow explícito sin On parcial |
| T02a | Vectores FWD/REV/PING para [120,360) en L=960 |
| T02b | Continuidad PING en giro [720,960) y vuelta [0,240), sin reataque |
| T02c | Fase activa con On sintético; final exclusivo sin On |
| T02d | PING [0,L) continuo a L, 2L y 3L; un único Off en Stop |
| T03 | Pitch/velocity/modelos inválidos; transposición fuera de rango omitida y diagnosticada |
| T06a/b | Stop idempotente y generación; tempo a mitad de nota sin reataque y con nuevo Off |
| T06d | Stop/Pause en frontera liberan A sin On B; tempo produce Off A/On B una sola vez y Off B a 375 ms |
| T06e | Pausa congela tick; espera 1/10 s y tempo en pausa; reentrada única; extremos semiabiertos |
| T06f | Capacidad exacta/+1 de cola y propietarios al iniciar; saturación durante PLAY libera fuera de cola y cancela generación |
| T06g | Saltos grandes sin ráfaga histórica; umbral +/-1 ns no cambia música; sink incierto no se reintenta ciegamente |
| T06h | On A=401/4 ns, Off B=403/4 ns: nada a 99, On A/Off B a 100, nada repetido a 101; Stop/Pause/tempo coincidentes; pertenencia tardía cuantizada |
| T06g+h cruzados (contingencia D) | Pasado omitido junto a Off/On exacto del wrap FWD; frontera preservada con tempo/rate; Stop/Pause incluso tras tempo; ningún On histórico espurio si su Off está en frontera |
| Controles adicionales | Orden de lotes/IDs, copias defensivas, 12 cabezales con rutas/canales distintos, 1000 fronteras floor del motor, rate en PLAY/PAUSE e inválido, reloj regresivo/config inválida |

40 métodos JUnit, con varios vectores/aserciones por método. Las pruebas de transporte avanzan FakeClock manualmente, no duermen. El sink de memoria comprueba que no recibe eventos futuros. No hay T04, T05 ni T06c físicos, ni se presentan como pendientes de este núcleo. El informe HTML/XML conserva el nombre, duración y resultado de cada método.
