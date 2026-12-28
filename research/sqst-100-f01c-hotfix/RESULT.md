# SQST-100-F01C / R12.1 HOTFIX — recuperación repetida

Base R12 `bb79885c75f8fbc7546236df6ef6a48bd1635cdb`. Dirección: #5 comentario 8161941210; diagnóstico audio previo 8162092602. El propietario confirmó que R12 volvió a sonar tras cerrar y abrir, y después aportó tres capturas de la recuperación repetida (privadas, no publicadas). La primera muestra guardado, otra recuperado con notas, y la tercera proyecto vacío con «Ya existe un proyecto; confirma la sobrescritura». No se acredita causa de la incidencia acústica transitoria y no se modifica ninguna ruta de audio.

## Causa reproducida

1. R12 propone el mismo nombre determinista para el mismo borrador. La primera recuperación crea el .seq; la segunda llega a writeProject(..., false), rechaza destino existente y deja el editor vacío. No supone por sí sola pérdida de la copia.
2. En la recuperación de un borrador de la sesión activa, writeProject invoca manualSaved antes de sustituir el modelo. Si los bytes coinciden con la edición actual, el retiro de borrador de manualSaved elimina precisamente el que se pretende recuperar. Reproducido separadamente por test; no se atribuye sin evidencia a todos los fallos físicos.

## Corrección diferencial

- ProjectBackup: método exclusivo de recuperación de borrador bajo lock compartido; valida proyecto y referencias WAV locales, no genera audio. Si archivo regular previo es idéntico byte a byte, abre sin reescribir. Si distinto, enlace simbólico, sidecar .bak/.new o inválido, nunca sobrescribe. La sugerencia de nombre conserva el original, propone sufijo numérico cuando está ocupado y reutiliza copia numerada idéntica. Se revalida al publicar. Nuevos archivos: staging privado, fsync, relectura, ATOMIC_MOVE sin hardlink, relectura final; limpieza de staging. No se toca la política de sobrescritura manual deliberada.
- Studio / ProjectBackupUi / ProjectManager: recuperación independiente, nombre sugerido coherente, materialización/reapertura primero y cambio de modelo después; sin manualSaved ni retiro de borrador por recuperar. Recientes y ubicación se actualizan; undo/redo y proyecto anterior siguen protegidos por beforeSwitch. Manual Save explícito conserva su política normal. No se alteran límites de cuatro sesiones y dos slots ni se promete retención indefinida o supervivencia a desinstalación.
- No se modifica la GUI salvo texto del diálogo y confirmación de recuperación. DSP, assets, recursos gráficos, Nota Ownership, sampler, Score, Multi, Runtime, AudioTrack, Plan y transporte preservados; 304/304 clases de aplicación ajenas a las cuatro clases fuente modificadas tienen declaraciones/instrucciones DEX equivalentes con nombres simbólicos (normalizando offsets e índices de pool). No se afirma identidad binaria del DEX completo. R11/R12 original diagnóstico anterior: 72/72 clases core equivalentes.

## Resultados

RED sobre Java productivo reconstruido del pin R12 con Robolectric 4.16.1 API36: 2 pruebas, 2 fallos esperados (tempo 137 no reabierto; IOException borrador no regular). GREEN: 16/16 JUnit (2 nuevas y 14 controles acotados de R12/R10/R11); 4/4 controles neutrales de recuperación, 4/4 regresiones P0. El primer intento de compilar el harness ampliado omitió su classpath de fixtures; corregido antes de ejecución. Sin render, DSP, dispositivo físico ni prueba acústica. No se simula evidencia física.

## APK

SEQTIK-STUDIO-GUI-R12.1-arm64.apk: 1.456.836 bytes; SHA256 `405f557bf89ef0e73ecd755b6ba74e25c456312838cfec04aab752ec3f96bd14`. Relectura Drive byte idéntica. Versión QA independiente `org.mwave.seqtik.nativestudio.r121`, code15, name3.0-gui12.1, API31–36, ARM64. Firma v3 comprobada, certificado SHA256 `e232f5e35745a05fd2f3e5c260c36bc1300e3a36f72fa31882127fbf2fcf85b9`; firmante temporal de pruebas eliminado; firmante estable no modificado. 35/35 CRC, 29 entradas assets/res/lib idénticas a R12, PT_LOAD ARM64 16KiB, zipalign PASS, sin permiso INTERNET, allowBackup false. DSP original SHA `09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469`. No audio ni proyectos del propietario almacenados en nube.

## Protocolo físico

Instalar R12.1 junto a R12, no desinstalar. Los borradores de R12 quedan en su sandbox original; transferir proyectos importantes via Copias locales. Crear proyecto nuevo con notas; escuchar teclado y PLAY; esperar «borrador guardado»; cerrar/reabrir, recuperar; comprobar notas y sonido; cerrar/reabrir sin cambios ni Guardar manual, repetir recuperación con nombre sugerido; comprobar que abre la misma copia verificada. Si se edita una copia guardada de forma distinta, el diálogo propone nombre nuevo, o se rechaza colisión explícita. No borrar originales.

**GO_QA_VIRTUAL recuperación repetida**; pendiente validación física específica por Jose. F02 no activada. Coste adicional 0€, sin CODEXJOS/CODEXJAV, workflows, merge, MAIN, cambios de permisos ni nueva infraestructura.
