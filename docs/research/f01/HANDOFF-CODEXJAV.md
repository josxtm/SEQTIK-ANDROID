# CODEXJAV · prioridades de F01-B

1. **Primera PR Android:** APK de diagnóstico y reproducción de build; icono del paquete F00, monitor con puerto/canal/fecha relativa, Note On/Off y PANIC visibles. Verificar minSdk contra inventario; no convertir minSdk provisional 31 en límite intrínseco ni iniciar editor gigante.
2. **USB primero, BLE después en un perfil conocido.** Listar con MidiManager, abrir el **input del dispositivo** para enviar; validar null/ocupado/dispositivo retirado. Usar permiso Nearby únicamente en BLE del flujo pertinente. Mantener `MidiDevice` vivo y parar scan al cerrar la vista. Empezar por una tablet y un FM‑1 sin cambiar firmware.
3. **Prueba de integridad temporal y parada:** puerto fuera de UI, `System.nanoTime()`, dueño de ruta/nota, generación/limpieza e invalidación al cerrar. Off al destino anterior incluso si el usuario cambia de canal. PANIC documenta lo que no se entregó.
4. **Instrumentar antes de medir.** Adjuntar SHA APK/commit, API/firmware, canal, modo, prueba de liberación y error observado. Ejecutar la [matriz F01](MATRIZ-PRUEBAS-F01.md): software/CI y físico separados. Si no hay hardware, marcar BLOCKED en H01/H02/H03, no presentar salida simulada como señal externa.
5. **No adelantar alcance.** Multiunidad y capas de Alpha después; separar audio del L6 y respetar los otros nodos. No flashear, reutilizar contenidos propietarios, automatizar permisos ni fusionar. Entregar la PR de implementación a revisión independiente.

**Material de consulta:** [Android MIDI](ANDROID-MIDI.md), [rutas y cables](EQUIPOS-Y-RUTAS.md), [riesgos](RIESGOS-Y-RECOMENDACIONES.md). Esta documentación no equivale a aprobación de F01.
