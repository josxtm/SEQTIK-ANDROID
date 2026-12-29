# L6 STUDIO R08.1 — Icono original adaptativo

Base R08: fc3371ed537ed73fa37ed6421132bcd2618790ab. El único cambio de producto es la identidad visual de launcher y la identidad experimental de instalación (studio.l6.r081, 11, 0.8.1). R08 original intacta; instalar al lado, sin borrar datos ni desinstalar versiones históricas. No se toca MIDI, HARDWARE, MIXER, EDITOR, LFO, firmware o SEQTIK STUDIO.

Diseño SVG original local: fondo antracita #20272B, cuerpo simplificado, seis encoders con anillos #F1A550, botones azul suave #88ACBD, LED #F48F85. Sin logotipo oficial. No se utilizó ningún servicio de imágenes.
- Fuente editable: branding/l6-studio-icon.svg, foreground y variante redonda; generador reproducible Python/Inkscape local.
- Android 23–25: dos PNG (normal y redondo) por ldpi/mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi, tamaños 36/48/72/96/144/192.
- API 26+: recursos adaptativos normal y redondo, fondo separado y foreground VectorDrawable 108×108dp.
- API 33+: capa monocromática para iconos temáticos cuando el launcher lo admite.
- Simulación local de tres máscaras y muestras pequeñas, no captura física: icon-masks.png.

Pruebas: test/check_icon.py rechazó R08 por falta de android:icon; supera la fuente nueva y la presencia de 12 PNG y cuatro XML adaptativos dentro del APK. Build Tools 35 / Platform 35 / JDK21: ocho suites JVM existentes PASS, firma APK v1/v2/v3 PASS, CRC ZIP PASS, minSDK23 target35 sin permisos. API 26 y 33 XML inspeccionados con aapt. No pruebas físicas, instalación Android ni comprobación de launcher real; controles visuales originales no cambiados.

APK: L6-STUDIO/entrega/L6-STUDIO-R08.1.apk.

MASCARAS: simulación local. Circular: 72 píxeles de borde antialias fuera de máscara a escala 10×, sin recorte perceptible de los seis encoders. Redondeado y cuadrado: 0. No constituye prueba física.
