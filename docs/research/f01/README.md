# SEQTIK F01-B — investigación técnica independiente

**Versión 1.0 · 2026-12-09 UTC · DotJav · Verificación documental; hardware no medido.**

- [Informe: MIDI nativo Android](ANDROID-MIDI.md)
- [Compatibilidad de equipos y cableado](EQUIPOS-Y-RUTAS.md)
- [Comparativa funcional y alcance por fases](REFERENCIAS-FUNCIONALES.md)
- [Matriz de pruebas F01](MATRIZ-PRUEBAS-F01.md)
- [Riesgos y decisiones](RIESGOS-Y-RECOMENDACIONES.md)
- [Prioridades para CODEXJAV](HANDOFF-CODEXJAV.md)
- [Fuentes originales](FUENTES.md)

Se recuperaron el paquete maestro F00 v1.0 y la adenda autorizada; el ZIP coincidió con la huella declarada en la adenda, superó CRC y 11/11 huellas internas. Se usaron F00 v1.0 y la adenda como referencia de alcance, no los borradores POLYFLOW históricos. No se república el ZIP, originales visuales, capturas ni referencias privadas. Base del repositorio al abrir el encargo: `488a0f77237028d2e2ce362e9a3796a1e7cd70b6`.

**Resultado:** investigar antes de diseñar el motor: el primer hito es un probe instalable, con identidad visual, USB/BLE, Note On/Off, PANIC y diagnóstico. Importa comprobar el recorrido real del mensaje en ambos transportes. CODEXJAV implementa; DotJav hace revisión independiente; DOTJOS supervisa y acepta; las pruebas físicas corresponden al operador autorizado. Este lote no contiene código de app, APK, resultados físicos ni declaración de cierre de F01.
