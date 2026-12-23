# Uso transversal del ensayo
**No es un contrato paralelo ni una orden a otros agentes.** Para invocaciones autorizadas, consultar el contrato existente `fm1.emulator.test/v1` (FM1 EMULATOR LAB, PR #233) y su servicio original (PR #258/#238). Este caso usa directamente la ruta offline SHOT del motor original, V0.4 CLI y la misma preflight; el dispatcher central no se ejecutó y no se falsifica un recibo que pretenda CAPTURE_VERIFIED de ese servicio.

## Paquete de una prueba admisible
- Entrada: plan JSON original de composición editada, envelope, SHA de fichero + SHA semántico; revisión exacta de productor/consumidor, perfil y versión.
- Dependencias: FWSC original, motor original, pines y licencia, SHA del aislamiento. Identificación virtual fresca; no confundir INFO con serial físico.
- Operación: target virtual privado, snapshot base y backup releído, generation, ticket ligado al plan, stage y verificación independiente antes de publicación.
- Resultados: journal y stage receipt, hash de snapshot, recuento de celdas/identidades, origen y alcance; opcional LCD y PCM/DAC real con tasa, ventanas, SHA. Una imagen virtual no equivale a LCD físico sincronizado. Un WAV DAC no acredita USB audio multicanal ni precisión de reconocimiento.
- Conservar fallos y bloqueos exactos; nunca reintentar un commit ambiguo. V0.4 gestiona recuperación de puntero virtual, no restauración de hardware. Archivo privado para trazas/PCM; fuentes, pines y métricas agregadas en GitHub.
- Caso mínimo reproducible: MINIMAL126, 28 notas/64 celdas, 2 pistas, 32 pasos, 126 BPM. Se admite para comparación de software, no como prueba de física.

## Consumidores y frontera
| Módulo | Uso admitido bajo nueva tarea autorizada | No acreditado |
|---|---|---|
| SEQTIK TRACK STUDIO | GUI original, composición propia, preview, export, recibo | TX físico directo, exportar observaciones MA |
| EMULATOR LAB | ejecutar mismo FWSC/engine/plan y aportar recibo; futura pasarela al dispatcher existente | servicio central mediante este ensayo, CPU/USB física |
| FM1 PRACTICE / TUTORIAL STUDIO | hacer ejercicios sintéticos y guías con capturas/audio auténticos | cambios en maestro privado, resultados físicos |
| SCREEN / ANALIZER protocolos | comparar framebuffer virtual y trazas RX | LCD físico sincronizado, detección universal |
| LINK / APK BRIDGE | diseñar interfaz de transporte común con identidad/generación; cuando se autorice, preflight físico separado | activar TX o puente desde HTML, duplicar router |
| MUSIC ANALIZER | reutilizar PCM sintético y referencia de comandos para tests científicos con ámbitos separados | convertir audio, eventos MA no cualificados o RP05 en exportación autorizada |
| USB AUDIO LAB / STORAGE | aprovechar receta/identidad y verificar interfaz propia con petición específica | DAC equivale a USB PCM24/10 canales, almacenamiento físico |
 
## Mejora concreta prioritaria
Integrar un botón **Enviar al emulador** vía un adaptador del contrato universal existente, no un segundo daemon. Para la primera versión: descubrimiento de instancia virtual, proyecto vacío elegido, plan firmado/validado por alcance, ticket y generación, progreso, cancelación, receipt con lectura independiente y reproducción/descarga de audio real. El HTML se mantiene offline; el transporte de la capa local se autoriza expresamente y no excede el sandbox. Previsualización acústica y posterior comparación de patrones. Sólo después de asegurar esta interfaz, plantear conexión al FM-1 mediante LINK con copia selectiva nativa, puerto y dispositivo inequívocos, confirmación física específica y recuperación segura. No abrir automáticamente una fase nueva ni habilitar RP05.
