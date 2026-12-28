# SQST-100-F00C · DOTJOS · 28/12/2026

**GO preparación técnica y método sin costes / NO GO APK QA1, custodia real y F01B funcional.**
Base exacta F00B f798227232b90567f011a8a75a7befff3e56bdfa. R7 2789b3b4cc5640c642d416082ce8f88ab63bbb9c conserva su instalación e identidad. El propietario confirma que solo hay proyectos de prueba. Ningún proyecto real, audio, secreto, APK ni clave creados. No se repiten los 51 controles F00B.

## A. Infraestructura y método observado

- GitHub connector: repo josxtm/SEQTIK-ANDROID **public**; acceso pull/push/admin reportado. HTTP API pública: seis workflows registrados active; listado de archivos .github/workflows en main HTTP404 y árbol candidato F00B sin workflows. Registro activo histórico no demuestra que exista un workflow QA1 despachable. 
- [Runner histórico SEQTIK](https://github.com/josxtm/SEQTIK-ANDROID/actions/runs/48780664643): 3 jobs success, ubuntu-24.04, build y emuladores API35 y API31. [Runner FM1 actual](https://github.com/josxtm/FM1-USB-MULTIBOOT-/actions/runs/52221079015): provision success, ubuntu-22.04. Evidencia histórica, no ejecución nueva.
- [GitHub billing](https://docs.github.com/en/actions/concepts/billing-and-usage): runners estándar hosted gratuitos en repos públicos; [runner labels](https://docs.github.com/en/actions/reference/runners/github-hosted-runners). Larger runners facturables incluso public. No se ejecutó workflow, no se contrataron servicios, 0 EUR adicionales incurridos. Para una campaña futura, limitar a estándar ubuntu-24.04, sin larger runners, APIs pagadas, imagen custom, overage/cache de pago ni storage no acreditado.
- Configuración privada no acreditable: API sin autenticación CLI (gh auth status no login) devuelve 401 para actions/permissions, actions/runners, actions/secrets y billing. Browser sin sesión: settings/billing HTTP404 con Sign in. Connector de repo no expone billing, secrets o settings. No se accedió a valores secretos ni se tocó facturación/permisos. Quota personal exacta NOT_VERIFIED; no nuevos workflows. El eventual build local sin CI no necesita facturación GitHub.
- Prácticas estudiadas: [r0adkll/sign-android-release](https://github.com/r0adkll/sign-android-release) y [xcomps RELEASE](https://github.com/DanielDe8/xcomps/blob/main/RELEASE.md) muestran keystore persistente y almacenamiento en secrets; [OpenWrist](https://github.com/datend3nker/OpenWrist/blob/main/docs/decisions/0007-signing-key-and-stores.md) guarda clave offline y respaldo; [apksigcopier](https://github.com/obfusk/apksigcopier) verifica reproducibilidad sin ceder clave, no firma APK nuevas. No instalar/copiar esos paquetes. [GitHub Secrets](https://docs.github.com/en/actions/concepts/security/secrets), [riesgo de runners](https://docs.github.com/en/actions/concepts/security/compromised-runners), [Android signing](https://developer.android.com/studio/publish/app-signing), [16KiB](https://developer.android.com/guide/practices/page-sizes).
- Decisión: compilación reproducible sin claves, firma por propietario en host local persistente offline. Futuro CI podrá automatizar firma con ambiente específicamente autorizado/restringido a refs revisadas y herramientas verificadas; no secrets globales en un repo público sin verificar controles. Base64 NO es cifrado; nunca guardar como texto en Git. No usar secrets como única copia; GitHub no es un sistema de recuperación de claves. No introducir el firmante a un proceso que ejecuta código de PR no revisado. Si se autoriza este camino más adelante, el propietario configura secretos dedicados por UI segura con PKCS12 base64 y contraseña separada, desde copia local recuperada; no por chat, no se cambia policy aquí.

## B. Implementación reproducible

`qa_release.py` (Python 3.11+, JDK keytool) ofrece modalidad custody interactiva: primera creación única 3072 RSA PKCS12 si se indica --create, rechaza archivo/backup existentes; si ya existe se omite --create. Copia exclusiva, SHA y tamaño, rechazo de colisión, exportación DER pública y uso real de clave mediante CSR desde ambas copias. Solicita declaración de medio separado y no sincronizado. Solo entrega pública certificate.der y custody.json; el recibo es una declaración de custodia + resultado local, no una atestación remota del medio. No se genera clave durante esta misión. El entorno cloud vuelve a conectar pero no acredita retención segura/recuperación del firmante, y no hay PC propietario conectado. No custodiar allí la clave.
 
 `qa_release.py verify` comprueba pin DER registrado, recibo, apksigner v2/v3 verdadero y un firmante, versión ascendente, paquete/ABI/SDK, no INTERNET, zipalign -P 16, CRC/nombres únicos, libns.so exacto, ELF64 LOAD 16KiB, 10 PNG icono idénticos y recurso adaptativo presente. El XML adaptativo y flags de privacidad se revisarán contra manifest compilado. El pin debe inscribirse con Dirección en registro versionado antes del build, no aceptar un pin elegido por el propio APK.
 
 `AndroidManifest.qa1.xml` idéntico al candidato F00B; `build-qa1-unsigned.sh` ruta de preparación CI/local sin firma, respeta los recursos y código de F00B, exige pin público/recibo y aprobación coste cero antes de compilar; utiliza build-r7.sh --classes (no firma) y reempaquetado del DSP ya auditado. No ejecutado build completo: no hay firmante admitido; SDK completo y dependencias de build verificadas pendientes. No se publica APK no firmada como instalable. 
   
 9/9 pruebas de funciones neutrales en Python normal y 9/9 optimizado (mismos casos, no 18 independientes). Copia usa texto opaco, recibo/logs sintéticos, ELF header artificial; ninguna clave ni WAV generado. Control de payload REAL R7: SHA original, ZIP 35 entradas CRC, único DSP original ARM64, 4 PT_LOAD a 16384, 10 PNG idénticos. No afirmar firma QA, compatibilidad física 16KiB ni nueva APK. Preflight sin SDK rechazó antes de compilación. Se reutilizan 32+7+12 F00B; no ejecutar F01B. 

## C. Intervención del propietario (una sola vez)

1. PC persistente autorizado, cuenta privada; conectar a DOT si desea que prepare el entorno. JDK 17+ y Python 3.11+ instalados desde fuentes oficiales; dos directorios no sincronizados (PC local y soporte externo cifrado/desconectable); escoger contraseña larga única guardada de forma privada y recuperable. Crear directorio de salida **pública** separado.
2. En terminal local, una sola vez (rutas ejemplo Windows, sustituir unidad/usuario):
   ```
   py -3 qa_release.py custody "C:\SEQTIK-KEY\SEQTIK-STUDIO-QA.p12" "E:\SEQTIK-BACKUP\SEQTIK-STUDIO-QA.p12" "C:\SEQTIK-PUBLIC" --create
   ```
   No usar --create si existe clave QA previa. No guardar en OneDrive/Dropbox/Git. Introducir contraseña únicamente cuando keytool lo pida; guardar contraseña separadamente en gestor privado o copia protegida. Si algo falla, conservar original y repetir sin --create, revisar medios. **No compartir .p12 ni contraseña**, solo derivado público DER + recibo; no publicar identificadores privados de disco.
3. DOT verifica y fija huella pública (SHA256 DER). Tras acreditar coste cero y control de host, ejecutar única compilación QA1; entregar unsigned/hash al firmante local. El titular verifica hash del unsigned aprobado; usar Android Build Tools 35.0.0, `apksigner sign --ks RUTA_PRIVADA.p12 --ks-type PKCS12 --ks-key-alias seqtik-studio-qa --v4-signing-enabled false --out SEQTIK-STUDIO-1.0-QA1-arm64.apk SEQTIK-STUDIO-1.0-QA1-unsigned-arm64.apk`. Nunca pasar contraseña como argumento. Destino nuevo, no sobrescribir APK. DOT verifica con `python3 qa_release.py verify APK R7_APK custody.json certificate.der PIN --previous-version 9999 --version-code 10000 --version-name 1.0-qa.1` (tools disponibles). Registrar SHA y certificado exactos. APK futuras code>10000; mantener historial firmado/versiones y misma huella. No modificar APK después de firma. 
4. CI opcional futuro: build sin secretos primero (solo código fijado), verificar el SHA de unsigned, job firmado aislado con la misma clave y pin, sin checkout de código no confiable, permisos mínimos, ningún secreto en logs ni artefactos; verificar costo/configuración y obtener aprobación específica si requiere modificar permisos/configuración. No activar aquí.

## D. Protocolo físico (NOT_EXECUTED)

- Instalar QA1 en tablet sin desinstalar R7. Crear dos notas de prueba y parámetros no predeterminados, guardar ORIGINAL.
- Ajustes > Copias locales: elegir almacenamiento interno Documents/SEQTIK-PROJECTS sin sync. Exportar ZIP y comprobar recibo; reabrir original; importar/restaurar como Importado independiente. Confirmar mismas notas/tempo/parámetros; editar copia, reabrir original intacto. Cierre/reapertura; rechazo de backup sin recibo o alterado y confirmar no sobrescritura. Solo si ya hay WAV propio local, verificar referencia y contenido restaurado, no compartir audio. Confirmar R7 aún instalado.
- QA2 posterior: misma ApplicationId+certificado y code10001 o superior. Instalar directamente sobre QA1 sin desinstalar, abrir ambos .seq y comprobar referencia WAV/privacidad. No certificar antes.

## Puertas

| Gate | Resultado |
|---|---|
| A Coste / runners estándar | GO documental; uso histórico real; cuenta y configuración privada NOT_VERIFIED; 0 EUR misión/no workflow |
| B Script y contrato | PASS neutral, 9 casos; custodia física BLOCKED_KEY_CUSTODY, pin PENDING |
| C R7 preservada | PASS payload histórico 35 CRC, 4 LOAD, 10 iconos; APK QA1 NOT_EXECUTED |
| D Protección física y actualización | NOT_EXECUTED |
| F01B funcional | NO GO, requiere validación y autorización de Dirección |

Sin CODEXJOS, otros agentes, hardware, firmware, audio, pago, modificación de permisos, main, workflows o algoritmos DSP. H06/F06 bloqueado/aparcada.
