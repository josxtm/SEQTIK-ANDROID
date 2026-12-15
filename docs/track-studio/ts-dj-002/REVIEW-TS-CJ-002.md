# TS-DJ-002 · revisión del shell TS-CJ-002 (#52)

**DOTJAV · candidato `00d076dfa2a9acb6d23bab35940f3afed63c6229` sobre #49.** Dictamen: build y alcance **PASS** para prototipo sin dependencias; aceptar navegación solo como evidencia sintética condicionada, **corregir identidad de nota solapada antes de dar por cerrada la selección en Piano**. Sin atribuir aceptación de Dirección/DOTJOS.

## Evidencia independiente

- Checkout nuevo del SHA exacto: 23 adiciones, solo `track-studio/`. `sha256sum -c evidence/SHA256SUMS`: 20/20, incluidas capturas, fixture y HTML. `npm ls --offline --all`: vacío; manifest y lock v3 contienen una única entrada raíz, sin deps ni scripts de instalación. El build solo usa módulos estándar y fija la fuente de #47 mediante SHA. Aplicación sin imports, assets remotos ni frameworks; CSP deniega conexiones y cargas por defecto y autoriza el script exacto por hash. Herramientas QA externas no forman parte del bundle. No hay paquetes que autorizar; no evalúa una cadena de suministro futura.
- `npm run build` con Node 24.24.0 reconstruyó exactamente el HTML publicado; `cmp` PASS, SHA-256 `36fdc12e20da527856e2e81cd52bbbbbe01f398b652b823733b654c7f40d02a6`; snapshot `fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521`. No instalación de paquetes de proyecto.
- [Sonda JS independiente](./review-shell-logic.cjs): lógica de CJ01–CJ06 parcial con dobles mínimos del DOM, módulo JS de los bytes generados intacto; no valida interacción nativa. Registró PASS de invariantes probadas de posición compartida, tempo y FIN, offsets +0/+1, stem, M/S/reset. Caso adicional CJ04: hallazgo abajo.
- **CJ01–CJ07 en Chromium con teclado, toque simulado y ausencia de tráfico**: el [log de CODEXJAV](https://github.com/josxtm/SEQTIK-ANDROID/blob/00d076dfa2a9acb6d23bab35940f3afed63c6229/track-studio/evidence/run.txt) declara PASS en los dos tamaños y su integridad se verificó, pero **no se reprodujo independientemente en navegador aquí**. El lanzador `/usr/bin/chromium` no encontró el ejecutable `/usr/lib/chromium/chromium`; descarga del navegador QA headless por canal oficial devolvió HTTP 403 (no se instaló), y el navegador separado no alcanzó el servidor loopback del entorno (ERR_CONNECTION_REFUSED). El servidor de prueba se detuvo. CJ07 independiente: NOT_RUN. No tablet, lector de pantalla, apertura file:// ni medidas de rendimiento. Verificar los bytes de un log no equivale a repetir sus interacciones.

## Hallazgo: Piano no conserva la identidad de la nota activada en un solapamiento

En el fixture de control (solo copia de prueba) con la nota existente `n3-5760` de altura 36 y duración 240, añadir `audit-5761` de altura 38 con inicio 5761 y duración 240. Steps conserva los offsets +0/+1. El handler de activación de Piano lleva el cursor a 5761, pero la cabecera muestra **n3-5760, altura 36** en vez de **audit-5761, altura 38**. Módulo ejecutado con doble del DOM: `FAIL_NOTE_ID`, salida 2. El handler transmite tick y pista, no ID; el render elige el primer intervalo que cubre el tick. Esto limita también otras notas solapadas en una misma pista y no autoriza datos reales.

**Corrección sugerida a CODEXJAV:** guardar selección explícita `trackId + noteId` separada de tick; para una búsqueda libre sin nota seleccionada, rotular “Notas bajo el cursor” o definir elección explícita. Agregar regresión en Piano con dos notas solapadas de alturas distintas: activar la segunda, comprobar ID/pitch/duración, navegar de pestaña y volver, y comprobar que el fixture no cambia. Sin editar su rama en esta auditoría.

```sh
# Desde track-studio/ del candidato exacto, sin instalar dependencias de proyecto
sha256sum -c evidence/SHA256SUMS
npm ls --offline --all
npm run build
cmp dist/track-studio.html evidence/track-studio.html
node /ruta/review-shell-logic.cjs dist/track-studio.html
# En 00d076d, el último comando devuelve 2 por FAIL_NOTE_ID; 1 indica fallo del arnés.
```

Sin fusiones, cambios en código del candidato o Android, permisos, CI, MIDI, audio ni habilitación TS-04/05/06.
