# L6 STUDIO · R06.1 · Interacción, escenas y editor

[APK 0.6.1](../../entrega/L6-STUDIO-R06.1.apk) · [SHA-256](../../SHA256SUMS) · [R05](../r05/README.md) · [R06.0](../r06/README.md)

**Instalación paralela.** La rama feat/l6-studio-r06 ya contenía R06.0 (d21652d) sobre R05 (43c8edb). Esta revisión continúa ambas. Falta la clave de firma de esas dos versiones. El paquete independiente studio.l6.r06, versión 8, usa la firma de desarrollo disponible. Se conservan las instalaciones anteriores y sus datos. Cierra los otros editores para liberar los puertos. Las preferencias de R06.1 empiezan separadas. Android nativo, sin permisos declarados, red, WebMIDI, cambios de firmware, integración en el secuenciador ni merge.

## Grabación aportada

Se revisó localmente la pantalla de 161 segundos que el operador adjuntó al pedir el vídeo. El nombre difiere de 12698.mp4. La interfaz no identifica inequívocamente la compilación. Los tiempos se indican con precisión aproximada de un segundo. Se omite la grabación original del repositorio público.

| Tiempo | Evidencia visible | Verificación propuesta |
|---|---|---|
| 00:00–00:05 | Cuadros de LEVEL CH6 CC88, LEVEL CH5 CC87 y PAN CH6 CC78 | Toque breve con valor desconocido y arrastre desde el guion |
| 00:50–00:57 | Valores visibles, después A, B y C. A ya muestra RX 0/66. La leyenda vuelve a CC de fábrica durante la lectura | Vaciar la mezcla anterior, distinguir el mapa retenido y descartar entradas de escenas previas |
| 00:59–01:29 | Se iluminan sucesivamente HIGH, MID FREQ, MID, LOW, AUX 1/2, EFX, PAN y LEVEL | Conservar el seguimiento por CC sin cambiar el destino de un gesto |
| 01:32–01:41 | Cuadros de LOW CH1 CC33, MID FREQ CH1 CC11 y MID CH5 CC25 en MIXER | Pulsación larga estable, toque corto y desplazamiento diagonal |
| 02:32 | SISTEMA muestra Control MIDI Off, USB 1 abierto, RX 21/66 y Lectura completa | Separar configuración SysEx del tráfico observado y la cobertura de la mezcla |
| 02:36–02:40 | Al volver a HARDWARE aparecen AUX 1 y luego LEVEL. CH1 muestra 55 RX al final | Compartir modelo entre vistas y seguir el último CC admisible |

La grabación no aporta los bytes de la respuesta SysEx ni permite medir cuánto duró cada contacto. No se atribuye el fallo a una pulsación física aislada ni se infiere que 21/66 sea un contador de paquetes.

## Interacción y escenas

- Toque breve aislado en un knob de HARDWARE o MIXER sin teclado ni envío. El teclado integrado exige mantener el dedo quieto al menos 650 ms o el umbral Android si es mayor. Solo ENVIAR solicita el valor. El editor MIDI CC conserva la edición explícita. Los faders continúan siendo absolutos.
- Se cancela la pulsación larga al desplazarse medio umbral táctil del sistema. Se incluyen muestras agrupadas. La componente vertical inicia el ajuste al superar el umbral completo, aunque el dedo se haya desviado horizontalmente. Las áreas pasan de 106 × 150 a 108 × 193 y de 149 × 46 a 157 × 46 en coordenadas 1200 × 720. No se cambia de canal al cruzar el borde.
- **Precaución**. Sin RX previo, arrastrar envía un valor absoluto partiendo de 64 en EQ y PAN o 0 en envíos y LEVEL. Para evitar saltos gira antes el encoder físico. Sigue disponible el doble toque de referencia de Companion, incluido LEVEL 100.
- La selección manual prevalece. Un CC elegible durante la edición se aplica al soltar o cerrar el teclado. Se conserva el último elegible, con filtros de canal, dirección no ambigua, LFO y eco. Un CC puede proceder de automatización. Sigue pendiente demostrar un evento de selector físico sin giro.
- Un Program Change A/B/C invalida valores, cola, LFO, teclado y gesto. En dúplex se relee USB 2. Se marca MAPA ANTERIOR mientras se conserva el último mapa conocido. Los valores ausentes quedan en guion hasta recibirlos o editarlos. Únicamente se resuelven los CC posteriores al último cambio. Una coincidencia de programa y canal dentro de los 600 ms posteriores a una solicitud local se trata una vez como posible eco para evitar borrar dos veces. Una segunda carga física idéntica en esa ventana puede confundirse con ese eco.
- … indica cola, TX envío local y RX recepción. RX en una escena acredita un PC recibido. No acredita por sí mismo el resultado acústico, ni el origen físico de cada mensaje.

