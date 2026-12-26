# SQST-014 · SOUND LAB LOCAL R1

**GO para instalar y probar exclusivamente en FM1-TABLET-REF-001. Validación física pendiente.** No se ha ejecutado Android, el firmware, captura, escucha ni lote de 12. Coste adicional 0 €. [Protocolo del propietario](PROTOCOLO.md).

[APK ARM64](SEQTIK-SOUND-LAB-R1-arm64.apk) · [SHA-256](SEQTIK-SOUND-LAB-R1-arm64.apk.sha256) · [compilación](evidence/build.log) · [pruebas](evidence/test.log) · [ELF](evidence/elf.txt) · [control negativo](evidence/tamper.log).

Base exacta 76fe1daa960e77c8ff3ae9a3062afff895c3a482, rama research/sqst-014-codex. Leído el expediente SQST-013B y verificadas sus 18 huellas. Nuevo paquete org.mwave.seqtik.soundlab, API 31–35 (mínima 31, target 35), firma piloto RSA 3072 v3. La clave experimental permanece fuera de Git. Las futuras actualizaciones requieren la misma clave o reinstalación con reautorización SAF. H16, PERF011 y los módulos previos permanecen intactos.

## Qué hace la aplicación

* La tablet importa en memoria el documento interno seleccionado y verifica los 610286 bytes y la huella Felucca 1.8.4 fijada por DOTJOS. El FWSC no se distribuye. Se comprueba también el binario nativo instalado.
* El script extrae exclusivamente los tres crates del commit MIT 6aa022580b3f264b58ff60a73896436c0775c5e8 de fm1-emu. Reutiliza el workspace y lock de SQST-DJ-003 y la configuración sin native_jit de PERF011. Compila offline.rs de DOTJOS sin modificar y enlaza un puente JNI específico. Machine::from_package arranca con flash propia del paquete, sin banco externo ni estado guardado. Un solo intérprete simultáneo, reloj de 240 MHz. Arranque hasta la primera frontera run(20000) a partir de 720 millones de ciclos. Descarta exclusivamente el arranque previo al piloto.
* Selector manual limitado al preset de arranque. La LCD 240×240, revisión, ciclos y contadores forman el testigo local. LCD1 identifica esa observación, no es un número de programa ni una identificación automática de banco. El propietario debe reconocer inequívocamente preset, parte y canal. En cada arranque nuevo se cotejan flash y testigo antes de MIDI. No se afirma igualdad bit a bit de toda la RAM del invitado.
* Dos arranques independientes por receta. MIDI programado por ciclos. Se conservan las ventanas DMA y muestras i16 intercaladas, sin relleno ni normalización. Los tiempos de comando difieren del ataque acústico por UART y procesamiento. El WAV usa 44118 Hz y el JSON conserva 750000/17 Hz. AudioTrack reproduce una toma verificada mediante interpolación lineal con fase racional absoluta al reloj de salida. No hay Machine.run durante la escucha.
* Servicio privado :offline, exclusión entre procesos por FileLock, una operación por vez, límite de 180 s por toma con temporizador del hilo principal del servicio y límite interno del adaptador. Cancelar termina el proceso antes del sellado. Al iniciarse el marcador ya es tarde. El supervisor de la actividad observa desconexión. La respuesta frente a bloqueo total del proceso o suspensión de Android queda por medir.
* Controlador SAF Java específico de R1 que integra directamente SoundContract.java y CommitIndex.java de DOTJOS. Adapta los candidatos Kotlin a escrituras acotadas en memoria, hasta 661770 frames por toma. Valida autoridad, firma, árbol, volumen y permisos persistentes. Sin permiso INTERNET, permisos amplios, cliente de red, exportación, captura de playback ni copias de aplicación cloud/D2D. La exclusión de sincronización ajena y SELinux requieren comprobación personal. La identidad usa producto, ABI, página y declaración del propietario, sin atestación criptográfica del dispositivo.
* Intentos UUID, cierre con sync y relectura. take-* y qa-* conservan originales y estampas, incluido testigo LCD local. Se exige igualdad de PCM y estampas excluyendo tiempo de pared. Sello ready-*.commit al final. Verificación de cabecera, tamaño, contador de frames, cadencia de 5440 ciclos/frame, hashes, cronología y regeneración canónica del sidecar antes de escuchar. Las dos copias deben seguir presentes. Los hashes detectan corrupción accidental, no autentican frente a terceros con escritura. Límite de 1024 entradas y 2 MiB de estampas por toma. Un conflicto bloquea la receta y nuevas publicaciones hasta revisión.
* Quality PASS es el filtro automático de R1, con cero rails, pico durante nota superior a 32 y al doble del fondo previo y sin fallos de motor durante la toma. La escucha y revisión humana son adicionales. No se infieren ataque, punto de liberación ni loop. Cualquier divergencia queda sin publicar en la biblioteca. Los marcadores incompletos no habilitan reproducción. No se borran parciales. Recuperar reconstruye el índice y restaura parámetros del trabajo, con confirmación y reinicio completo si falta el marcador.

## Evidencia y límites

| Comprobación | Resultado |
|---|---|
| Compilar Rust Android, JNI, Java, DEX y paquete | PASS, avisos del núcleo upstream y compilador Java registrados |
| Pruebas JVM nuevas de admisión, identidad, piloto, cadencia y fase | 26 PASS |
| Inspección APK, DEX, ELF, inventario, exclusiones y enlace | 17 PASS |
| zipalign, SHA-256, firma y rechazo de copia alterada | PASS |
| SAF real, CPU/RAM, arranque, cancelación, calidad, escucha, persistencia y reinstalación | Pendientes de la tablet |
| P2 y P3 | 0 tomas. P3 bloqueada hasta revisión humana de P2 |

Las 73 pruebas históricas no se han repetido. No se han generado datos sonoros ni distribuido firmware. La validación es de compilación y lógica neutral. No certifica una sesión Android real.

## Recompilación Linux x86-64

Se usaron OpenJDK 21.0.13 con módulo jdk.compiler, Rust 1.100.1 con std aarch64-linux-android, Android SDK Platform 35 r02, Build Tools 35.0.0 y NDK r27c 27.2.12479018. Se requieren git, bash, zip, tar y Python 3. SDK apunta al directorio con las carpetas descomprimidas android-15 (Build Tools), android-35 (plataforma) y android-ndk-r27c. EMU es el checkout Git de https://github.com/joakimeriksson/fm1-emu con el pin citado. No ejecutar el firmware para compilar.

Desde research/sqst-014-codex, usar una clave piloto propia fuera del repositorio. El alias pilot permite reproducir también la comprobación de inventario.

```bash
export SDK=/ruta/sdk EMU=/ruta/fm1-emu KEYSTORE=/ruta/privada/pilot.jks
read -rs STOREPASS
export STOREPASS
keytool -genkeypair -keystore "$KEYSTORE" -storepass:env STOREPASS -keypass:env STOREPASS \
  -keyalg RSA -keysize 3072 -validity 3650 -alias pilot -dname "CN=SEQTIK Sound Lab R1 Experimental"
bash build.sh
bash test.sh
unset STOREPASS
```

Hacerlo en una copia de trabajo separada. El build reemplaza la APK y su huella en esa copia. Otra clave, versión de herramientas o marcas de tiempo cambian el SHA. Para verificar la entrega original, ejecutar antes de recompilar `sha256sum -c SHA256SUMS` y `apksigner verify --verbose --print-certs SEQTIK-SOUND-LAB-R1-arm64.apk`.
