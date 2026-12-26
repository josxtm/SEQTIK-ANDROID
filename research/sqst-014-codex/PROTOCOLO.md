# Sound Lab R5 · Prueba local del propietario · Felucca 1.8.4

## Admisión previa

1. Solo FM1-TABLET-REF-001, T60 Pro, producto T60_Pro_EEA, Android API 31 o superior, proceso ARM64 y páginas de 4 o 16 KiB. Comprobar SELinux enforcing, derechos de uso privado, RAM disponible superior a 256 MiB, espacio libre superior a 32 MiB y batería suficiente. Si hay dudas, detenerse.
2. Desactivar sincronización y copias de la carpeta elegida y de audio, transferencia OEM, duplicación de pantalla y conexión de datos. Comprobar las aplicaciones con acceso a archivos y la salida de audio local. Mantener la carpeta fuera de cualquier sincronización también después de la prueba. El modo avión por sí solo no impide copias posteriores.
3. Verificar la huella del APK R5 y el certificado 23b06e3da1b4ed1043e079e49d161591883730f75c21d36561df6f3efa84a218. Instalar org.mwave.seqtik.soundlab.r5 sin borrar R1, R2, R3 ni R4. No ejecutar varias versiones al mismo tiempo. No conectar el FM-1.
4. Abrir **SEQTIK · Sound Lab R5**. Sin marcar la casilla y sin elegir carpeta, pulsar **Seleccionar FWSC**. Elegir el original Felucca 1.8.4 de Descargas, Documents u otra carpeta interna. Debe mostrar **610286 bytes · SHA-256 correcto**. Un archivo diferente debe fallar antes del arranque. Si el fabricante no muestra el archivo en Recientes, abrir Almacenamiento interno → Download.
5. Marcar la declaración solo tras comprobarla. Se puede analizar sin carpeta.

## Elegir y cambiar el destino

1. Pulsar **Elegir / cambiar carpeta**. En el almacenamiento interno, abrir una carpeta existente o crear una con el nombre que se prefiera. Por ejemplo, **Documents/SEQTIK PCM**. Elegir **Usar esta carpeta** y permitir lectura y escritura. R5 requiere su propia autorización. No se admiten SD, nube ni proveedores remotos. Android puede bloquear la raíz del volumen, la raíz de Descargas y directorios protegidos. En ese caso elegir una subcarpeta permitida.
2. Comprobar la ruta visible y el mensaje **lectura y escritura**. Cerrar y volver a abrir R5 para comprobar que conserva el destino. Si se revoca el permiso, se borra o se mueve la carpeta, volver a elegir el destino. La indicación acredita permisos y capacidad declarada de creación. Cada archivo se comprueba al escribir y releer.
3. Sin trabajo ni escucha activos, cambiar de carpeta con el mismo botón. Cancelar el selector conserva la anterior. Cambiar no traslada ni borra archivos. Cada carpeta tiene su propio diario. Para recuperar un trabajo, volver a su carpeta y pulsar **Recuperar trabajo**. Usar **Biblioteca · verificar** para volver a listar las tomas.

## P2 · piloto

