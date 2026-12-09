# SEQTIK-PR — Monitor Android independiente

Orden del propietario del 09/12/2026: APK exclusiva de SEQTIK, denominada **SEQTIK-PR**. No selector multiproyecto, no sustitución de SEQTIK musical y no modificación de AgendaPR. Base gráfica: original privado AgendaPR 0.1.2-alpha, SHA-256 ZIP cef9286b7fc928b16b162594c8c7eeae7eb9df5e21452a1457d740b10bc786ae (archivo recuperado, CRC correcto). Reutilizar su interfaz HTML/CSS/JS/SVG, movimiento de paquetes, edición de cables, arrastre libre y pantalla completa. Adaptar únicamente modelo de datos, etiquetas, navegación, topología y clasificación para SEQTIK. No publicar la fuente privada de AgendaPR en este repositorio público.

## Identidad y aislamiento
- Nombre visible: SEQTIK-PR. Propuesta applicationId com.josxtm.seqtikpr, versión inicial 0.1.0-alpha/code1; firma debug automática del CI; instalación limpia, no modificar los certificados de otras APK.
- Trabajo en feat/seqtik-pr-monitor, carpeta seqtik-pr/ y workflow propio cuando exista. No tocar main, ramas de CODEXJAV, DOTJAV o DOTJOS, plan maestro, SYNC ni automatizaciones.
- Reutilizar el contenedor WebView de AgendaPR como base técnica, no copiar el APK binario ni usar un nuevo renderer. El ZIP de fuente privada se conserva fuera del repositorio público y se importa con verificación de huella.
- Lectura exclusivamente de josxtm/SEQTIK-ANDROID, sin enviar órdenes, ACK, comentarios, fusiones ni ejecutar tareas desde el monitor.

