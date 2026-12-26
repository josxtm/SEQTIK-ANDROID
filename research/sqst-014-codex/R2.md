# SQST-014-R2 · SEQTIK Sound Lab

[APK ARM64 R2](SEQTIK-SOUND-LAB-R2-arm64.apk) · [SHA-256](SEQTIK-SOUND-LAB-R2-arm64.apk.sha256) · [Protocolo de la tablet](PROTOCOLO.md) · [Antecedente R1](R1.md)

Base 2469223b792c115aa282b6da8bd2c31221da02d0. Instalar R2 en paralelo. Se conserva R1 y su diario privado. La clave de R1 no estaba disponible, así que R2 usa firma RSA 3072 v3 propia y paquete org.mwave.seqtik.soundlab.r2. No desinstalar R1. La carpeta común necesita una nueva autorización en R2. Cerrar la otra versión antes de escribir en la biblioteca.

## Incidencia y corrección

1. Lab.pick y onActivityResult exigían la admisión del propietario, producto, ABI, página, proveedor y volumen incluso para buscar el FWSC. La declaración no persiste al recrearse la pantalla. Cualquier fallo impedía abrir el selector o aceptar el retorno. R2 abre ACTION_OPEN_DOCUMENT desde el primer toque con CATEGORY_OPENABLE, EXTRA_LOCAL_ONLY y lectura. El MIME ya era */* en R1. No se restringe por nombre ni extensión.
2. El retorno solo aceptaba la autoridad de almacenamiento externo y exigía persistir también la lectura del firmware. El proveedor de Descargas puede entregar otra autoridad e IDs numéricos, msf o raw. La importación admite ambos proveedores de sistema con URI de documento canónica y lectura temporal. Se conserva la referencia en la Activity, sin guardar una copia del FWSC. Volver a seleccionar si se recrea la Activity o caduca el acceso.
3. Lab.start y Worker.perform construían Library antes de distinguir la operación. El permiso persistente del árbol se exigía incluso para analizar. En R2 el servicio comprueba tamaño y SHA-256 en la importación sin cargar JNI. El análisis pide la declaración y admisión de la tablet, relee FWSC y verifica el binario nativo. Carece de dependencia del árbol. La extracción requiere además el preset confirmado y el destino válido antes de lanzar las tomas. La publicación y relectura SAF siguen en Library.commit. No se amplía ningún destino de sonido. Biblioteca, reproducción y recuperación siguen exigiendo acceso local.
4. Cancelar SAF, retorno vacío, lectura denegada, archivo truncado, SHA incorrecto, espera del enlace, servicio ocupado o desconectado y fallo JNI tienen diagnósticos. El estado de la carpeta es independiente. Se preservan la declaración antes de ejecutar, producto T60_Pro_EEA, ARM64 y páginas de 4 o 16 KiB. No hay traza del dispositivo que identifique cuál de las condiciones de R1 se produjo en la tablet.

## Evidencias

- [Compilación y certificado](evidence/r2/build.log). Compile/target 36, mínima 31. Sin permisos de red ni almacenamiento amplio, sin firmware ni audio. liblab.so ARM64, SHA-256 fbf14a2ee6cdbc985c4cb23e767b7906542ccfb70e400b0e136287de65ef7597, idéntico a R1. Motor Rust, adaptador C y Engine.java intactos.
- [56 controles](evidence/r2/test.log). 35 JVM, 20 de paquete y rechazo de copia alterada. [9 pruebas de Android 16](evidence/r2/api36.log) en Robolectric 4.16.1 con proveedores simulados, componentes Java de la aplicación y FWSC original Felucca 1.8.4. Las entradas de Descargas, Documents y otra carpeta interna validaron los 610286 bytes y la huella fijada sin carpeta de sonidos ni declaración previa. Se probaron también cancelación, selector inicial, árbol incorrecto, fallo de enlace y dos rechazos de integridad.
- NOT_TESTED en la tablet física. Quedan por confirmar DocumentsUI del fabricante, permisos reales, Binder entre procesos, arranque JNI, LCD, extracción y escucha. Cero sonidos generados. No se trasladan sonidos ni adjuntos de la tablet.

## Reproducción

JDK 21, SDK apuntando al Android SDK con platforms/android-36 y build-tools/35.0.0, GNU readelf, zip, unzip y Python 3. KEYSTORE y STOREPASS privados, alias pilot. Ejecutar bash build.sh y bash test.sh en este directorio. Se verifica la huella y la firma del APK base antes de recuperar su biblioteca y licencia. No se recompila el motor.

Para las pruebas API 36 ejecutar Gradle 8.11.1 con -p test deps. Definir ROBO_SDK como el directorio con android-all-16-robolectric-13921718.jar de org.robolectric y FWSC como la ruta privada al original autorizado. Ejecutar bash test/api36.sh. Las pruebas no arrancan el firmware. No incluir material privado en Git.
