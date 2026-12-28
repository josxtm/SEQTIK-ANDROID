# SQST-GUI-002 · Dictamen y matriz G01–G10

**GO candidata GUI ARM64 de laboratorio, PARTIAL para cierre físico.** No se acredita que los cambios sean audibles hasta ensayar en la tablet. No se realizó reproducción, arranque musical ni render de audio fuera de ella. La variante QA es instalable en paralelo con R1, no una actualización con el certificado original.

| Puerta | Resultado virtual | Evidencia y límite |
|---|---|---|
| G01 | PASS | Arrastre vertical de los cuatro mandos, muestra y modifica valores; cancelación sin pulsación lateral. No exige giro circular. |
| G02 | PASS | Barras táctiles directas Delay/Reverb/Chorus, posiciones y valores comprobados. |
| G03 | PASS CONTROL / PENDIENTE AUDIO | Buzón coalescente (10.000 movimientos + 40.000 solicitudes de 4 productores), cierre, rechazo, resolución de pista/parte y callback; prueba C sobre voz activa y nota retenida sin reset. Owner consume antes de bloque; cabezal sin cambios en prueba neutra. Audición, continuidad temporal real y rendimiento en tablet pendientes. |
| G04 | PASS | Elimina matriz duplicada; acciones únicas de UI verificadas mediante transporte, herramientas, pistas y sistema. |
| G05 | PASS | Cuadrícula de arreglo 201→377 unidades lógicas (+87,56%), 518 plegada (+157,71%); 8 compases iniciales, 32 accesibles. |
| G06 | PASS | Seis colores distintos de pista comprobados en píxeles de ambas paletas; Piano Roll y Drum Grid usan color de su pista. |
| G07 | PASS | Línea de subdivisión sobre fila seleccionada verificada por píxel; control Grid conservado. |
| G08 | PASS | Plegado/desplegado reversible por FX; el panel pertenece a Pistas, editores conservan sus áreas completas. |
| G09 | PASS VIRTUAL | Contexto de diálogos claro/oscuro y recursos de paquete verificados; selector SAF es del sistema. |
| G10 | PASS VIRTUAL / PARTIAL FÍSICO | Contraste medido 5,23–17,44:1 en seis pares principales; 10 capturas 1920×1200, texto de pista y controles aumentados; gestos, navegación y resolución virtual. No se acredita lector de pantalla ni dimensiones dp de todos los iconos en dispositivo; controles compactos heredados de cabecera. |

## Resultado ejecutado

- 19/19 JUnit/Robolectric API 36 de la versión final: TestStudioR2, registro tests.log. Cobertura diferencial de controles/táctil y regresiones de Piano Roll, Drum Grid, teclado, acordes, REC, recorte/undo, Score/Runtime, catálogo, persistencia y compatibilidad R1/NS006. Una pasada inicial 19/19 anterior al ajuste de separación de botones; la nueva prueba tuvo un error de nombre de variable corregido antes de ejecución. No se suman pasadas como casos distintos.
- Prueba JVM de buzón PASS, sin Android/JNI/audio. Prueba C de descriptores, parte aislada, notas retenidas y voz activa PASS, sin boot/render; 4 partes × 8 campos de reposo y cuatro grupos de control en vivo/rechazos. El objeto ARM64 se enlazó de verdad, 13 símbolos JNI, no inttoptr en IR, sin nueva arquitectura DSP.
- Validación visual: 10 capturas finales (Pistas abierto y plegado, Piano Roll, Drum Grid, Teclado, cada uno en ambas paletas). No fotografías ni pantallazos de tablet.
- Auditoría APK ZIP CRC, ELF ARM64, assets del piloto original idénticos, DEX, 10/62, un único libns.so, firma v3, zipalign 16 KiB, sin permisos/backup/captura interna de audio/cleartext. Paquete org.mwave.seqtik.nativestudio.r2 versión 3.0-gui2 código 4; firma QA c72ad47a6866ce854ac97df197574a7e5a0ad1c09f130986871fc9b62d7ba416.
- APK 1.165.070 bytes, SHA256 9cd6105ae58ec5fa89cdbaf5b73035824feab5756adae36701e2574a6dc49e9c.
- R1 1.160.968 bytes SHA256 e8d5f66b839d545a3a3b46f0f444366659cd95a81de627bdaabe84f618b0646a. R1 y NS006 intactos; código de algoritmos originales, sampler PCM24, Score/TIK/Runtime conservado. No se certifica regresión acústica. No nuevas automatizaciones, no workflows, no CODEXJOS, no dispositivo físico, cero euros de coste adicional.
- Bloqueo de firma: ausencia de la clave privada R1 en el entorno autorizado; el certificado público no permite re-firmar. La variante separada protege almacenamiento de R1. No desinstalar R1. Para actualización in situ, Dirección debe compilar/firma con keystore R1 en su entorno protegido; nunca compartir claves por GitHub/chat. Formato de proyecto compatible, pero no se certifica migración entre sandboxes.
