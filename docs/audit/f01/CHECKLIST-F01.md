# Lista de aceptación F01 — DOTJOS
Fecha 09/12/2026. Candidata exacta a1a034d5acbd435fb2a54a07bf0a8d969ea8462c, [PR #6](https://github.com/josxtm/SEQTIK-ANDROID/pull/6), [CI 48213302752](https://github.com/josxtm/SEQTIK-ANDROID/actions/runs/48213302752).
| Control | Estado / evidencia |
|---|---|
| Fuente fijada, compilación y procedencia | PASS CI build; COMMIT.txt recuperado coincide. No certifica build byte idéntico entre firmas. |
| APK real y CRC ZIP | PASS; 28.657.438 B, SHA256 bff0e322bbe8c151bf8a7656b5fb3f9922ec17c5703fce3a7711be8584b0ce69. |
| Icono original compilado | PASS bytes de res/drawable-nodpi-v4/seqtik_original.png y res/mipmap-xxxhdpi-v4/ic_launcher.png: ambos SHA256 45167b3d8c45a91771ed60886ee14b7071b961ff680fd32f0abab2fd7f620ebd, 1.442.848 B cada uno. |
| JVM | PASS 16/16, XML recuperados; 0 fallos/errores/omitidas. |
| Emuladores API 31 y 35 | PASS jobs CI y XML recuperados, 4+4 pruebas sin fallos ni omisiones, 8 PNG verificados. |
| Firma | PASS reportado por CI, v2 debug; no reejecución independiente apksigner. |
| Revisión B | PASS delta Note Off y catálogo BLE, [revisión B](https://github.com/josxtm/SEQTIK-ANDROID/pull/6#issuecomment-7539148591). |
| Lint | 0 errores / 6 avisos reportados; no ocultar. |
| Archivo | PASS dos destinos para siete archivos, índice privado actualizado y releído. |
| T07 USB y T08 BLE | WAITING_PHYSICAL: Jose registra modelo, Android, firmware, canal, C4 real y liberación. |
| T12 permisos, desconexión y recuperación | Parcial software; WAITING_PHYSICAL para denegación/revocación, Bluetooth apagado y cable desconectado. |
| T17 PANIC y cierre | Parcial JVM; WAITING_PHYSICAL para comprobar receptor real. Una desconexión impide garantizar Note Off remoto. |
| T18 icono lanzador | Bytes PASS; máscara circular/cuadrada y lectura a 48dp en tablet real pendientes. |
| Latencia/jitter | NO MEDIDO físicamente; sin cifras inventadas. |
| Licencia/distribución | GPLv3 visible en main; decisión definitiva de dirección, licencias dependencias/activos y permisos de distribución pendientes. |
No iniciar F02 ni aceptar globalmente F01 por CI. Usar [guía del productor](https://github.com/josxtm/SEQTIK-ANDROID/blob/a1a034d5acbd435fb2a54a07bf0a8d969ea8462c/docs/f01/INSTALACION-Y-PRUEBAS-JOSE.md). No repetir build sin causa. 
