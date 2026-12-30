# Inventario estático de paneles y flujos (sin ART)
Se revisaron las entradas de Desk, Roll, MixerPanel, Studio y cada UI. PanelDock calcula anchura preferida/altura de chrome y cuerpo; SeqDialog usa ancho de perfil para calcular columnas, reflow en cambio de tamaño, scroll ponderado y footer visible. No garantizar que cada texto/panel encaje a todas las densidades sin Android.
| Vista/panel | R2 y límites |
|---|---|
| Pistas | ancho 212, M/S, número/icono/nombre/instrumento, badge de parte preparada real, miniaturas notas. |
| Piano Roll | transform R1 intacta, VEL/avanzado y scroll circular. |
| Drum Grid | mapeo real preservado y pasos sin rediseñar DSP. |
| Teclado | original multitáctil, ninguna nota/evento añadido. |
| Mixer | vertical original, rail contextual corto, MASTER intacto. |
| Tempo | flotante 340dp, draft, +/-/teclado numérico/knob, STOP y comprobar proyecto/BPM. |
| Espectro | 396dp, gráfico 146dp, Frame real, actualización solo visible. |
| Pistas / instrumento / presets | perfiles 550/692/500dp, no dim, grupos Felucca/DSP008/PCM/Pista/DOCK. Long press y selector conservan texto completo. |
| Parámetros DSP | 540/500dp, grupos síntesis/FX, cap y dial, selectores discretos y detalle original. |
| XCHORD, PLAY | principales flotantes y menú composición flotante nuevo, propuestas/ayuda/entrada anterior conservadas. |
| Swing, Humanizer, Generative | principales flotantes, revisión de resultados/confirmaciones coherentes con contratos. |
| Song Arranger | principal flotante, patrones/escenas/bancos auxiliares modales; confirmaciones de sustitución críticas quedan modales. |
| Automatización | principal y punto flotantes; eliminación usa diálogo crítico. |
| Biblioteca/DOCK | catálogo y detalle flotantes, rutas de investigación no asignables. |
| Producción local | principal flotante; Sample Editor y confirmación de proyecto importado conservan modal, SAF nativo. |
| FM1 Connect / Universe | principales flotantes, capacidades flotante; MIDI Learn borrador modal y permisos existentes. |
| Live Performance | flotante, no se amplían rutas. |
| Performance Pad / asignación | perfil 820/700dp, base con 48dp toolbar/shortcuts, centro y geometría QA10, 4–16; no scroll de rejilla, IME pendiente. |
| Apariencia/tema/rueda | 610/600/390dp, preview reversible, .seqtheme v1. |
| Ajustes y Dock | flotantes, acciones originales. |
| Recursos | flotante, etiquetado instantánea y botón Actualizar; diagnóstico sellado y QA con autorización/ruta original. |
| Confirmaciones / entrada de texto / SAF | conserva modal donde la operación puede sustituir o guardar estado; no se ocultan botones. |
