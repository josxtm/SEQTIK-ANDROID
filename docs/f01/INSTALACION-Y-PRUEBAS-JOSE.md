# Instalar y probar MIDI Probe

## Instalación

1. Comprueba que la tablet utiliza Android 12 o superior. Anota modelo y versión Android.
2. Descarga el artefacto `SEQTIK-F01-<commit>` de la ejecución de GitHub Actions indicada en el informe. Extrae la APK y `SHA256SUMS`.
3. Verifica el SHA-256 con `sha256sum` o una herramienta local de confianza. Conserva el commit, la huella y el archivo original.
4. Abre la APK y autoriza a ese gestor de archivos a instalar aplicaciones cuando Android lo solicite. También puedes usar `adb install -r archivo.apk` en una tablet conectada a tu ordenador.
5. Abre SEQTIK desde el lanzador y comprueba el icono oficial. Si Android rechaza una actualización por firma distinta, conserva la evidencia y desinstala la anterior antes de instalar esta versión de diagnóstico.

## USB y primera nota

1. Baja el volumen del sintetizador. Anota su firmware y canal receptor. Usa una tablet y un FM-1 inicialmente.
2. Conecta un cable USB de datos en modo host/OTG. Confirma la alimentación del instrumento.
3. Pulsa Actualizar USB y selecciona el dispositivo. Selecciona su puerto de entrada para enviar y el canal receptor.
4. Pulsa Probar C4. Debe oírse la nota MIDI 60 y liberarse al terminar la prueba de 350 ms. Algunos fabricantes llaman C3 a esa misma nota.
5. Pulsa Note On y luego Note Off. El watchdog limita Note On a 2 segundos. Confirma el silencio real, distinguiendo release o reverberación.
6. Pulsa PANIC y registra el resultado. Puede afectar a otras aplicaciones que compartan ese canal.

## BLE

1. Desconecta el cable MIDI de datos para aislar BLE y conserva la alimentación del instrumento.
2. Activa Bluetooth y el modo BLE-MIDI del firmware existente.
3. Pulsa Buscar BLE y concede Dispositivos cercanos. Espera el escaneo de 10 segundos.
4. Selecciona el dispositivo, puerto y canal y repite C4, Note On/Off y PANIC.
5. Si el perfil no aparece, registra el modelo y firmware como pendiente de diagnóstico. El filtro requiere anuncio del UUID BLE-MIDI.

## Errores y ciclo de vida

- Deniega el permiso BLE y comprueba que USB sigue disponible.
- Apaga Bluetooth y prueba la recuperación mediante un nuevo gesto de conexión.
- Cambia de canal durante Note On y comprueba la liberación en el canal anterior.
- Rota la tablet durante la prueba corta. Confirma que el icono, controles y PANIC son accesibles en ambas orientaciones.
- Pulsa Home, bloquea y vuelve. Comprueba la parada y la necesidad de volver a seleccionar la ruta.
- Retira USB durante una nota. Registra el aviso de limpieza no entregable y silencia localmente el instrumento si hace falta. Reconecta, selecciona puerto/canal y comprueba la limpieza antes de la siguiente nota.
- Si el instrumento tiene salida MIDI, selecciona su puerto de monitor y observa RX. El monitor presenta bytes crudos, con límites explícitos y sin MIDI Thru.

## Evidencia para DOTJAV y DOTJOS

Registra fecha UTC, commit, SHA-256 de APK, modelo/API, firmware, transporte, puerto, canal, cable/hub/alimentación, pasos, resultado esperado y observado, repetición y referencia a vídeo/audio o captura del receptor. Usa alias para los equipos y excluye MAC, números de serie y ADB ID.

Las pruebas físicas de referencia son H01 USB, H02 BLE y H03 PANIC de la matriz de DOTJAV en la PR #3. H04 requiere un montaje de medición y se informa aparte. Un registro TX acredita la aceptación por la API Android; la respuesta del instrumento requiere observación independiente.
