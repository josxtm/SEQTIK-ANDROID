# Prueba local del propietario · Felucca 1.8.4

## Admisión previa

1. Solo FM1-TABLET-REF-001, T60 Pro, producto T60_Pro_EEA, Android API 31 o superior, proceso ARM64 y páginas de 4 o 16 KiB. Comprobar SELinux enforcing, derechos de uso privado, RAM disponible superior a 256 MiB, espacio libre superior a 32 MiB y batería suficiente. Si hay dudas, detenerse.
2. Desactivar sincronización y copias de Documents y de audio, transferencia OEM, duplicación de pantalla y conexión de datos. Comprobar las aplicaciones con acceso a archivos y la salida de audio local. Mantener la carpeta fuera de cualquier sincronización también después de la prueba. El modo avión por sí solo no impide copias posteriores.
3. Verificar el SHA-256 del APK frente al fichero publicado y el certificado con huella ec28b9089058e7d8656433164854e80c4ebc7772d3a325fdc50a4c29aa5026fc. Instalar exclusivamente org.mwave.seqtik.soundlab. No sustituir otros laboratorios. No conectar el FM-1.
4. Abrir en horizontal, marcar la declaración solo tras comprobarla. Seleccionar o crear exactamente **almacenamiento interno → Documents → SEQTIK-SOUND-LAB**. Una carpeta hermana, SD o proveedor cloud debe fallar. No conceder acceso amplio. Seleccionar FWSC local original. Un archivo distinto debe fallar antes del arranque.

## P2 · piloto

1. Pulsar **Analizar Felucca 1.8.4**. Verificar la LCD del firmware y el identificador de estado. Confirmar únicamente si se identifica el preset de arranque y se puede corroborar parte 1 y canal MIDI 1. Ante pantalla de inicio, canal incierto, error o estado distinto, detener el piloto. No asignar PC 0 por defecto.
2. Mantener nota **60**, velocity **64** y gate **1000 ms**. Preparación 200 ms y liberación 800 ms fijas. Pulsar **Extraer dos tomas**. No abandonar la app. Cada toma arranca de cero. Comandos esperados respecto al origen de captura en +48000000 y +288000000 ciclos. Fin a partir de +480000000. No exigir un recuento fijo de muestras a costa de cortar bloques.
3. Abrir **Biblioteca · verificar**. Debe haber una receta seleccionable, dos originales idénticos y sus estampas, sidecar y marcador. Confirmar localmente integridad, cero pérdidas y saturación. Escuchar a volumen bajo. Comprobar ataque, sostenido, cola, estéreo y ausencia de cortes. Intentar la misma receta debe rechazar duplicación. Si falla cualquier control, parar. No enviar WAV, LCD, metadatos, huellas, registros de sonido ni derivados a nadie.
4. Solo si los controles y la escucha pasan, pulsar **Validar piloto escuchado** y confirmar. La aprobación es de sesión. En caso de reinicio, analizar y escuchar de nuevo el piloto ya guardado antes de ampliar.

## Persistencia y fallos

* Antes de una toma de prueba autorizada, comprobar que Cancelar detiene el arranque sin habilitar una toma parcial. En caso de interrupción, reabrir, renovar la declaración y pulsar **Recuperar trabajo**. Si existe un marcador válido se reindexa. Si falta, reanalizar y confirmar el mismo estado y parámetros, luego volver a extraer desde el inicio. **Cerrar diario parcial** solo abandona la referencia al trabajo. No elimina archivos.
* Comprobar rechazo tras revocar el permiso SAF y reautorizar la misma carpeta. Comprobar recuperación tras cerrar la app y, únicamente si el propietario lo autoriza, reinstalar este paquete y reautorizar. No alterar originales ni provocar falta de espacio sobre datos personales. Un marcador truncado o par incompleto debe quedar invisible y provocar revisión. Si se corta durante el sellado decide la relectura.
* Registrar incidencias exclusivamente en la tablet. Para coordinación basta indicar el paso y PASS, BLOCKED o FAIL sin adjuntos ni datos del contenido.

## P3 · solo tras aprobar P2 en la tablet

Mismo preset y tiempos. Ejecutar individualmente 48/64, 48/100, 60/100, 72/64 y 72/100. Las dos tomas 60/64 ya verificadas completan las doce. No hay expansión automática. Detenerse ante el primer fallo o cambio de estado. No habilitar emulación en tiempo real.
