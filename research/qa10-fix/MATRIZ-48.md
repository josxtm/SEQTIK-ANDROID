# QA10 — 48 requisitos de #8228195693
HOST = control ejecutado JVM; CODE = código compilado, revisión estática, no prueba de píxeles/MotionEvent; PARTIAL = dependencia de validación adicional. No se declaran 48/48 físicos.
|ID|Requisito|Estado y evidencia|
|---:|---|---|
|01|Asignación compacta|CODE 6 filas de 48dp, márgenes reducidos|
|02|Nombre y HEX|CODE misma fila, muestra pequeña|
|03|Paleta|CODE 8 colores; dos filas si ancho <410dp|
|04|MIDI slider/valor|CODE NumericField compacto, validación|
|05|Velocity slider/valor|CODE separado de entrada del DAW|
|06|Pista/instrumento|CODE referencias fijadas original|
|07|Golpe/mantener|CODE estado explícito|
|08|Escucha antes de guardar|CODE footer fijo, ruta autorizada|
|09|Sin recortes|PARTIAL min 452dp, scroll en extremos, logs reales SEQTIK_QA10 sólo al ejecutar Android; falta medida T60|
|10|Sonido por nombre|CODE selector MIDI 35–82 SLOOP / 35–81 Felucca|
|11|Mapa real|HOST QA9 preservado, 36→46|
|12|Preescucha por elección|CODE selección + escuchar sin grabar|
|13|Nombre automático|HOST migración inferida por nombre exacto; explícito v2|
|14|Custom y duplicados|HOST v2 conserva incluso nombre común custom; no deduplicar|
|15|Guardar/cancelar|CODE persistir candidato antes de reemplazar banco, cierre cancela contactos; SAF tablet pendiente|
|16|Filas centradas|HOST RED/GREEN 7=4+3|
|17|13 cantidades|HOST 156 combinaciones cantidad/dimensión/densidad|
|18|Reflow adaptativo|HOST hit y márgenes; CODE Canvas|
|19|Ayuda REC|CODE long click consume|
|20|OD y cuantización|CODE explicaciones; HOST captura existente|
|21|Retrigger/REC/OD|HOST QA9; sin cambiar Live|
|22|Velocidad vertical 60%|HOST ScrollCursor.shift|
|23|Sensibilidad persistente|CODE prefs 20–150|
|24|Semitonos|HOST redondeo desplazamiento acumulado|
|25|Extremos|HOST absoluto; CODE tap en vía y arrastre relativo|
|26|Horizontal preservado|HOST función original intacta|
|27|Flechas/resalte|CODE mayor contraste/tamaño|
|28|Indicador y teclado|CODE rango temporal, teclas recuperadas 80/61|
|29|Eliminar divisor y carril|CODE gridBottom fijo 611, sin carril permanente|
|30|Potenciómetro VEL superior|CODE arco/valor, gesto vertical, doble toque 96; HOST matemática; hit físico pendiente|
|31|VEL selección/avance|HOST límites colectivos conservan diferencias/tiempos, CODE único publish + Undo, exacto y panel por nota; ART pendiente|
|32|Ocultar menú padre|CODE navegación y restauración en Dock|
|33|Atrás conserva estado|CODE instancia padre retenida|
|34|Minimizar/restaurar|CODE mecanismos preservados|
|35|Iconos distintos|CODE asignar/edit, configurar/padconfig|
|36|Resize/reflow|PARTIAL asignación adaptativa, demás paneles reutilizados; no auditoría pixel de todos|
|37|No modal salvo crítico|CODE panel Dock existente, SAF sin cambios|
|38|Borradores/tema|CODE campos vivos al minimizar; v1/v2 y tema; prueba Android pendiente|
|39|QA9 preserved|HOST regresiones dirigidas; código diferencial|
|40|14 motores/66|HASH pins catálogo y libs preservados|
|41|Proyectos y permisos|HOST+PACKAGING verificación|
|42|Límites/hot swap|HOST+CODE guardas originales|
|43|Respuesta, multitouch, REC|HOST lógico, no eventos Android|
|44|Undo/STOP/Panic|HOST regresiones contratos y ownership|
|45|Temas/paneles/cursores|HOST modelos; CODE integración|
|46|APK experimental única|PACKAGING gate final obligatorio|
|47|Central Archive v1.4|CUSTODY triple relectura y registro privado fuera de ZIP|
|48|Informe SYNC y verificación cruzada|PUBLICACIÓN informe sanitizado; no ACK inventado|

Limitaciones: sin dispositivo Android ART o tablet conectados, no hay captura ni señal sonora fabricadas. Los casos con altura insuficiente/IME requieren scroll únicamente en formulario, no en pads. Compatibilidad de lectura v1→QA10 preservada; bancos con modo explícito usan v2 y QA9 no lee v2: conservar originales. Los cambios de banco guardan primero en SharedPreferences commit; no se modifican proyectos ni pistas. El knob no modifica el volumen ni el velocity de pads. 
