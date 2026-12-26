# Registro de riesgos · F01

| Prioridad / riesgo | Señal que identifica el problema | Mitigación y prueba |
|---|---|---|
| P0 Ruta incorrecta o doble | Puerto detectado pero no recibe; MIDI feedback entre app, controlador, firmware o LINK | Puertos vistos desde el dispositivo; seleccionar número/instancia/canal; único propietario por input; sin THRU automático. S02/S06/H01. |
| P0 Nota colgada | Off llega a ruta distinta, error parcial, retraso remoto o sustain mantiene voz | Generaciones, lista activa por ruta/canal/nota, limpieza selectiva, reset de sesión, registro si no entregable. S04/H03; PANIC real por firmware. |
| P0 Enumeración confundida con ejecución | Bluetooth audio conectado, «conectado» sin puerto, o send sin respuesta | Estados separado, validar BLE-MIDI real y observar receptor; no dar PASS sin sonido/liberación o captura MIDI. H01/H02. |
| P0 Ajuste eléctrico/host | Cable de carga, tablet en rol device, reinicio de periféricos por consumo, TRS incorrecto o fuente no verificada | Directo primero, datos/host y alimentación conocida, separar USB/DIN/TRS/audio; no flashear; revisar adaptador original. H01/P01/P02. |
| P1 Temporización y concurrencia | Reloj de pared, errores acumulados, I/O en UI, eco tardío, dos A/B con mismo nombre | Tiempo monotónico, cola serial por endpoint, métricas separadas; pruebas de carga antes de fijar garantías. S02/S03/H04/P01/P03. |
| P1 Privacidad/permiso proactivo | Scan permanente, ubicación innecesaria, IDs de serie en informes | Permisos mínimos por versión, escaneo foreground acotado, IDs efímeros y alias. S05. |
| P1 Background y recreación | Dos callbacks/puertos tras rotar; reproducción reaparece al volver | Estado no asociado a Activity, parar seguro al fondo, no reanudar automáticamente. S06/S07; FGS fuera de F01 por defecto. |
| P1 Incompatibilidad por firmware | El mismo FM‑1 aparece con otra identidad/puertos, mapea otro canal o no implementa BLE | Inventario por versión y ficha por perfil con evidencia; sin perfiles universales ni actualización sin permiso. H01/H02. |
| P2 Ampliación prematura o copia | Cuatro/ocho lectores o UX clonada antes de probar MIDI | F01 probe → F02 reloj → Alpha según F00. Referencias funcionales, implementación y recursos originales; revisar licencia/marca antes de distribución. |

**Decisiones aún abiertas:** modelo/API de ambas tablets, firmware real A/B, disponibilidad de un trayecto de medición MIDI, política de modo background futuro, qué rango de API soportar. Registrar divergencias sin tocar CONNECTION LAB, otros módulos ni firmware. El control de dos FM‑1, la captura MiniLab completa y latencia de sesión prolongada no bloquean por sí mismos la instrumentación inicial; declarar el alcance.
