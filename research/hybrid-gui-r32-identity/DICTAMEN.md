# HYBRID GUI R3.2 · Identidad de estilos

GO experimental para comprobación en tablet. [Directiva](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8271896081). Base R3.1 5fe6426dba0897655c5d6e22ab26f62dd3925fe0, staging SHA256 84fb52c3aa5b9c9ae1dd99b846082f0e130d057a671431fbe2e9052866c42d6d. Fuentes ns-studio/src idénticas antes de editar. Referencia privada SEQTIK-disenos.zip 1335967 bytes SHA256 08be037047f9cee2cbb7c39338bbad207ecb3ea25af6c4b10572a66ee361125e. CRC y 20/20 entradas contrastadas con inventario R3. Sin incluir los originales privados.

## Selector y evidencia

[Selector anterior](selector.png) en 1920 × 1200. ID 6 sí presente, séptima tarjeta, mismo pictograma y hexadecimal en vez de descripción. En ventanas estrechas el número de columnas variaba después de dibujar. El séptimo elemento podía quedar debajo del área visible. En el [ensayo previo al ajuste de ancho](before-reflow.png) se corta MONOCHROME. No se puede atribuir al propietario una configuración concreta. Además, R3.1 usaba accent sobre el mismo accent en botones superiores seleccionados de Papel y Cyber y heredaba ocho colores de pista del tema claro. Ahora el texto se calcula sobre el relleno, los ocho valores por defecto son grises en Papel y se mantienen las preferencias individuales. No se han alterado las cuatro bases de cada paleta. Los colores expresamente elegidos y las muestras de otros temas en el selector pueden conservar color.

Apariencia → Estilos HYBRID → MONOCHROME, Papel · Blanco y negro. Primera fila completa, demás tarjetas en una o dos columnas según medida y escala. Mismos IDs persistidos, muestras propias y scroll nativo. Código común StyleFace, sin nuevas acciones musicales. Los gestos continúan usando las mismas transformaciones inversas.

|Perfil|Rasgos comprobables y referencia aplicada|
|---|---|
|HYBRID DARK|Lienzo C, cápsulas lisas y marcas de subdivisión en bordes|
|GROOVEBOX|Máquina B, teclas elevadas, filete de luz, LCD, dial con escala|
|NEON DARK|Grafito A, planos rectos, guía fina y selección lateral|
|VINTAGE AMBER|Display de siete segmentos, pulsadores con estrías, barrido de escala|
|ORGANIC|Pastel, superficies curvas, arco de grupo y dial de puntos|
|INDUSTRIAL|Torre G, carriles dobles, remaches, fader estriado y tiras verticales|
|MONOCHROME|Papel F, serif, tramas, inversión de tinta, divisiones discontinuas|
|CYBER NEON|Chaflanes opuestos e inserciones luminosas cortas|
|RETRO STUDIO|Contador de rodillos partido, marcos dobles y controles clásicos|

Pads E y Aluminio I orientan relieves. Estudio H inspira la lectura de las notas del modelo. Órbita D y Dúo J se conservan como referencias futuras. No existe correspondencia uno a uno entre diez maquetas y nueve estilos.

## Pruebas y lectura de la matriz

[Color](Tracks.webp) · [Gris](Tracks-gray.webp) · [Selector](Styles.webp) · [81 entradas](matrix.csv) · [Geometría](geometry.csv). Para cada vista existe un par de láminas WebP. Orden por ID de izquierda a derecha. Robolectric 4.14.1 con gráficos nativos Android API 34 en host, 1920 × 1200. Render de las clases que se empaquetan, sin ART de tablet. Proyecto neutro constante de seis pistas y 48 eventos, catálogo del staging, canales sin medición N/D. Parámetros DSP BASS303 de fábrica sin invocar audio. Panel Dock con parámetros minimizados. La distinción de hashes comprueba que los fotogramas difieren, no certifica por sí sola el reconocimiento visual. Se revisó la comparación en gris y se corrigieron el relleno del canal seleccionado, el marcador azul y el corte de etiquetas. Queda la aceptación visual del propietario.

[Render.java](Render.java) y [resultado](render3.log). 81 pulsaciones reales de tarjetas desde los nueve perfiles, recuperación de preferencia, igualdad del proyecto, estado de LOOP y referencia Output preservados, cancelación de captura de región y zoom al cambiar. Hilo de audio sin iniciar. STOP registrado en las cinco vistas por estilo. Reflujo a 280, 470 y 610 dp con altura reducida a 325 dp, escalas 80/100/120 y texto 125 %. Sin teclado de sistema real. TestR3Geometry 676 comprobaciones incluidas inversiones de coordenadas y Pad, TestStylePalettes 188 incluidas 81 transiciones y 72 combinaciones. Otros registros cubren CORE, Smart GUI, cuotas, publicación y pads. No se repitió el inventario histórico completo de controles ni se da por probado todo gesto físico.

## Entrega y comprobación T60

SEQTIK-STUDIO-HYBRID-GUI-R3.2-arm64.apk · 2162068 B · SHA256 edcd5287636dfb14939cd8ded0039d0e8ac20520c34a17750a28a5ede6e3fbf2. DEX 3ccb8bbe7a4370268ebcaccf2f2eb7f9eec6749ba2bd2d2d1023d833f01e2944. Paquete org.mwave.seqtik.studio.hybridr32, 10015, SDK 31–36, v3 experimental independiente, ARM64 16 KiB, sin permisos, backup ni captura de audio. [Firma](signature.log) · [admisión](apk-final.log) · [pines reales del DEX](pin-final.log). No se tocó CORE, DSP, cuotas ni reproductor. 128 pistas, 2048 compases, 1M alturas lógicas, 14 motores y 66 sonidos. Las bibliotecas coinciden byte a byte con R3.1. No se comparte el almacén de preferencias entre paquetes independientes.

En T60 conservar R3.1. Abrir la misma copia local del proyecto, comparar cinco vistas y cuatro paneles por estilo. Reducir y maximizar el selector con IME abierto, comprobar la primera fila, cerrar y reabrir. Personalizar acento por HSV/HEX/RGB, volver al original, recuperar personalización y contrastar favoritos, recientes, .seqtheme y color de pista/pad. Probar cambio de estilo durante PLAY/LOOP y contactos simultáneos, comprobar continuidad, ausencia de notas colgadas, STOP, Panic, guardado y reapertura. Registrar incidencias visuales, latencia y estabilidad en tablet. Sin aceptación física ni inicio de 2.0.
