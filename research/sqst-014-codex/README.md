# SQST-016-R6-FINAL · SEQTIK Sound Lab R6

[APK ARM64](SEQTIK-SOUND-LAB-R6-arm64.apk) · [SHA256](SEQTIK-SOUND-LAB-R6-arm64.apk.sha256) · [Protocolo físico](PROTOCOLO.md) · [Pruebas](evidence/r6/) · [Manifiesto](SHA256SUMS)

## Procedencia y alcance efectivo

Base verificada en la rama research/sqst-016-auto, commit 9e3eb80c2d06343c9de1ce4cedc7be0f4ffe8e7f. Se comprobaron los 62 archivos del manifiesto, la firma y la huella R5 antes de editar. Instalación independiente org.mwave.seqtik.soundlab.r6. Ambos binarios ARM64 son idénticos a R5. El motor y Preview.java se conservan. Se mantiene la protección de pantalla, el servicio privado, la exclusión de copias y la ausencia de permisos de red.

**SQST-015 sigue pendiente.** El propietario confirmó escucha y almacenamiento con R4. No se ha ejecutado R6 en la tablet. La extracción masiva permanece bloqueada en la interfaz y el servicio. La planificación y la biblioteca local están disponibles.

| Capacidad | Evidencia y límite |
|---|---|
| Firma de firmware | Felucca 1.8.4 FWSC original, 610286 bytes, SHA256 fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe. El pin exacto acredita la imagen conocida. El arranque STOCK comprueba el paquete, la LCD y el DMA. Se rechazan otras imágenes. |
| Perfil | [SQST-013B](../sqst-013b-djos/INFORME.md) admite el arranque en frío observado, parte 1 y canal 1 con confirmación humana, salida estéreo. El identificador LCD procede de la evidencia de arranque. No se infieren nombres, bancos ni programas MIDI. |
| Selector | [SQST-008](https://github.com/josxtm/SEQTIK-ANDROID/blob/b527afe3b463fe4a0ad8858fc8e509f317f75bc0/research/catalog-selector/README.md) solo aporta fichas documentales. No acredita órdenes para cambiar de preset. La selección múltiple, todos, ninguno y exclusión se prueban con estados neutros. La APK solo ofrece un estado real por arranque. No hay recorrido físico de varios instrumentos. |
| Extracción | La pantalla principal lanza el piloto 60/64 con tiempos 200/1000/800 ms. Revalida el FWSC, la biblioteca, la receta y los recursos. Se comparan dos capturas de arranques independientes. Los planes avanzados no sustituyen el piloto ni habilitan SQST-015. La aprobación local solo permite recetas manuales individuales. |

## Interfaz y progreso

[Horizontal 1920 × 1200](evidence/r6/horizontal.png) · [Vertical 1200 × 1920](evidence/r6/vertical.png) · [Selección neutra](evidence/r6/seleccion-neutra.png)

Capturas del árbol de vistas Android con gráficos nativos Robolectric API 36. Los datos de capacidad, selección y carpeta son de prueba. Se ocultó el contenido LCD en la vista neutra. Estas capturas no proceden del dispositivo.

La selección de FWSC encadena importación, análisis y consulta local si hay destino. La primera autorización privada vale para la sesión. La LCD requiere reconocimiento porque no hay catálogo ejecutable. En el piloto la barra cuenta cuatro hitos con igual peso, verificación previa, primera toma, segunda toma y confirmación de escritura con marcador. El reloj usa tiempo monotónico. La segunda toma se estima a partir de la primera, sin predecir la duración de la escritura. El estado parcial se calcula contra las claves del plan guardado. El engranaje da acceso a parámetros, diagnóstico, reproducción, diario y modo manual.

## Almacenamiento y recuperación

Ejemplo de rutas relativas a la carpeta interna elegida por SAF. Los nombres entre llaves son variables.

```text
Felucca 1.8.4/LCD1-{estado}/
  N060_V064_{uuid}.wav
  catalogo.json
  _CONTROL/{uuid}/
    catalogo.json
    take-{uuid}.stamps.json
    qa-{uuid}.wav
    qa-{uuid}.stamps.json
    ready-{uuid}.commit
```

El catálogo de preset es un descriptor inmutable. Cada registro adicional contiene receta, identidad de firmware, motor, preset, parámetros, cronología y huellas. Se vuelve a leer y comprobar el conjunto antes de admitirlo. La identidad canónica evita duplicados aunque cambie el nombre del archivo. Cada intento usa un UUID. Un conflicto bloquea la escritura. No se trasladan ni eliminan tomas R4. La biblioteca reconoce también el esquema plano anterior. Las interrupciones pueden dejar archivos sin marcador, que no se ofrecen para escucha. Una vez iniciado el sellado no se cancela la publicación del WAV y su marcador.

Se recorren subcarpetas y se envían páginas de hasta 128 entradas al cliente. Se controla la memoria disponible y se acotan los planes a 256 muestras. No hay límite global de 1024 archivos. El escaneo íntegro consume tiempo proporcional a la biblioteca y continúa sujeto al supervisor del proceso. Permanece el requisito de desactivar cualquier sincronización externa del destino local.

## Verificación virtual y reproducción técnica

Las pruebas cubren la transición importación–análisis–consulta con respuestas de servicio neutras, rechazo de bytes incompatibles, selección y exclusión, estados parciales, duplicados, progreso, parada y conservación del diario, controles manuales, planificación, SAF persistente y revocado, estructura anidada, archivos antiguos, colisiones y más de 1024 entradas. No se ejecutó el FWSC, no se sintetizó audio y no se subieron muestras. El funcionamiento de JNI, calidad sonora, escritura de WAV reales, tiempos, permisos tras reinicio y reproducción final quedan sujetos al protocolo físico.

Con JDK 21, SDK 36, Build Tools 35.0.0, GNU patch, zip, unzip y readelf, definir SDK, KEYSTORE y STOREPASS. Preparar dependencias con gradle -p test deps y apuntar ROBO_SDK al directorio de android-all-16-robolectric-13921718.jar. Una firma distinta cambia la huella.

```sh
bash build.sh --classes &&
bash test/r6.sh &&
bash build.sh &&
bash test.sh --package
```

Resultado de esta entrega en [tests.log](evidence/r6/tests.log), 24 pruebas superadas. [package.log](evidence/r6/package.log) recoge 30 comprobaciones del paquete y el rechazo de una copia alterada. [integrity.log](evidence/r6/integrity.log) recoge la comprobación de las versiones anteriores y de la alineación.
