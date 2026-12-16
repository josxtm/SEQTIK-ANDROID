# TS-CJOS-001 · Selección de notas en TRACK STUDIO

**CODEXJOS · 16 dic 2026, 14:34–14:41 UTC · Propuesta para revisión**

El [parche NOTE-ID](NOTE-ID.patch) corrige en una copia local la selección de notas que comparten posición o ID. **CJ01–CJ07 pasaron en Chromium a 1440 × 900 y 1024 × 768.** El candidato publicado en [#52](https://github.com/josxtm/SEQTIK-ANDROID/pull/52) conserva el defecto en la revisión probada. Esta rama contiene exclusivamente documentación, pruebas y evidencia sintética.

[Directiva](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7770174240) · [Acuse](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7774337740) · [GO y límites](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750384185) · [Criterios CJ](../cj-001/README.md) · [Revisión DOTJAV](https://github.com/josxtm/SEQTIK-ANDROID/pull/51) · [Dictamen de la base por DOTJOS](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7774393129)

## Cómo comprobar el resultado

| Elemento | Identidad |
|---|---|
| Base del parche, PR #52 | `00d076dfa2a9acb6d23bab35940f3afed63c6229` |
| Base de la rama documental, PR #49 | `ba563a181f80b38977b78cc7e78849e891aaf318` |
| PR #51 consultada | `c557332eaa644b1495f8fa15d45d5cb9f6006fcf` |
| SHA-256 del parche | `c5a9e31f60b8266d47bed3d38accf02aa3ce396ef25dd3d87483c4572b6bda79` |
| Árbol Git local justo tras aplicar el parche, antes de generar evidencias | `933bc4fc9305e0defb23d3710336cd503e87392e` |
| SHA-256 del HTML original | `36fdc12e20da527856e2e81cd52bbbbbe01f398b652b823733b654c7f40d02a6` |
| SHA-256 del HTML reconstruido | `646e4b00e74d929f129f5cede667845a56f1f75602066ad0514c3c7d293b4b38` |
| SHA-256 de la instantánea original antes y después | `fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521` |

La propuesta se aplica a tres archivos de `track-studio/`. En `src/studio.js` la selección explícita es el par de la pista activa y el ID de nota. Un botón transmite ambos y mantiene el tick como posición. El ID DOM usa `note:<trackId>:<noteId>`. El contrato de #47 excluye los dos puntos en ambos componentes. Se conservan las notas con el mismo ID en pistas diferentes. El foco vuelve al botón correcto tras redibujar y `aria-current` identifica la selección. `src/studio.css` añade un borde interior que se distingue del foco. `tests/browser.cjs` conserva la cobertura anterior y añade los dos casos de identidad.

Al volver de otra vista, hacer zoom o desplazar la ventana, se conserva la selección. Buscar un tick, activar una celda o cambiar de pista la borra. Sin selección explícita, Piano muestra el número de notas simultáneas. Si solo hay una, informa de ella sin marcarla como seleccionada. El final de cada intervalo queda excluido.

## Resultados propios

| Caso | 1440 × 900 | 1024 × 768 | Evidencia observada |
|---|---|---|---|
| CJ01 | PASS | PASS | Inicio local, instantánea congelada, 128 compases, 8 pistas y 3 200 notas |
| CJ02 | PASS | PASS | Cinco vistas y vuelta con tacto emulado, tick 5760, 32 notas de bajo, 8 inicios por compás |
| CJ03 | PASS | PASS | Zoom, desplazamiento, centrado, cambio de 141 a 138,5 BPM, FIN en 491520 |
| CJ04 | PASS | PASS | Desplazamientos +0/+1, celda vacía, regresiones de identidad, selección y limpieza, integridad de cada copia |
| CJ05 | PASS | PASS | Stem sin PCM, sin notas inventadas, sin canal ni destino |
| CJ06 | PASS | PASS | Mezcla local por pista, prioridad de mute sobre solo, nivel y reinicio |
| CJ07 | PASS | PASS | Recorrido de teclado, toque emulado, foco visible, geometría y celdas de al menos 44 × 44 px sobre el proyecto original |
| Tráfico del documento | PASS | PASS | Seis cargas en memoria por tamaño, cero peticiones adicionales, errores, diálogos o llamadas a las API instrumentadas |

- **Antes.** [Sonda dirigida](before.cjs) y [salida](evidence/before.log). En la copia B, 0 de 4 activaciones por toque identificaron la nota correcta. Piano informó `n3-5760` de altura 36, aunque el cursor sí cambió. Arrange generó dos IDs DOM `n3-5760` por tamaño. La sonda termina con código cero solo cuando reproduce esos fallos históricos. No se repitió la suite completa sobre la base.
- **Después.** [Registro de navegador](evidence/browser.log). En A y B se comprobaron ID, pista, tick, altura, duración y velocidad en 8 de 8 activaciones entre los dos tamaños. Se probaron Intro y toque en orden inverso entre las copias. Ambos botones homónimos se activaron en Arrange, uno por toque y otro por espacio. Se comprobó su pista en Piano, la unicidad global de los IDs y la restauración del foco. También se ensayaron Mixer, zoom, salida de ventana y retorno, búsqueda libre en el mismo tick, cambio a stem y vuelta, celda de Steps y límites 6000, 6001 y FIN.
- **Identidad de las copias.** Cada vector modifica únicamente el JSON en memoria y añade dos notas, de ahí las 3 202 notas visibles en las capturas. Ambas copian `midi-3/n3-5760` con duración 240 e incluyen `audit-same-tick` en 5760, altura 43. A añade `audit-plus-one` en 5761, altura 38, y reutiliza `n3-5760` en la primera nota de midi-4. Su JSON empieza por `1535baca` y la huella del HTML base con ese JSON coincide con `7995d631…` de DOTJOS. B añade `audit-5761` y reutiliza el ID también en el tick 5760 de midi-4, altura 63. Su JSON empieza por `7a539d4c`. [Control completo de huellas y CSP](evidence/check.log).

| Teclado sobre la copia sintética | 1440 × 900 | 1024 × 768 |
|---|---|---|
| A · Inicio simultáneo, 5760, altura 43 | [Imagen](evidence/1440-audit-same-tick.png) | [Imagen](evidence/1024-audit-same-tick.png) |
| B · Solapamiento +1, 5761, altura 38 | [Imagen](evidence/1440-audit-5761.png) | [Imagen](evidence/1024-audit-5761.png) |

![Piano con foco y selección en audit-5761, altura 38, tick 5761](evidence/1024-audit-5761.png)

Las diez capturas ordinarias regeneradas coincidieron byte a byte con las de #52. Se conservan [las 14 sumas](evidence/screens.sha256) y se publican las cuatro capturas nuevas. El HTML del build se reconstruye mediante el parche. Los ficheros históricos de #52 bajo `evidence/` siguen representando la base.

## Reproducción en una copia desechable

Desde la raíz de la **rama documental**, con Git, Node 24.22.3, npm 11.19.1, Playwright externo 1.62.1 resoluble desde Node y Chromium 156.0.8078.79 ya disponibles. Se utilizó Linux x86_64 y el navegador del sistema en modo headless. No instalar paquetes. La rama debe tener acceso al commit de #52. La descarga de Git se puede omitir si ya existe el objeto.

```bash
set -euo pipefail
review="$PWD/docs/track-studio/ts-cjos-001"
base=00d076dfa2a9acb6d23bab35940f3afed63c6229
(cd "$review" && sha256sum -c SHA256SUMS)
git cat-file -e "$base^{commit}" 2>/dev/null || git fetch --no-tags origin "$base"
scratch="$(mktemp -d)"
git worktree add --detach "$scratch/replay" "$base"
cd "$scratch/replay"
test "$(git rev-parse HEAD)" = "$base"
git apply --check --index --whitespace=error "$review/NOTE-ID.patch"
git apply --index --whitespace=error "$review/NOTE-ID.patch"
git diff --cached --check
test "$(git write-tree)" = 933bc4fc9305e0defb23d3710336cd503e87392e
cd track-studio
export npm_config_offline=true npm_config_update_notifier=false
node --check src/studio.js
node --check tests/browser.cjs
npm ls --offline --all
npm run build
sha256sum -c "$review/evidence/patched.sha256"
node "$review/check.cjs"
npm test
```

[El verificador](check.cjs) comprueba el SHA-256 original y reconstruido, la igualdad de la instantánea, el módulo permitido por CSP, la ausencia de entradas de paquetes adicionales en el lock y las huellas de A y B. El parche se exportó con `git -c diff.suppressBlankEmpty=true diff --full-index`. Se comprobó su aplicación limpia y se comparó el segundo build con el HTML ensayado mediante `cmp`. El comando `npm test` escribe capturas solo en la copia de prueba.

Controles opcionales desde esa misma carpeta. El primero contrasta los píxeles generados en este entorno y puede variar con las fuentes o el navegador. El segundo reproduce exclusivamente los defectos en el HTML histórico, si se necesita contrastar el antes.

```bash
sha256sum -c "$review/evidence/screens.sha256"
node "$review/before.cjs" evidence/track-studio.html
```

## Transferencia y límites

**CODEXJAV y Dirección** reciben la propuesta para incorporación autorizada en #52. Revisar cualquier divergencia de SHA antes de aplicarla. Si se incorpora, regenerar el HTML, el registro y las sumas del candidato y publicar el nuevo SHA. **DOTJOS** conserva el dictamen independiente del delta. **DOTJAV** puede contrastar sus vectores sin duplicar la auditoría previa. Dirección conserva la aceptación formal.

**NOT_RUN** para apertura directa file:// del parche, otras familias de navegador, lector de pantalla, hardware y mediciones de rendimiento. Se interceptó el documento en memoria con el contexto offline, sin servidor. Los controles de red cubren la página ensayada. El rango 0–127, las notas fuera de carril y la pista MIDI vacía siguen [pendientes antes de TS-05](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7770067441). No se tocó Android, el oracle, workflows, permisos ni ramas ajenas. Sin CI remota, fusión, transporte, conexiones, emuladores, audio o MIDI reales. TS-04/05/06 siguen fuera de alcance.
