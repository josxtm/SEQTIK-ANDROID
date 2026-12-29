# L6 STUDIO R06 · Informe para Dirección

[APK 0.6.0](../../entrega/L6-STUDIO-R06.apk) · [Firma y huella](apk.txt) · [Resultados Android](gui.txt) · [Resultados JVM](jvm.txt) · [Teclado de valor](valor.png)

**La sincronización física de las pulsaciones sigue abierta.** Se ha corregido una pérdida de seguimiento y se ha integrado una prueba para determinar qué emite la L6. El arrastre sin lectura y el teclado propio pasan la verificación Android. Falta validar en la tablet del operador y con una L6 real.

## 1. Selectores de HIGH a LEVEL

En R05, una lectura MIDI durante un gesto actualizaba el parámetro y se perdía la selección del banco. R06 conserva el último CC de encoder admisible y cambia de banco al soltar o cerrar el teclado. El destino del gesto permanece fijo. Una selección manual tiene prioridad. Se mantienen los filtros de canal, mapa, LFO y eco de [R03](../r03/README.md). TABLET indica selección local. RX CC indica inferencia a partir del parámetro recibido y también puede proceder de automatización.

La tabla MIDI del [manual oficial de ZOOM](https://zoomcorp.com/manuals/l6-en/) detalla rangos de CC, notas de pads y programas de escenas. No identifica un comando para el botón de banco ni para su LED. El [protocolo del editor estudiado en Companion](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/docs/PROTOCOL.md) tampoco acredita esa función. Elegir un banco en la tablet cambia los seis destinos locales sin enviar valores de mezcla. No se han probado comandos especulativos ni modificado el firmware.

### Una prueba física para separar pulsación y giro

1. Con monitorización baja, conectar USB, esperar a que finalice la lectura del editor y detener los LFO. Abrir **MIDI → Selectores · escuchar USB 1 y 2**. La escucha también funciona en modo solo RX. Si USB 2 figura como no disponible, el resultado solo cubre USB 1.
2. Dejar la mesa quieta, pulsar PAN sin mover ningún encoder, esperar dos segundos y girar CH1 un paso. Repetir con LEVEL y restaurar el ajuste inicial. Guardar una captura de los contadores, tiempos y bytes. Para el mapa de fábrica en canal MIDI 1 se espera B0 49 vv para PAN y B0 53 vv para LEVEL al girar.
3. Si la pulsación produce paquetes, contrastarlos con varias repeticiones por banco antes de asignarles un significado. Un cambio de contador por sí solo no acredita una orden en sentido inverso. Si solo aparece tráfico al girar, el seguimiento seguirá dependiendo del CC. Cerrar la escucha y comprobar el indicador RX CC en HARDWARE con SEGUIR CC activo.

El monitor cuenta paquetes, presenta los últimos 64 con los primeros 24 bytes de cada uno y no transmite. Los mensajes de USB 2 se observan sin aplicarlos como cambios de mezcla. La prueba no abarca el puerto DIN.

## 2. Mandos y edición

En el vídeo VID_20261228_233853113 los mandos sin dato de HIGH y AUX 2 abren un cuadro de Android, mientras PAN ya tiene valor. R05 aún bloqueaba el arrastre desde el guion. R06 permite arrastrar desde el primer gesto vertical, con TX habilitado y asignación única. Un toque breve no transmite. Mantener abre el teclado de L6 STUDIO. Permite borrar, ajustar de uno en uno, recuperar la referencia y confirmar con ENVIAR. El doble toque conserva los nominales [documentados en R05](../r05/README.md).

**Precaución de nivel.** Al faltar una lectura se parte de 64 para EQ y PAN, y de 0 para AUX, EFX y LEVEL. El primer arrastre envía un valor absoluto que puede diferir del ajuste real. Para evitar saltos, girar antes el encoder físico. El doble toque de LEVEL sigue solicitando 100. Ningún valor inicial local cuenta como RX.

## Verificación y entrega

- Android 9, API 28. Instalación sobre R05 con la misma firma y paquete studio.l6.r05, versionCode 7. El archivo instalado coincidió byte a byte con la entrega. Conservar R03 es posible. Una vuelta a R05 puede exigir desinstalación.
- Los nueve botones pasaron la prueba de ventana. Se probaron 54 mandos sin RX, ocho filas de MIXER y dos CC durante un gesto de LEVEL. El destino siguió siendo LEVEL y al soltar se seleccionó PAN. La pulsación larga abrió el teclado para CC83. Escribir 127 mantuvo el modelo sin solicitud hasta pulsar ENVIAR.
- JVM con dobles de puertos USB 1 y 2, sin TX del monitor y con descarte de recepción tardía. Regresión de 108 rutas en dos mapas, 66 controles, 35 escrituras simuladas y 38 capturas de Companion. Reproducción en el [README](../../README.md).
- Una APK de aplicación R06. La instrumentación es interna. Sin red, servicios de pago, cambios en SEQTIK STUDIO ni merge.
