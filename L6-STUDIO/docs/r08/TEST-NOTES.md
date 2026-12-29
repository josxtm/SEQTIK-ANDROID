# Incidencias de ensayo
- Prueba estática inicial de contrato visual: FAIL en R07, faltan etiquetas explícitas N/D y frontal R08; PASS tras implementación.
- Robolectric 4.16.1 requiere orden de calificadores w1200dp-h720dp-land-mdpi. Se corrigió configuración de QA, no producto.
- Android SDK 35 instrumentado no publica servicio MIDI. El framework informa ServiceNotFoundException, el producto conserva su comportamiento desconectado. Se usa el modelo real y señales sintéticas del banco R07, nunca hardware ni supuesta medición de audio.
- Primera ejecución gráfica: 2/3 casos PASS; RadioButton difiere la acción click al hilo principal en Looper PAUSED. El banco pulsa y procesa callbacks; no sustituye el gesto por llamada directa a select().
- Inspección 1920×1200 detectó recorte del texto MID FREQ tras cambiar el tamaño. Se descartó la dependencia de la disposición de texto TextView al redimensionar. RadioButton mantiene estado, accesibilidad y eventos nativos; su etiqueta visible se pinta centrada desde Surface sobre las dimensiones vivas del control. Se añaden controles de píxeles de centrado y ajuste de etiquetas.