## Fuentes verificadas y contrato inicial
- [SEQTIK MASTER WORKPLAN](https://github.com/josxtm/SEQTIK-ANDROID/blob/891f642fdd4a00d564a6594d152d9e9a80165295/docs/coordination/SEQTIK-MASTER-WORKPLAN.md), PR #7 abierta: dirección, CODEXJAV, DOTJAV, DOTJOS, JOSE y Almacén Central como funciones; fases F00–F11; fase activa F01 según plan observado. Mostrar revisión y fecha; no tratar PR abierta como plan fusionado.
- [SEQTIK SYNC #5](https://github.com/josxtm/SEQTIK-ANDROID/issues/5), cuerpo y comentarios públicos. Mensajes con ID, UTC, FROM, TO, TYPE, REF, TASK, STATE, EVIDENCE, ACTION, LIMITS. Mostrar eventos observados y sus referencias. SCHEDULE separado de paquetes de trabajo. No inferir rutas por texto libre ni fabricar destinatarios, acuses o actividad actual. Si un mensaje no tiene campos explícitos suficientes, mostrarlo como registro sin ruta o estado desconocido.
- GitHub PR y CI: número, estado, head SHA, última actualización, comprobaciones del mismo SHA. Separar semáforo CI del estado de tareas y aceptación física. Verde solo checks comprobados correctos; amarillo en curso observado; rojo fallo o estado antiguo (>1h); gris sin evidencia. No presentar última consulta como última actividad.
- Horarios de Madrid declarados por Dirección en PR #7 / SYNC: :00 Dirección, :15 DOTJAV, :30 CODEXJAV, :47 DOTJOS, :50 Almacén Central. JOSE no tiene turno automático declarado. Consultar fuente vigente y no codificar estos valores como estado operativo permanente. Horario no demuestra ejecución ni disponibilidad.
- PR y mensajes SYNC son datos distintos; paquetes animados representan relaciones/documentos o mensajes registrados, no tráfico de red ni trabajo en vivo. Mantener fecha y fuente visibles en la ficha; evitar el registro estático de coordinación FM1.
- Refresco objetivo 60 s en primer plano, condicionado por cuota HTTP; backoff y caché fechada. Sin promesa de eventos upstream cada minuto. Sin tokens incrustados.

## Fases de aceptación
1. Base privada preservada; revisar todas las dependencias FM1 específicas y mapear fuentes SEQTIK.
2. Adaptación del HTML original y pruebas con fixtures reales sanitizados; verificar lectura de PR, SYNC y CI, nodos independientes, cables editables y animaciones SVG.
3. Contenedor Android aislado; fuente importada por huella, permisos mínimos, prueba de acceso real y fullscreen.
4. CI y candidato; verificar identidad, hash y firma debug automática. Almacén Central/Dropbox e índice privado según protocolo FM1 cuando se produzcan archivos. No afirmar prueba física hasta evidencia del propietario.

Estado: adaptación de dimensiones del mapa implementada y probada aisladamente sobre base privada; adaptación de fuentes SEQTIK, shell y CI de producto pendientes; todavía no hay APK. Ninguna modificación al producto SEQTIK musical.

## Decisiones del propietario — pantalla principal e instalación
- APK debug firmada automáticamente en GitHub Actions, descargable e instalable directamente. Desinstalar antes de instalar si la firma es distinta; no requiere Termux ni contraseña. No se requiere preservar preferencias entre instalaciones ni implementar exportación/importación de configuración.
- Abrir directamente el mapa expandido; controles compactos, paneles de detalle superpuestos bajo demanda, sin franja fija de 320px. Mantener el arrastre limitado solo por el rectángulo SVG realmente visible y el tamaño de cada nodo, no por el rectángulo histórico. Conservar edición de cables y animaciones.
- `ui/map-viewport.css` y `ui/apply_viewport.py`: parche reproducible sobre copia privada, no renderer nuevo. Usar `python ui/apply_viewport.py <index-original-privado.html> <index-destino-privado.html>`; no publicar los HTML de entrada o salida. La apertura inicial usa modo CSS expandido sin depender de activación de usuario; la integración de inmersión Android se verificará después.


## Primera candidata Android
Compilación de SEQTIK-PR v0.1.0-alpha en workflow exclusivo. APK firmada automáticamente con certificado debug del CI; instalar directamente y desinstalar versión anterior si corresponde. Se requiere importar el ZIP privado verificado de la misma versión una vez; no incluye fuente privada en el APK público. Referencia de integridad ZIP: `5d23dc0ed15b136b75e06f2a223e7f7c82d13ab037f6aaa7e127b42193a412d6`. CI, verificación del binario y prueba física pendientes. La topología y el adaptador se implementaron sobre copia privada, con pruebas Chromium de alcance descrito en STATUS.md.


**Fuente para candidato de publicación:** SEQTIK-PR-v0.1.0-alpha-r2-fuente-privada.zip, SHA-256 `1a542762fc20fffa2f3db7cbd407f7ad28da01c35c077fc2d978d0fb87afc862`. Sustituye la revisión interna r1, no utilizar ZIP r1 con APK r2. Se mantiene versionCode1 porque todavía no existe release. El nombre del archivo de APK sigue siendo SEQTIK-PR-v0.1.0-alpha.apk. CI nuevo pendiente de verificar.


## Descarga R2
CI [48365426558](https://github.com/josxtm/SEQTIK-ANDROID/actions/runs/48365426558) SUCCESS (intento 2). [Artefacto firmado](https://github.com/josxtm/SEQTIK-ANDROID/actions/runs/48365426558/artifacts/16316041758). Prerrelease solicitada [seqtik-pr-v0.1.0-alpha](https://github.com/josxtm/SEQTIK-ANDROID/releases/tag/seqtik-pr-v0.1.0-alpha); verificar existencia. APK SHA-256 `ad44b9bb20f30d369cfe0539664988edeb2b9d198400ee5a7ad46ecfc8ebd159`. Importar ZIP privado R2 `1a542762fc20fffa2f3db7cbd407f7ad28da01c35c077fc2d978d0fb87afc862`. Sin prueba física acreditada.


## GUI v1.0 — candidata 0.2.0-alpha
[Informe GUI y límites](GUI-V1.md). Fuente privada 0.2.0 SHA-256 `db71ac2b33cf41c27f7af70e429f88cd199db3b25869460bda62fafdd3ea767b`. APK no publicada todavía; no usar ZIP 0.2.0 con APK anterior. Restauración: conservar release R2, fuente privada R2 y commit exacto.

## Descarga v0.2.0-alpha GUI
CI [48381748231](https://github.com/josxtm/SEQTIK-ANDROID/actions/runs/48381748231) SUCCESS. [Candidato firmado](https://github.com/josxtm/SEQTIK-ANDROID/actions/runs/48381748231/artifacts/16324512377). [Prerrelease solicitada](https://github.com/josxtm/SEQTIK-ANDROID/releases/tag/seqtik-pr-v0.2.0-alpha) — comprobar existencia. APK SHA-256 `f54fb2d707f3baaccb4eec8e70a527c81b5d6d0db12a1af2ee0e0762ed850ba6`; importar fuente privada v0.2.0 `db71ac2b33cf41c27f7af70e429f88cd199db3b25869460bda62fafdd3ea767b`. Sin prueba física acreditada.
