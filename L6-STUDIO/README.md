# L6 STUDIO · F01–F02

Prototipo nativo Android 6+ (mínimo API 23, objetivo API 35). Perfil de seis tiras ZOOM LiveTrak L6, canal MIDI 1. Funciona sin red, sin WebMIDI, sin servicios externos y sin permisos declarados. No instala firmware ni envía SysEx. SEQTIK queda separado.

## Uso en el banco

1. Baja la monitorización y guarda los ajustes actuales. Conecta la L6 por USB y pulsa **Explorar**. Esta acción cierra la sesión anterior. Anota ID, nombre, índice y dirección. El ID solo identifica la conexión actual.
2. Elige únicamente RX, deja TX desactivado y pulsa **Conectar**. RX lee OUT del dispositivo y TX escribe en IN. Los índices son los que devuelve Android, desde cero. El texto L6[1] de MIDI Scope no determina el índice.
3. Pulsa MUTE de tira 1 en la mesa. Busca los bytes B0 5D 00 y B0 5D 7F. Si faltan, cierra y prueba el siguiente RX. Repite con LEVEL y PAN. El registro muestra paquetes en hexadecimal y CC decodificados en decimal, con lo más reciente arriba. Copia las líneas seleccionando el texto. Se mantienen 100 líneas en memoria y hasta 24 bytes visibles por paquete.
4. Solo con audio controlado, selecciona TX del mismo ID, conecta y prueba MUTE en una tira sin señal. Confirma la polaridad antes de desmutear. Comprueba los indicadores físicos. TX indica entrega a Android y no confirma que la mesa lo haya aplicado. Nunca se envían ajustes al conectar. Los deslizadores indican valores de envío y transmiten al soltar. RX muestra por separado el último valor recibido desde la conexión. Un guion indica valor desconocido.
5. **Simular** ejecuta tres CC locales de la tira elegida, etiquetados SIM. No accede a los puertos. Al salir a segundo plano se cierra la sesión.

## F01 · Auditoría y evidencia

Evidencia aportada por el operador, anterior a esta APK. ZOOM L6 con firmware 1.20, Android detecta tres puertos MIDI, MIDI Scope recibe en L6[1] por el canal 1 CC93 con 0 y 127 y CC de encoders sin numeración especificada. El fallo de Companion en Chrome fue comunicado sin traza. La causa no está determinada.

| Fuente auditada y revisión | Licencia y decisión |
|---|---|
| [philmillman/zoom-l6-companion](https://github.com/philmillman/zoom-l6-companion/tree/d97fb1498df50ac80d9c4fb1ae49f73d513a94c7) | LICENSE MIT, © 2025 philmillman. Tabla de src/config/midiConfig.ts adaptada a Java en core/L6.java. Aviso íntegro en assets/Companion-MIT.txt y dentro del APK. No se portan Vue, dependencias ni capa web. |
| [l6desk/l6desk](https://github.com/l6desk/l6desk/tree/b4763a2da44f0dabdf6e16dfbe9f0632f79e121b) | LICENSE GNU GPL v3. README y AndroidMidiTransport.kt describen L6max y apertura de pares IN/OUT. Referencia técnica sin copiar código, recursos ni puente de red. Aquí se seleccionan ambos sentidos de forma independiente. |
| [derekstavis/zoom-l6-hacks](https://github.com/derekstavis/zoom-l6-hacks/tree/53140b677bde83db8aaf99cffdb87d41f149726e) | NOTICE.md y Cargo.toml indican GPL-3.0-or-later para originales, modelo QEMU GPL-2.0-or-later e iconos con avisos propios. docs/firmware/protocols/mixer-midi.md documenta L6max, LEVEL 0x51 y sincronización mediante parche. Sin reutilización de código, parches ni activos. |

Alcance de la revisión limitado al código y documentos citados. El aviso MIT cubre la adaptación indicada. No se asigna licencia general al proyecto sin decisión del titular.

| CC decimal de referencia | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---:|---:|---:|---:|---:|---:|
| MUTE |93|94|95|102|103|104|
| LEVEL |83|84|85|86|87|88|
| PAN |73|74|75|76|77|78|

MUTE usa 127 para silenciar y 0 para abrir como hipótesis de prueba. LEVEL y PAN usan 0–127, con centro de PAN propuesto en 64. Solo CC93 y sus dos valores tienen respaldo físico comunicado. El resto depende del mapa real configurado.

## F02 · Arquitectura y verificación

- **core/L6.java** contiene el perfil y un decodificador Java independiente. Conserva estado entre paquetes, admite running status e ignora mensajes ajenos a CC. No genera eco.
- **android/MidiEngine.java** encapsula MidiManager para USB MIDI de bytes, callbacks, apertura asíncrona, cierre y descarte de eventos obsoletos. Usa la API clásica para compatibilidad desde Android 6. No admite UMP.
- **android/MainActivity.java** presenta controles, selección y diagnóstico. Una futura integración podría extraer core como biblioteca Java y adaptar Events al ciclo de vida de SEQTIK. No hay dependencia de ese proyecto.
- **test/** incluye el banco JVM y dobles de Android que se excluyen del APK. Los callbacks simulados son síncronos. No miden latencia, pérdidas, concurrencia real ni rendimiento gráfico.

### Resultados reproducibles

Con JDK 21, Bash y zip, ejecutar `bash build.sh test`. Para compilar sin red, disponer del SDK local con plataforma 35 y Build Tools 35.0.0, definir ANDROID_HOME y ejecutar `bash build.sh`. También se admiten BT (directorio de herramientas) y API (ruta a android.jar). La firma local de prueba se genera en build/debug.p12 y no se distribuye. Otra clave produce otra firma y otro hash.

| Verificación | Resultado |
|---|---|
| JVM, perfil | Pasaron 1.548 vectores TX/RX de seis tiras, flujo fragmentado con offset, tiempo real, running status, canal 16, descarte de otros mensajes y cinco entradas inválidas. |
| JVM, motor con dobles | Pasaron 12 extremos de dos dispositivos homónimos, rechazo de IDs cruzados, RX solo, TX/RX con índices diferentes, ausencia de TX inicial, retirada, RX obsoleto, puerto ocupado y apertura tras cierre. |
| APK 0.1.0 de prueba | Compilada con API 35. apksigner valida v1/v2/v3. aapt informa paquete studio.l6, sin uses-permission. SHA-256 en SHA256SUMS. |
| Android real o emulado | Pendiente. No se ha ejecutado la interfaz ni el servicio MIDI real. |

### Acta física pendiente

Registrar modelo Android, versión, firmware, cable, ID e índices OUT/IN, bytes RX/TX, acción física y resultado por tira. Para aceptar el banco, verificar las seis tiras sin cambios en tiras vecinas, reconectar el USB, probar un puerto ocupado, pasar a segundo plano y repetir sin conexión de red. Verificar que la sesión no retransmite RX ni restaura valores al abrir. Restaurar los ajustes anotados.
