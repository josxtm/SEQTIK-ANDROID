# SEQTIK Native Synth · Pilot R2 ARM64

[Descargar R2](SEQTIK-NATIVE-SYNTH-PILOT-R2-arm64.apk) · [SHA256](SEQTIK-NATIVE-SYNTH-PILOT-R2-arm64.apk.sha256) · [Evidencias R2](evidence/r2/) · [Entrega original R1](https://github.com/josxtm/SEQTIK-ANDROID/tree/6c2f2150092a4d46560e41300489ad79b99ef00d/research/sqst-ns-pilot)

El propietario confirmó el funcionamiento general de R1 en la T60 Pro. La validación física específica de R2 está pendiente. R2 se instala como actualización de R1 con el mismo paquete y certificado, versión 2.0-pilot, código 2. El [APK R1](SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk) se conserva intacto. Android no instala ambas versiones simultáneamente.

## Grabación y privacidad

R1 aplicaba FLAG_SECURE a la ventana de Pilot al abrirla. Android oculta esa ventana en capturas y grabaciones. R2 elimina esa instrucción. No se encontraron otros bloqueos visuales en la aplicación. Android o el grabador pueden imponer sus propias restricciones. Al grabar se verán las selecciones, los controles y las métricas.

La aplicación sigue sin permisos Android, red, escritura de audio ni copias de seguridad. El manifiesto mantiene allowAudioPlaybackCapture desactivado y AudioTrack exige ALLOW_CAPTURE_BY_NONE. Un micrófono externo o el del grabador puede captar el altavoz. Desactivar el micrófono y la sincronización de la galería. Las capturas son archivos del sistema, fuera del control del piloto.

## Panel y comprobación en tablet

1. Instalar la actualización. Verificar R2 en el encabezado. Hacer una captura con el selector abierto y otra con el teclado visible.
2. Iniciar una grabación local con el micrófono desactivado. Para comprobar la protección de audio, si hay opción, seleccionar solo audio interno y cerrar las demás fuentes de sonido. Activar a volumen bajo, tocar y cambiar entre ANALOG y DRUM.
3. En ambas orientaciones comprobar que se ve la interfaz, responde el teclado y se leen los ocho campos. Verificar reproducción local y que la grabación no contiene sonido de la aplicación. Mantener el vídeo en la tablet.
4. Detener y capturar la última lectura. Al volver a activar, los campos quedan en blanco con un guion hasta recibir datos nuevos.

| Campo | Lectura |
|---|---|
| CPU del hilo | Media del hilo de audio desde el inicio de la salida |
| Memoria PSS | Memoria proporcional del proceso en MiB |
| DSP p99 | Percentil 99 del tiempo de render de hasta 256 bloques recientes, rojo desde 128/44100 s (≈ 2,902 ms) |
| Underruns | Contador acumulado de AudioTrack, rojo si supera cero |
| Voces | Voces activas frente al máximo global de ocho |
| Cola estimada | Tiempo estimado de la última pulsación hasta su salida de cola, sin medir la latencia acústica |
| Pico | Amplitud absoluta máxima del intervalo |
| Rechazos | Notas rechazadas por el motor desde Activar |

Actualización aproximada cada medio segundo. El formato de texto se calcula en la interfaz. El color del p99 advierte del presupuesto de bloque y por sí solo no demuestra un corte.

## Evidencias y fuentes

Se verificó la base 6c2f2150092a4d46560e41300489ad79b99ef00d y su manifiesto antes de editar. [Auditoría de la APK](evidence/r2/audit.log), [firma](evidence/r2/signature.log) y [tres pruebas Robolectric API 36](evidence/r2/ui.log). Se comprobaron ventana, etiquetas y valores en 960 × 600 y 600 × 960 dp, umbrales, reinicio, 62 identidades, controles y contrato de búfer. Las lecturas de prueba son datos neutros. No hubo ejecución de audio ni ensayo físico.

La biblioteca ARM64 y todos los recursos se reutilizaron byte a byte del paquete R1 firmado. Se mantienen los diez motores y 62 presets sin SAMPLE, GRAIN ni SLICE. No se recompiló el DSP. El sampler PCM permanece independiente. Las pruebas nativas históricas no se repitieron.

Adaptaciones de SEQTIK del 27 de diciembre de 2026 bajo GPL-3.0-only. Felucca © 2026 Leo Kuroshita, Hügelton Instruments. Piloto independiente. Se conservan las licencias y avisos en assets/licenses y [upstream.zip](upstream.zip). Ver el [informe histórico de R1](R1.md) para revisiones, fuentes del motor, dependencias, licencias y reconstrucción del DSP con generate.sh y native.sh. [Contratos y adaptador](../sqst-ns-001/src/) y [catálogo histórico](../sqst-014-codex/discovery/felucca-1.8.4.json).

Para reproducir la actualización visual desde este directorio, usar JDK 21, zip, unzip, Python 3, SDK Android 36 y Build Tools 35.0.0. Definir SDK, KEYSTORE y STOREPASS para la firma propia. Para la prueba virtual se necesitan DEPS y ROBO_SDK según R1.md.

```bash
export PATH="$SDK/build-tools/35.0.0:$PATH"
sha256sum -c SHA256SUMS
bash android.sh --classes
bash ui-test.sh
bash android.sh
```

Para empaquetar un DSP recompilado sustituir, tras unzip en android.sh, out/r2/lib/arm64-v8a/libns.so por out/libns.so. La auditoría de publicación con python3 audit.py exige el certificado experimental de R1 y el motor idéntico. Una firma propia requiere una instalación limpia y cambia el SHA256.