1. Pulsar **Analizar Felucca 1.8.4**. Verificar la LCD del firmware y el identificador de estado. Confirmar únicamente si se identifica el preset de arranque y se puede corroborar parte 1 y canal MIDI 1. Ante pantalla de inicio, canal incierto, error o estado distinto, detener el piloto. No asignar PC 0 por defecto.
2. Mantener nota **60**, velocity **64** y gate **1000 ms**. Preparación 200 ms y liberación 800 ms fijas. Antes de extraer, verificar la biblioteca y escuchar el piloto existente si ya está guardado. Solo si falta el piloto y se autoriza su captura manual, pulsar **Extraer dos tomas**. No abandonar la app. Cada toma arranca de cero. Comandos esperados respecto al origen de captura en +48000000 y +288000000 ciclos. Fin a partir de +480000000. No exigir un recuento fijo de muestras a costa de cortar bloques.
3. Abrir **Biblioteca · verificar**. Debe haber una receta seleccionable, dos originales idénticos y sus estampas, sidecar y marcador. Confirmar localmente integridad, cero pérdidas y saturación. Escuchar a volumen bajo. Comprobar ataque, sostenido, cola, estéreo y ausencia de cortes. Intentar la misma receta debe rechazar duplicación. Si falla cualquier control, parar. No enviar WAV, LCD, metadatos, huellas, registros de sonido ni derivados a nadie.
4. Solo si los controles y la escucha pasan, pulsar **Validar piloto escuchado** y confirmar. La aprobación es de sesión. En caso de reinicio, analizar y escuchar de nuevo el piloto ya guardado antes de ampliar.

## Persistencia y fallos

* Antes de una toma de prueba autorizada, comprobar que Cancelar detiene el arranque sin habilitar una toma parcial. En caso de interrupción, reabrir, renovar la declaración y pulsar **Recuperar trabajo**. Si existe un marcador válido se reindexa. Si falta, reanalizar y confirmar el mismo estado y parámetros, luego volver a extraer desde el inicio. **Cerrar diario parcial** solo abandona la referencia al trabajo. No elimina archivos.
* Comprobar rechazo tras revocar el permiso SAF y reautorizar la misma carpeta. Comprobar recuperación tras cerrar la app y, únicamente si el propietario lo autoriza, reinstalar este paquete y reautorizar. No alterar originales ni provocar falta de espacio sobre datos personales. Un marcador truncado o par incompleto debe quedar invisible y provocar revisión. Si se corta durante el sellado decide la relectura.
* Registrar incidencias exclusivamente en la tablet. Para coordinación basta indicar el paso y PASS, BLOCKED o FAIL sin adjuntos ni datos del contenido.

## SQST-016 · planificación local

La escucha y el guardado en SEQTIK PCM comunicados por el propietario corresponden a R4. La validación completa SQST-015 sigue pendiente. R5 permite planificar. **Iniciar / reanudar cola** queda bloqueado incluso tras validar una escucha manual. Se requerirá una versión habilitada después de SQST-015.

1. Abrir la carpeta local mediante SAF y pulsar **Biblioteca · verificar**. Elegir una entrada y pulsar **Escuchar selección** para revisar un WAV. El orden corresponde a firmware, identidad LCD confirmada, nota y velocidad. No renombrar ni mover los originales.
2. En **Auto · configurar y calcular**, indicar inicio y límite final MIDI de 0 a 127, paso positivo en semitonos y velocidades de 1 a 127 separadas por comas. Por ejemplo, 48 a 72 con paso 12 y velocidades 64,100 da seis muestras. Si el paso no alcanza exactamente el límite, se usa la última nota inferior.
3. Elegir preparación de 200 a 1000 ms, nota de 100 a 4000 ms y liberación de 200 a 8000 ms. **Calcular antes de verificar** muestra el máximo previsto. La reserva incluye dos tomas y archivos de control. El tiempo es orientativo y excluye verificación y almacenamiento.
4. Con preset confirmado y carpeta autorizada, pulsar **Guardar y verificar**. El recuento descuenta las recetas con marcador válido. Comprobar el resultado y los avisos de espacio o conflicto. Se guarda un único plan por carpeta. Para sustituirlo, usar **Cancelar cola**, que conserva todos los archivos.
5. Tras una interrupción, abrir la misma carpeta, reanalizar y confirmar el mismo preset. Volver a **Auto** y guardar el mismo plan para recalcular. En el flujo de ejecución la pausa espera al final de la muestra. Cancelar detiene la cola y conserva cualquier sellado ya iniciado. Al reanudar se verifican los marcadores y se reinician desde cero las muestras incompletas. No se inicia trabajo en segundo plano.