## Auditoría SysEx

[Companion d97fb14, protocolo](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/docs/PROTOCOL.md#state-layout-l6) y [decodificador](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/midi/sysex/zoomL6/stateSnapshot.ts). Se comprobó el formato L6 original de 139 bytes, F0 52 00 00 2A, layout 03 y terminador F7. El byte 4 del contenido, índice 9 de la trama desde cero, vale 0 en la captura 03 y 1 en la 04. Se conservan Off y On. Otros valores se muestran desconocidos. La lectura de efectos de 14 bits se limita a los inicios de pareja. No se ha habilitado escritura del campo de Control MIDI. El manual oficial no pudo descargarse de nuevo desde este entorno.

SISTEMA indica por separado el ajuste leído, el dato bruto, el canal de comunicación y la cantidad de eventos CC recibidos desde conexión o cambio de escena. Este contador incluye CC de otros canales. El pie RX n/66 cuenta destinos con dato RX actual del mapa. TX abierto indica disponibilidad. Si hay CC y Off, se invita a releer USB 2. El tráfico por USB 1 no autoriza a forzar el bit a On. No se ha establecido la causa física de la coexistencia en firmware 1.20.

Los datos antiguos de una relectura fallida o de una escritura pendiente de verificación quedan señalados. Antes de otra edición de configuración se solicita lectura. La finalización de USB 2 identifica la configuración. No suministra una mezcla completa de los 66 parámetros.

## Resultado de aceptación de software

**PASS** en [JVM y compilación](build.txt) y [Android instrumentado](gui.txt). Android 9 API 28, ventana 960 × 528. Las superficies de comprobación de píxeles se dibujaron en 1200 × 720. La primera búsqueda de CC83 por accesibilidad falló en el emulador, donde también apareció un aviso del sistema. Con el teclado visible en captura se sustituyó esa búsqueda por la verificación directa del título mostrado en la ventana de la aplicación. La misma APK superó la repetición completa. No se certifica accesibilidad por lector de pantalla.

- Toque sin editar y arrastre en 54 posiciones HARDWARE y 48 knobs MIXER. Retención del destino durante el gesto, desvío lateral antes de arrastrar, pulsación larga CC83 y CC11, cierre del teclado al cambiar de escena, prueba de 127 sin solicitud previa a ENVIAR.
- Nueve botones en ventana Android, nueve bancos repartidos entre tres vistas por RX, A/B/C consecutivas, PC ajeno, CC antes de cargar mapa, posible eco inmediato, indicador Off con RX y posterior relectura On. Regresión de fader 117, MUTE, USB, MONO, FX, gestos y navegación.
- 54 cambios simulados de mapa y canal tras escena. 108 rutas RX/TX en dos perfiles, 66 estados, 35 cambios de configuración en simulación, 38 tramas de referencia de Companion, SysEx fragmentado, formatos ajenos y lecturas parciales.
- La APK extraída del emulador coincide byte por byte con la entrega. SHA-256 `64055b83959afdb4834b666c579b5159013615a6d323c60b71c7ef9c12bb5961`. Reproducir con `bash build.sh`, `python3 test/compare_companion.py /ruta/zoom-l6-companion` (d97fb14) y `bash gui/test.sh` en emulador aislado tras el arranque.

Capturas **simuladas** de [SISTEMA](sistema.png), [escena con un único RX](escena.png), [MIXER con LEVEL 117](mixer117.png) y [teclado de valor](valor.png). La versión de firmware de la captura de SISTEMA es un dato de prueba.

## Una sesión física pendiente

1. Cerrar los demás editores, bajar la monitorización y conectar la L6 original 1.20. Esperar la lectura USB 2. Conservar los valores de partida. En HARDWARE y MIXER tocar brevemente un knob conocido y uno sin lectura. Mantener quieto y cancelar el teclado. Comprobar que no hubo TX. Girar primero el encoder físico, arrastrar en diagonal y restaurar el valor.
2. Con SEGUIR CC activo, recorrer los nueve bancos girando un paso y devolviendo el encoder. Comprobar los valores al alternar vistas. Si hay una escena de prueba y los ajustes están guardados, cargarla. Verificar que se distinguen la selección de escena, el mapa y los CC que van llegando. No sobrescribir escenas.
3. En EDITOR → SISTEMA registrar el valor [4], FW, contador de eventos y RX n/66 antes y después de girar. Releer USB 2. Si persiste Off, guardar la consola y contrastar el ajuste en el editor oficial por separado. No escribir parámetros para intentar corregir la indicación.

La validación de R06.1 en la tablet y la mesa permanece pendiente. El vídeo acredita el comportamiento de la interfaz anterior.
