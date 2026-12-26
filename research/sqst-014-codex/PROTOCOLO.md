> Para SQST-014-R3 aplica las condiciones de privacidad siguientes y usa [el procedimiento, paquete y certificado de R3](README.md). Las referencias de instalación de R2 corresponden únicamente al piloto anterior.

# Prueba local del propietario · Felucca 1.8.4

## Admisión previa

1. Solo FM1-TABLET-REF-001, T60 Pro, producto T60_Pro_EEA, Android API 31 o superior, proceso ARM64 y páginas de 4 o 16 KiB. Comprobar SELinux enforcing, derechos de uso privado, RAM disponible superior a 256 MiB, espacio libre superior a 32 MiB y batería suficiente. Si hay dudas, detenerse.
2. Desactivar sincronización y copias de Documents y de audio, transferencia OEM, duplicación de pantalla y conexión de datos. Comprobar las aplicaciones con acceso a archivos y la salida de audio local. Mantener la carpeta fuera de cualquier sincronización también después de la prueba. El modo avión por sí solo no impide copias posteriores.
3. Verificar la huella del APK R2 y el certificado f7ac22078f3c8d7cc9186ae8b98812234ed4bb636cc4f1a6a44c249bea81cabc. Instalar org.mwave.seqtik.soundlab.r2 sin borrar R1. No ejecutar las dos versiones al mismo tiempo. No conectar el FM-1.
4. Abrir **SEQTIK · Sound Lab R2**. Sin marcar la casilla y sin elegir carpeta, pulsar **Seleccionar FWSC**. Elegir el original Felucca 1.8.4 de Descargas, Documents u otra carpeta interna. Debe mostrar **610286 bytes · SHA-256 correcto**. Un archivo diferente debe fallar antes del arranque. Si el fabricante no muestra el archivo en Recientes, abrir Almacenamiento interno → Download.
5. Marcar la declaración solo tras comprobarla. Analizar sin carpeta. Antes de extraer o abrir biblioteca, pulsar **Carpeta · Documents** y seleccionar o crear exactamente **almacenamiento interno → Documents → SEQTIK-SOUND-LAB**. Una carpeta hermana, SD o proveedor cloud debe fallar. No conceder acceso amplio.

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
