# L6 STUDIO 1.0.0 — cierre técnico
Base exacta R08.1 44e7605b80f773a2b4adfa5d83146207483c0945; R08 fc3371ed537ed73fa37ed6421132bcd2618790ab. El propietario Jose informa aceptación física de R08 y pruebas satisfactorias de R08.1; no equivale a prueba física de 1.0.0. Conservados íntegramente android/, core/, assets/, res/, branding/ sin cambios. R08/R08.1 siguen disponibles. Aplicación L6 STUDIO independiente, sin integración SEQTIK, sin cambios de firmware, MIDI, HARDWARE, MIXER, EDITOR o LFO.

| Puerta | Resultado |
|---|---|
| Diseño/icono congelados | PASS, SVG y recursos idénticos |
| Código funcional R08/R08.1 | PASS, árboles Git exactos |
| Identidad | org.mwave.l6studio / 1.0.0 / 10000 |
| Firma permanente | PASS, RSA3072, 30 años; dos copias privadas separadas releídas byte a byte; contraseña de recuperación dividida; se restauró y firmó con el material recuperado, no con copia efímera |
| Futuras actualizaciones | PASS lógico, APK temporal versionCode 10001, mismo paquete y certificado, sin entrega adicional; instalación real NOT_EXECUTED |
| JVM | 8/8 suites existentes superadas |
| GUI Android virtual | 4/4 Robolectric SDK35, 3 resoluciones, 5 PNG; servicio MIDI del framework no publicado (advertencia esperada); fixtures RX/TX, no USB físico |
| Icono y manifiesto APK | PASS, 12 PNG, 4 XML adaptativos, monocromo API33, CRC ZIP, zipalign 4, firma v1/v2/v3, no permiso |
| Instalación física 1.0.0 | PENDING_OWNER_TEST, entorno sin ADB / KVM |
| Contrato SEQTIK | DOCUMENTAL, no integrado |

APK 157659 bytes, SHA256 7ad6c88f0762b0c020dba5da82352c83741ee804b7eeab89baef4fd9e3d42a48. Certificado público SHA256 1727bdd68beb40e1294829fd2e556c7bbb15878055168fa0e8a4cf6ae433f1be. Firma persistente, no experimental. Se requiere conservar ambos depósitos privados del firmante. Los localizadores/recibos de custodia no se publican; archivos de firma excluidos de este expediente general.

## Prueba física breve
Instalar 1.0.0 junto a R08/R08.1, sin desinstalar. Verificar icono y nombre L6 STUDIO. Cerrar otras aplicaciones MIDI, conectar mesa con volumen bajo, identificar RX/TX, probar giro físico, cambio de selector, un valor desde pantalla, MUTE y relectura, EDITOR USB2, LFO y desconexión/cierre seguro. R08 validada por el propietario; no es necesario repetir una auditoría física exhaustiva de funciones intactas. Confirmar que se conservan ajustes internos tras cerrar/reabrir. No se debe instalar la APK temporal de continuidad; próxima actualización real deberá mantener firma e identidad y elevar versionCode.

**Dictamen técnico: GO de candidata 1.0.0, condicionado a custodia general verificada y aceptación física del propietario.** No se fusiona.
