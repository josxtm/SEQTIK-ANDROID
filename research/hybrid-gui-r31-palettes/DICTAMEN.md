# HYBRID GUI R3.1 · FIX PALETAS ORIGINALES
Directiva #8253689632, base R3 b859ff97ecf0cc9bee343886a71dc24f83655fda. Se verificó el ZIP continuidad original, 5.225.948 B SHA256 a060d4819b4aa357b5916f94bbd0e459a2db6d59969e8e9cae366995c65413bf, 947/947 SHA. Se reutilizó el original SEQTIK-disenos.zip del expediente R3 verificado, SHA256 08be037047f9cee2cbb7c39338bbad207ecb3ea25af6c4b10572a66ee361125e, CRC íntegro, 10 HTML/10 PNG. Sin repetir la auditoría gráfica. Los valores numéricos de fábrica son los aprobados en #8229796073 (85–93), con contraste como permite esa directiva, y geometría R3 intacta de #8249773961. 
   
## Causa reproducida / corrección
R3 selectStyle leía el único pref `hybrid-accent` global y lo pasaba a todos los factories. Cuando el tema guardado tenía nombre personalizado, reutilizaba toda su paleta. RED de llamada R3: A azul #619BFF → B VINTAGE AMBER azul #619BFF; original B #EFB552; AssertionError esperado. La prueba RED se conserva como evidencia histórica, no se reinterpreta como un fallo de la nueva ruta. 
Nueva clase pura StylePalettes, selección geométrica, datos de fábrica y recolor guardado separados: mapa inmutable de snapshots completos por estilo (0–8), modo original/personalizado y dimensiones persistentes. Seleccionar cualquier estilo, incluso el actual, vuelve a su factory independiente, sin leer el viejo acento global. Las tres rutas explícitas son «Colores originales del estilo», «Personalizados» (solo si existe uno guardado) y «Restaurar colores originales del estilo». Cambiar acento, editar/importar/activar tema convierte solo el estilo actual en personalizado. Restaurar cambia modo sin borrar personalización, biblioteca ni overrides individuales de pista/pad. No se ofrece bloqueo global opcional para evitar otra herencia implícita. El estado se serializa con versión, valida rango y claves, commit antes de aplicar; usuario puede volver a colores guardados tras reinicio. 
   
El import/export .seqtheme v1 sigue intacto; rueda, HEX/RGB, favoritos/recientes y temas nombrados preservados. La migración de preferencias legadas conserva el tema previo íntegro como override recuperable bajo su estilo, no lo activa automáticamente; no borra el valor anterior del acento global. Se salva copia legacy de active y, ante estado/biblioteca corruptos, se conserva texto original de recuperación. La nueva identidad Android experimental no tiene acceso automático a la sandbox de R3 anterior: R3 queda instalada y es posible exportar/importar temas .seqtheme manualmente; no se promete migración física de datos privados de otro paquete.
   
Un editor de tema/acento abierto tiene guardia de estado: cambiar el estilo invalida los callbacks antiguos y su cancelación no puede volver a aplicar el tema del estilo anterior. Preview reversible sin escritura hasta aceptación. Cambio de selección mantiene la ruta ya acreditada de R3 para cancelar contactos UI cuando cambia geometría, no invoca STOP ni reinicio del motor, no altera proyecto ni undo. PLAY/LOOP físico pendiente. No se modifica la geometría ni se reimplementan estilos.

## Paletas
Los fondos/superficies/texto referencia de #8229796073 se recuperan; el acento se ajusta solo por contraste según HybridTheme.fit. Valores efectivos:
| Estilo | Fondo | Superficie | Acento efectivo | Texto |
|---|---|---|---|---|
| HYBRID DARK | #10191E | #26353E | #FF9B76 | #DCE9EC |
| GROOVEBOX | #D9DDDF | #EEF1F2 | #9C4925 | #28333A |
| NEON DARK | #0F1013 | #24272D | #BBFF00 | #E7E9ED |
| VINTAGE AMBER | #181710 | #302B1D | #EFB552 | #E9D1A0 |
| ORGANIC | #E5DFCF | #C5CABB | #77473A | #344D40 |
| INDUSTRIAL | #323638 | #494E50 | #EEB268 | #E4E6E5 |
| MONOCHROME | #E7E7E7 | #C7C7C7 | #222222 | #222222 |
| CYBER NEON | #091724 | #162B40 | #42D9FF | #C4ECFA |
| RETRO STUDIO | #E4DFCD | #C4BFAD | #8A3025 | #30322E |

