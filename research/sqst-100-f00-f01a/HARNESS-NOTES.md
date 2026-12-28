# Conservación de resultados negativos
1. Preparación arnés Java source-file: FAIL de compilación del arnés por import estático perdido al reunir clases. No se ejecutó código de producto.
2. Segundo intento: import estático restaurado, launcher source-file eligió Plan y no encontró main. No ejecutó diagnóstico.
3. Compilación con módulo JDK compiler 21.0.13.1 (sin instalar herramienta) y ejecución explícita Probe exit 0. Se conservan 4 brechas R7 y 3 F08. No se modifica fuente ni se renderiza audio. Logs de preparación conservados localmente; resumen sanitizado sin paths internos.
