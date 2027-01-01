# Prueba física dirigida (T60 Pro)
1. Instala la APK experimental sin desinstalar HYBRID R3.2. No es actualización de la estable. Mantén volumen bajo y prueba sin instrumentos externos.
2. En Instrumento → FMX · Diagnóstico / Importar, importa FM1_SYNTH_LAB_v1.fmx.json (629783 B) y FM1-FLOW-LAB-002-0.3.0-aarch64.aot (64276 B), los originales ya probados en FLOW LAB. Elige almacenamiento interno / Download o Documents, no Drive en el selector. El indicador debe decir PIN_VERIFIED. No es necesario instalar otra app ni Termux.
3. Selecciona FM1 SYNTH LAB · FMX. Abre Piano Roll, introduce notas de 1/4 o 1/8, prueba teclado/preescucha. Ajusta Cutoff, osciladores y Release. Los controles que llevan ×10/×100 son valores escalados (Cutoff 32000 = 3200 Hz, Resonance 180 = 1,8).
4. Prueba PLAY y LOOP, STOP, una automatización de Cutoff por pasos, Mute/Solo y PAN. Añade pista Felucca con una nota distinta; verifica que ambas suenan a la vez. No más de 4 gates FMX ni otra pista FMX simultánea.
5. Guarda localmente, reabre, comprueba los eventos y valores; alternativamente importa el ejemplo .seq del expediente. Es un patrón original de control, no una canción comercial.
6. Después de cada caso: STOP → Instrumento → FMX · Diagnóstico / Importar → Exportar diagnóstico ZIP. Elige destino interno y envíame el ZIP. Por cada sesión se guarda el último recibo, no todas las históricas. No se incluye audio.
7. Si algo falla, conserva el ZIP y dime qué se oyó. No repetir FLOW LAB ni instalar otra APK.