CSV incluye además card, button, muted, grid, border, note e icons. Muestra de las nueve paletas derivada de estos valores Java, en ZIP privado; no captura de Android. No se tocaron la geometría y materiales de R3, ni la lógica de audio; las diferencias de tono efectivo frente a referencia son ajustes 4.5:1 (p.ej. orange de GROOVEBOX sobre claro).
   
## Validación host
- 188 controles diferenciales: 81 combinaciones ida/vuelta 9×9, nueve reinicios originales y un reinicio personalizado, orden A custom→B original→A original→recuperar A, snapshots completos separados y conservación de B, restaurar sin borrar, migración, persistencia, preview/cancelación, .seqtheme, validación negativa, 72 combinaciones contraste y proyecto intacto.
- Regresiones agrupadas 975 controles de CORE y 676 de R3 geometría (1.651), sin repetir investigaciones. 45 comparaciones estructurales se conservan; no es una nueva campaña visual. Pruebas host de ownership, LOOP, proyectos, bancos, protección, 128 pistas/2048 compases/1M alturas lógicas, sin extender cuotas. 
- Cambios Java únicamente AppearanceUi, HybridTheme, StylePalettes. CORE, Desk/StyleGeometry, Roll, MixerPanel, PerformancePad, Plan, NoteOwnership, Output y bibliotecas exactas. No nuevos DSP, audio, muestras, merge, permisos ni infraestructura. 14 motores/66 sonidos, Felucca 4 partes/8 voces; DSP008 4 contextos; PCM24. Multiinstancia y MIDI multipista 2.0 fuera del alcance.
- Sin ART/emulador Android operativo; aceptación visual/táctil y PLAY/LOOP físico pendiente. GO experimental parcial, no aceptación física. 
   
## Protocolo físico breve
Instalar R3.1 en paralelo sin desinstalar R3. Ajustes→Apariencia→Estilos HYBRID: elegir los nueve, cada uno debe mostrar originales completos. Personalizar acento de uno, cambiar a otro, regresar al primero: original. Pulsar Personalizados: recuperar el anterior. Pulsar Restaurar: original, sin borrar. Cerrar y abrir: modo/estilo guardados. Durante PLAY/LOOP comprobar que estilo/colores cambian sin reinicio, ni notas colgadas; guardar proyecto de prueba y no convertir el original. Si hay temas personalizados en R3, exportarlos .seqtheme antes de abrirlos en R3.1. No Termux.

## APK experimental y verificación
SEQTIK-STUDIO-HYBRID-GUI-R3.1-arm64.apk: 2.145.684 B, SHA256 6f685635d81e720e5c0e740457f35d01d28def65655f8df15ff1e7fabb780299; DEX dd51813c7c9c2942f85c76111fe7922ee5c54d6dbf84d7a8c0d3b910670616aa; certificado experimental v3 3a6d92c14e01121954591eda83c68634f35adf7307a6f3fd31eabe75654660c8. org.mwave.seqtik.studio.hybridr31 / 10014 / 1.0-hybrid.3.1, ARM64 SDK31–36, alineación 16 KiB, sin permisos/backup, 43 CRC. Solo DEX, manifiesto, resources.arsc y firma cambiaron respecto R3. Ambas .so byte exactas: libns.so 09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469; libsq_dsp008.so a7d64ff42467dcc22f4f809122798aec85a49bbd7696184a76e5711963163264. Puerta de diagnóstico DEX 15/15. Total 188 nuevos + 1651 regresiones host + 15 puerta = 1854 PASS, no pruebas físicas. Firma experimental, no F00C ni Termux.
