# Corrección R02 · 0.2.1

[Instalable](../../entrega/L6-STUDIO-R02.apk) · [SHA-256 de las tres versiones](../../SHA256SUMS) · [Pruebas JVM](jvm.txt) · [Auditoría previa](../FUENTES.md)

Base verificada [05c71bc](https://github.com/josxtm/SEQTIK-ANDROID/commit/05c71bc), APK V0.2 SHA-256 e19f3d5c3b48123915b73719cdbf831d59a5b4b2fee94ef44048f370589def56. APK final [3296d16](https://github.com/josxtm/SEQTIK-ANDROID/commit/3296d16), SHA-256 4055922e8ff1a66b0f8f50e95f6a6834c4b0a3afed20b3ad9622b21262f65487. Corrección inicial [1839ba5](https://github.com/josxtm/SEQTIK-ANDROID/commit/1839ba5). MidiEngine sigue siendo el transporte nativo de la versión anterior. Los cambios se limitan a L6-STUDIO en la rama existente.

## Evidencia y límites

La prueba física aportada corresponde a V0.1 con la L6 original 1.20. Acredita tres pares, OUT1/IN1 desde cero, canal 1, RX CC83 y CC93 y activación del MUTE y LED rojo de CH1 con 127. El defecto comunicado fue RX 117 frente a fader 0. No se encontró una traza física adicional de V0.2 o R02 para atribuir síntomas concretos a esa tablet. Las capturas siguientes son del banco Android sin USB.

Las URL oficiales [manual](https://zoomcorp.com/manuals/l6-es/) y [ayuda](https://zoomcorp.com/help/l6) devolvieron HTTP 403 de nuevo. No se acredita validación directa de la implementación MIDI del fabricante. [PROTOCOL.md](https://github.com/philmillman/zoom-l6-companion/blob/d97fb1498df50ac80d9c4fb1ae49f73d513a94c7/docs/PROTOCOL.md) documenta ingeniería inversa del editor. No equivale a una especificación oficial. Sin cambios de firmware, WebMIDI o servicios externos en la APK.

## Diagnóstico por capa

| Hallazgo de V0.2 o límite observado | Tratamiento R02 |
|---|---|
| El editor requería una acción manual. Una escena borraba valores de mezcla, pero conservaba ajustes potencialmente obsoletos. | En dúplex, 180 ms después de abrir o de un PC de escena, USB 2 inicia identificación y apertura. Un único reintento tras 2,6 s si aún falta el mapa y la sesión anterior terminó. Una lectura manual sigue disponible. El modo solo RX no envía nada. |
| Un mapa o canal distinto descartaba todos los CC tempranos. | Durante el arranque se guarda el último valor por canal y número, hasta 16 × 128 posiciones. Al recibir el primer mapa se reinterpretan los datos de la conexión actual. El cambio no genera TX. Los CC duplicados o fuera de rango se bloquean. |
| Era fácil confundir una lectura de ajustes con una lectura de mezcla. | El mensaje 2A con layout 03 aporta 133 bytes de configuración, no niveles, paneos, MUTE ni estados globales de mezcla. No se conoce en las fuentes contrastadas una consulta completa del mezclador original de serie. El [CC127 de Hacks](https://github.com/derekstavis/zoom-l6-hacks/blob/53140b677bde83db8aaf99cffdb87d41f149726e/patches/midi-sync/README.md) requiere parche y no se usa. |
| Sin identidad o con puerto ocupado. | Se indica el error. Tras agotar la consulta se puede seguir usando la ruta de CC con el perfil disponible. Si se indica CC de fábrica, comprobar el mapa antes de enviar. Si falla solo el listado de archivos se conserva el mapa obtenido. |
| Reconexión con cambio de ID. | Se vuelve a enumerar la L6. Se descartan TX pendientes, notas retenidas y LFO. Se recupera el mapa del dispositivo. Solo cuando Android proporciona serie y coinciden serie, canal y 66 asignaciones se muestran últimos RX guardados al cerrar, marcados con ~. No encienden anillos ni activan interruptores ni se reenvían. Sin serie, lectura o coincidencia, se espera RX real. Un PC invalida el historial. |
| Los selectores y el estado de cada control podían confundirse. | Los nueve bancos eligen localmente la función de los seis encoders. LEVEL y PAN tienen accesos directos. Los interruptores sin dato abren OFF/ON. Un toque en el encoder admite entrada exacta. Las opciones de AUX, modo de pad y grabación usan listas con nombre y confirmación. |
| Controles globales y retornos. | CC109/110 MONO CH3/4, 113/114 USB CH5/6, 117 FX y 119 COMP se resuelven desde el mapa. FX sigue los intervalos de EffectParams.vue. Los pads requieren nota leída. Las escenas solicitan PC 0/1/2 con confirmación. El indicador de escena refleja último PC solicitado o recibido. Sin soporte remoto acreditado para MASTER, monitor, retorno de efectos, TAP, 48 V ni transporte REC. Las representaciones físicas son informativas. |

Los ajustes SysEx siguen limitados a la lista de V0.2. No hay escrituras de parámetros al conectar. Para escribir se exige confirmación, identidad L6 1.20, lectura previa, ACK y lectura posterior. La ausencia de confirmación no garantiza que la mesa no haya aplicado un cambio.

## Verificación reproducible

1. Ejecutar `bash build.sh test`. Se incluyen los bancos anteriores, USB 1 y 2 simultáneos con dobles Android, SysEx fragmentado entre CC, desconexión, callbacks antiguos, ID distinto, mapa no estándar en canal 3, cero, historial y límites de reintento. Los 128 valores de selección FX se contrastan con los umbrales de Companion.
2. Opcional con el checkout local de Companion d97fb14, ejecutar `python3 test/compare_companion.py /ruta/zoom-l6-companion`. Se procesaron nueve mensajes completos y 29 capturas de sonda de L6 original con el decodificador Java. Se revisaron las 66 entradas en cada lectura, canal, tiempos de Delay y Echo, AUX, modos de grabación y pad asignado o no. Los 35 ajustes editables se ensayan con ACK simulado. No se atribuyen estas pruebas al firmware 1.20 físico.
3. Ejecutar `bash build.sh` y luego `bash gui/test.sh` en emulador de prueba sin USB. App studio.l6, versionCode 3, min 23, target 35, sin permisos declarados. Firma de desarrollo común con las APK previas. En el emulador de software no se evalúa latencia de hardware.

## Una sesión física pendiente

1. Con monitorización baja y otros editores cerrados, actualizar V0.2. Conectar USB. Registrar el texto de estado, canal y mapa. En MIDI deben aparecer mensajes de consulta y ninguna ráfaga TX de mezcla.
2. En CH1 mover LEVEL y PAN, cambiar de banco y comparar lectura, anillo y fader. Comprobar MUTE 127/0, un control MONO/USB en tira sin señal, FX y COMP. Restaurar los ajustes. Distinguir valor solicitado de confirmación física.
3. Desenchufar y volver a conectar. Confirmar nueva lectura sin activación de LFO ni restauración por TX. Si aparece ~, mover ese control y comprobar que el valor pasa a RX. Si falla, conservar las líneas SX RX/TX y las etiquetas USB, sin compartir números de serie.

## Resultado gráfico

Banco separado en Android 9 API 28 x86_64, renderizado 1200×720. [Resultado de instrumentación](gui.txt). Los 66 valores de las capturas se inyectan exclusivamente desde el paquete de prueba. Por eso se ve «Sin L6» junto con «RX 66/66». No se incluyen valores demo en el arranque de la aplicación.

| Captura | Criterio |
|---|---|
| [Panel](hardware.png) | Los nueve bancos y los accesos directos PAN y LEVEL cambian la selección sin modificar el valor de CH1. Anillos segmentados y origen central para ganancias de EQ y PAN. |
| [Mezcla](mixer117.png) | Fader CH1 en 117 y MUTE activo en rojo comprobados por píxel. Las seis tiras muestran sus ajustes. MONO y USB tienen zonas táctiles separadas del fader. |
| [Mapa CC](mapa.png) | Cada celda presenta número y valor. Los seis controles globales están en la fila inferior. |
| [Efectos](editor.png) | Delay seleccionado por CC117 con valor 80. Los parámetros detallados siguen desconocidos al no haber lectura de USB 2 en este ensayo. |

Se comprobó por instrumentación que entrar en dúplex programa la lectura, entrar en solo RX no la programa y desconectar limpia el estado activo. Las respuestas de puerto 2 y el cambio de ID se prueban en JVM con dobles. No se midieron latencia USB ni rendimiento gráfico en la tablet del operador.
