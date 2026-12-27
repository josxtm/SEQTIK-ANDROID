# SQST-017 a SQST-020 · Protocolo único para R7

La prueba queda en manos del propietario en FM1-TABLET-REF-001. R6 continúa instalada como referencia. Las pruebas virtuales no acreditan el resultado físico.

## Preparación

1. Comprobar [huella del APK](SEQTIK-STUDIO-R7-arm64.apk.sha256) y certificado 23b06e3da1b4ed1043e079e49d161591883730f75c21d36561df6f3efa84a218. Instalar org.mwave.seqtik.soundlab.r7 sin desinstalar versiones anteriores. No ejecutar dos laboratorios a la vez.
2. Usar T60_Pro_EEA, ARM64, Android API 31 o superior, páginas de 4 o 16 KiB, SELinux activo, RAM disponible superior a 256 MiB, espacio y batería suficientes. Desactivar sincronización y copias externas, transferencia OEM y duplicación. Mantener el destino excluido también después. Confirmar derechos para el uso privado. No conectar el FM-1. Comenzar con volumen bajo y salida local.
3. Preparar en memoria interna un proyecto propio JSON de SEQTIK Score v2 con dos pistas melódicas, eventos simultáneos, distintas velocidades, silencios y un cambio de tempo. No se precisa un archivo de audio externo. La entrada de Studio es Score v2, no SMF, proyecto nativo v1 ni una referencia web.

## A · Perfil e índice

1. Seleccionar el FWSC original Felucca 1.8.4 y autorizar una carpeta interna en SAF. Se puede consultar la biblioteca histórica en Documents/SEQTIK PCM. Para una prueba nueva se recomienda una subcarpeta local separada. No modificar los archivos de R4–R6.
2. Comprobar arranque de fábrica y ROUT CH1-4. Si la LCD, el proyecto de arranque o la configuración no permiten confirmarlo, detener la identificación. Las etiquetas son valores de fábrica de la fuente. No se presupone que una configuración guardada suene igual. Marcar varias partes debe bloquear Empezar mientras siga pendiente SQST-015.
3. Elegir solo una parte pendiente y pulsar Empezar. Al terminar, abrir ⚙ y escuchar la última toma. Para contrastar cada ruta de manera individual, la nota piloto es 60 para P1 ANALOG ACID, P2 FM6 PAD y P3 LOFI PULSE LD. P4 DRUM KIT usa 36. Velocidad 64, preparación 200 ms, nota 1000 ms, liberación 800 ms. Evaluar ataque, sostenido, cola, ruido, saturación, canales y correspondencia del sonido. Detenerse ante el primer fallo. No validar masivamente a partir de una escucha.
4. En ⚙, verificar la biblioteca. Comprobar que un piloto existente no se repite. Cerrar y abrir de nuevo, elegir la misma carpeta si el permiso ha caducado. Probar Detener antes de sellar en un trabajo autorizado. Al reabrir, el diario recuerda la parte y los parámetros. Usar Recuperar trabajo y volver a confirmar la misma configuración. Una toma sin marcador no se ofrece. El sellado final no se interrumpe. Cerrar diario parcial no borra archivos.
5. Para completar una biblioteca parcial, validar una escucha satisfactoria únicamente para esa parte y esa sesión. Usar el modo manual para añadir una combinación pendiente de nota y velocidad. Verificar de nuevo tras cambios externos. La cola masiva continúa bloqueada.

## B · Studio sin emulador

1. Reiniciar R7 para comprobar la independencia de la composición. Con la carpeta autorizada y la declaración de sesión confirmada, abrir ⚙ → Studio · Score v2 y sampler sin seleccionar FWSC. Abrir el proyecto JSON desde Almacenamiento interno. Si faltan bancos, volver a Sound Lab y pulsar Biblioteca · verificar.
2. Elegir un banco por pista. Una pista sin asignación permanece muda. Probar primero una pista y después las dos, con ganancia baja. La asignación se guarda al pulsar Reproducir pistas. Usar notas cubiertas por el banco. En batería hace falta exactamente la nota solicitada. No existe conversión automática a otras piezas.
3. Comprobar simultaneidad, transposición, dinámica, cambio de tempo, mezcla y cierre de notas. Las muestras son finitas, sin bucle. Comprobar Detener, salida de la pantalla y reapertura del mismo proyecto. Confirmar que no quedan voces y que se recupera el reparto. Comprobar la ausencia de cambios en el JSON y de archivos de audio nuevos durante la composición.
4. Registrar localmente primer avance del cursor de AudioTrack, CPU del hilo, MiB de PCM, underruns, robos y frames limitados. El primer avance no mide latencia acústica. No declarar PASS de latencia, continuidad o fidelidad sin medidas físicas.

Comunicar solo versión, fase, PASS/BLOCKED/FAIL y métricas técnicas autorizadas. Mantener audio, capturas de LCD, metadatos de tomas, proyectos e identificadores privados en la tablet.
