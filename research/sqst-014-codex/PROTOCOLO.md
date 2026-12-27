# R6 · prueba física de Sound Lab en la tablet del propietario

## Antes de empezar

1. Reservar la FM1-TABLET-REF-001, T60 Pro con producto T60_Pro_EEA, ARM64, API 31 o superior, páginas de 4 o 16 KiB, SELinux activo, RAM disponible superior a 256 MiB, batería y espacio suficientes. Comprobar derechos de uso privado. No conectar el FM-1.
2. Desactivar datos, sincronización de carpetas y audio, copias, transferencia OEM y duplicación. Mantener el destino excluido de sincronización en el futuro. Android puede dar acceso a otras aplicaciones por separado. Utilizar solo salida de audio local y empezar a volumen bajo.
3. Verificar el [SHA256](SEQTIK-SOUND-LAB-R6-arm64.apk.sha256) y el certificado 23b06e3da1b4ed1043e079e49d161591883730f75c21d36561df6f3efa84a218. Instalar org.mwave.seqtik.soundlab.r6 junto a R4 y R5. No ejecutar varias versiones a la vez.

## Tres acciones principales

1. **Seleccionar firmware**. Confirmar una vez las condiciones locales de la sesión. Abrir el FWSC original Felucca 1.8.4 desde la memoria interna. Esperar la comprobación y el análisis. Si falla la huella o el arranque, detener la prueba. No intentar identificar otros bancos por semejanza.
2. **Seleccionar carpeta**. Elegir o crear una carpeta local en SAF, por ejemplo Documents/SEQTIK PCM. Conceder lectura y escritura. Mantener la app en primer plano. Comprobar la ruta, el estado del piloto y la adaptación al girar la tablet. Si el piloto ya existe, comprobar que no se repite y pasar directamente a la escucha. Para comprobar una creación nueva sin tocar la biblioteca histórica se puede elegir otra carpeta vacía local.
3. **Empezar**. Seleccionar el estado observado y confirmar en la LCD que corresponde a la parte 1 y el canal MIDI 1. Ante dudas, pantalla de inicio o canal incierto, detenerse. La aplicación no conoce el nombre comercial del preset. El piloto usa la nota MIDI 60, velocidad 64, preparación 200 ms, nota 1000 ms y liberación 800 ms. La extracción es silenciosa y hace dos tomas desde cero. Esperar al sellado. No interpretar el avance como tiempo musical.

## Escucha, integridad y recuperación

* Abrir ⚙ y pulsar **Escuchar última toma válida**, o **Biblioteca · verificar**, elegir una receta y **Escuchar selección**. Comprobar ataque, sostenido, cola, estéreo, ausencia de cortes y saturación. Verificar que se conserva el original anterior. El botón de validación manual conserva la autorización de sesión para recetas individuales. No certifica SQST-015.
* En una prueba autorizada, pulsar **Detener** antes del sellado. Si ya empezó el sellado, esperar su verificación. Al volver, reabrir el firmware y la misma carpeta. El escaneo reconoce los trabajos completos. En ⚙, **Recuperar trabajo** recupera los parámetros. Si falta el marcador, reanalizar y confirmar el mismo estado antes de reiniciar desde cero. **Cerrar diario parcial** solo abandona la referencia. No borrar archivos, tampoco los parciales.
* Cerrar y abrir R6 para verificar que recuerda el destino. Si se revoca el permiso, volver a elegir la carpeta. La pantalla privada puede salir negra en grabaciones. Para consultar el resultado técnico usar ⚙ y **Diagnóstico visible**.
* En ⚙, **Auto · configurar y calcular** permite preparar un plan. Valores iniciales 48–72, paso 12, velocidades 64 y 100, tiempos 200/1000/800 ms. El rango permite notas 0–127, paso y velocidades 1–127, preparación 200–1000 ms, nota 100–4000 ms y liberación 200–8000 ms. Máximo 256 combinaciones por plan. El canal 1 permanece fijo. La estimación de la cola es orientativa. **Iniciar / reanudar cola** debe permanecer bloqueado hasta una versión autorizada tras SQST-015.

Comunicar solo versión, paso y resultado. Mantener en la tablet WAV, LCD, metadatos, identificadores, huellas de tomas y registros privados. Parar ante discrepancias.
