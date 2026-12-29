# L6 STUDIO R08 · frontal Hardware

- Base R07: `0f1db5a95f4688388be444ab5a6194d09bf06d89`.
- Alcance: `L6-STUDIO` únicamente; sin modificar SEQTIK STUDIO, firmware, permisos, workflows ni main.
- [APK experimental](../../entrega/L6-STUDIO-R08.apk) · [SHA256](../../SHA256SUMS) · [Diseño](DESIGN.md) · [Compilación y regresiones JVM](build.txt) · [GUI virtual](robo.txt) · [Firma y CRC](apk.txt) · [Incidencias de prueba](TEST-NOTES.md).
- Referencias gráficas: foto de la unidad del propietario y esquema frontal oficial del [manual ZOOM LiveTrak L6](https://zoomcorp.com/media/documents/S_L6.pdf). No se redistribuyen los originales aportados.
- Frontal antracita original, entradas físicas en dos niveles, seis tiras, zona azul de selección, botones activos rojo suave y encoders naranja según valor MIDI. Accesos rápidos LEVEL/PAN siguen siendo selección local, no confirmación del LED remoto.
- Las entradas, 48V, señal de canal, MASTER, MONITOR, retorno EFX, PAD global, POWER y RECORDER no inventan estados ni transmiten. Vúmetro MASTER sin datos N/D, sin nivel ficticio. TAP LOCAL explícito.
- Identidad independiente `studio.l6.r08` versionCode 10 / 0.8.0, minSDK23, target35, universal Java sin bibliotecas ABI. Certificado experimental nuevo; instalar junto con R07. No elimina R07 ni migra automáticamente sus preferencias. No se publica clave privada.

## Evidencias de interfaz ejecutada
Los PNG son Canvas de la Activity real bajo Robolectric Android API 35 (motor gráfico nativo), no imagen generada por IA ni captura de un dispositivo físico.
- [1920 × 1200, sin conexión](hardware-desconectado-1920.png)
- [1200 × 720, sin conexión](hardware-desconectado-1200.png)
- [960 × 540, sin conexión](hardware-desconectado-960.png)
- [RX sintético para comprobar LED y arco naranja](hardware-rx-sintetico.png)
- [Controles con datos de control sintético](hardware-controles-sinteticos.png)

## Matriz de verificación
| Requisito | Evidencia |
|---|---|
| 9 bancos, 54 asignaciones y encoders | Android MotionEvent, callbacks y checks, más JVM 108 rutas RX/TX |
| MUTE, MONO/USB, COMP, FX/escenas | Controles Android y modelo de prueba; escena confirma/cancela |
| Pads y gestos | Banco R07 ejecutado sobre tres vistas con 12 pares On/Off/cancel y 192 pares neutral |
| MIXER/EDITOR/LFO | Núcleo y código de vistas idénticos; regresiones JVM y 48 gestos Mixer y escenas/Editor |
| Dispositivos físicos / USB MIDI | NO EJECUTADO; Robolectric carece de servicio MIDI, no hay L6 conectada |
| Medidores y físicos | N/D inactivo; tap sin modificación ni salida; no se atribuye retorno |
| APK | Compilada, firmada, CRC y zipalign verificados; sin permisos, sin recursos remotos |

## Prueba física breve
Instala R08 sin desinstalar R07. Conecta solo Zoom L6; selecciona puerto RX/TX conocido. Con monitorización baja comprueba 1) girar un encoder físico y seguir CC, 2) arrastre y pulsación prolongada del virtual, 3) MUTE/FX, 4) pad conocido, MIXER y EDITOR. Comparar LED y acción reales. No se requiere modificar firmware ni guardar escena.

Dictamen: GO virtual para entregar APK experimental; validación física RX/TX pendiente.

Resultado final: 8/8 suites JVM, 4/4 casos GUI Robolectric (API35), contrato estático aprobado; 9/9 APK archivadas verificadas.
