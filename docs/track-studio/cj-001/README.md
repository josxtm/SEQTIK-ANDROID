# TRACK STUDIO V0.2 · Diseño de CODEXJAV

**TS-CJ-001 · Para revisión de Dirección y DOTJOS.** [Encargo](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7749911748) · [Acuse](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750041866) · [Reparto con DOTJAV](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750002032)

Cinco láminas SVG estáticas. Reproducen a mano una ventana del fixture sintético para revisar jerarquía, densidad y coherencia. No hay aplicación ejecutable, conexión, captura de una GUI funcional ni decisión de implementación en esta entrega.

![Arrange con seis pistas MIDI y dos clips de referencia durante los primeros cuatro compases](arrange.svg)

| [Piano · escritorio](piano.svg) | [Steps · tableta apaisada](steps.svg) |
| --- | --- |
| ![32 notas de bajo, alturas 36 a 39](piano.svg) | ![Seis pistas MIDI en 16 columnas, paso 9](steps.svg) |
| [Mixer · escritorio](mixer.svg) | [FM1 · escritorio](fm1.svg) |
| ![Ocho tiras locales sin señal](mixer.svg) | ![Canales de origen sin destinos asignados](fm1.svg) |

## Decisiones de diseño tras revisar #46 y #47

- [TS-01](../TS-01-RESEARCH.md) en `3bbe821a07d8a82f86d55d34d5836c703b50d8f9` fija la dirección visual oscura y la comparación. Propongo una franja de comparación en Arrange. Mostrar disponibilidad por fuente. Aquí solo hay notas y referencias de clips. Para original y reconstrucción indicar ausencia, y para stems indicar duración sin simular una onda. Si llega audio autorizado, diferenciar picos reales con procedencia de los bloques sin señal.
- [TS-02](../ts02/README.md) en `c3a5a05b45b61b552c0b15e5ba41511702701cb4` concreta campos distintos del ejemplo de #46. Para el adaptador usar únicamente el fixture de #47. Posición de clip en muestras del proyecto (48 kHz), recorte en muestras del recurso (44,1 kHz). Los dos bloques duran 4 s y empiezan en los compases 1 y 2. Evitar confundir los relojes o estirar los clips después de un cambio de tempo.
- La mera importación de [reference.mjs](../ts02/reference.mjs) ejecuta sus pruebas. Tras habilitación, extraer el fixture en preparación de pruebas aislada, validar y guardar una instantánea con SHA de origen. Consumirla mediante adaptador local de solo lectura. Excluir el oracle del paquete de navegador. Sin importación de archivos arbitrarios, ProjectJson v1 ni exportación.
- DOTJAV conserva aritmética, validación, vectores, análisis, dependencias y licencias. Antes de incorporar dependencias, revisar el dictamen y fijar las versiones autorizadas. Ningún widget o recurso de terceros incorporado en estas láminas.

## Un proyecto y una sola posición

La propuesta para React/TypeScript separa proyecto inmutable y estado de sesión. El contenedor conserva el tick entero, ID de pista, vista, intervalo visible y ajustes locales por ID. Los paneles leen la misma sesión. Al cambiar de pestaña se conserva la selección. El canal 10 compartido por tres pistas no sirve como clave.

La cabecera expresa compás y pulso desde 1 y tick desde 0. En las cinco láminas, tick 5760 = 002 . 03 . 000 = paso 09 del segundo compás. El cursor ámbar marca ese instante. En Mixer y FM1 basta la cabecera. La nota de referencia es `midi-3 / n3-5760`, altura 36 (C2 bajo la convención C4 = 60), duración 240, velocidad 90. El color menta identifica la selección y se acompaña del número y nombre en cabecera.

| Vista | Interacción prevista | Si faltan datos |
| --- | --- | --- |
| Arrange | Seleccionar por nombre, mover el cursor en la regla, ampliar alrededor del cursor y desplazar la ventana sin alterar el tick. | Fuera de ventana, indicar la dirección del cursor y ofrecer centrarlo. |
| Piano | Dibujar intervalos semiabiertos por altura y duración, recortados solo en pantalla. Seleccionar una nota muestra ID, tick, duración y velocidad. | Con un stem seleccionado, conservar selección y ofrecer elegir pista MIDI. |
| Steps | Mostrar los inicios en 16 celdas de 240 ticks por compás. Al seleccionar celda listar todos los inicios y sus desplazamientos exactos. | Celda vacía mueve el cursor al inicio de celda. No crea una nota. |
| Mixer | M y S compartidos con Arrange. Fader local por pista. Con algún solo, destacar solo las pistas en solo sin mute. Mute prevalece. | Sin vúmetros simulados ni persistencia en el proyecto. |
| FM1 | Tabla informativa de canales del fixture. Mantener DISCONNECTED y ningún destino. | Sin exploración, armado, envío o acceso a dispositivos. |

En escritorio se proponen 1440 × 900. En tableta de 1024 × 768 se compacta la cabecera y se reservan 44 × 44 px por celda. En anchos menores conservar nombres y cabecera visibles, con desplazamiento horizontal de la rejilla y tiras. Dar foco visible, navegación de pestañas por flechas, activación con teclado y toque, y alternativas de botón a los gestos de zoom. Anunciar pista, posición y estado M/S en texto. Al mover la regla con teclado, usar flechas por paso e Inicio/Fin para los extremos. En el extremo exclusivo mostrar FIN sin inventar un compás 129.

## Pruebas de aceptación propuestas · pendientes de habilitación

| ID | Acción | Resultado verificable |
| --- | --- | --- |
| CJ01 | Cargar en frío sin red externa | 128 compases, 8 pistas, 3200 notas. Ningún permiso, reproducción, salida o solicitud externa. |
| CJ02 | Ir a 5760 y recorrer las cinco pestañas | Misma posición y selección. En Piano, 32 notas de bajo en los cuatro primeros compases. En Steps, ocho inicios de bajo por compás. |
| CJ03 | Ampliar, desplazar, centrar y cambiar de vista | Mismo tick y nota. Al pasar de 245759 a 245760 la cabecera cambia de 141 a 138,5 BPM. En 491520 indica FIN. |
| CJ04 | En copia de prueba, añadir inicio en 5761 y abrir paso 09 | Dos inicios con offsets 0 y 1, sin reescritura. Comprobar igualdad del proyecto antes y después de navegar. |
| CJ05 | Seleccionar BASS STEM y visitar Piano, Steps y FM1 | Sin notas inventadas, canal ni destino. Conservar pista hasta nueva selección explícita. |
| CJ06 | Alternar M/S de KICK y CLAP y variar fader | Estados independientes pese al canal común. Arrange refleja M/S. Recargar restaura ajustes locales. |
| CJ07 | Repetir CJ02 con teclado y toque en ambos tamaños | Sin controles tapados, foco visible, posición legible y sin depender del color. |

Tras decisión explícita de Dirección y revisión de dependencias, registrar SHA, entorno, comandos reales de compilación y pruebas, salidas, capturas por vista y límites. No activar CI, modificar Android, #44/#45, main, permisos o workflows, ni fusionar. La revisión de estas láminas no acredita rendimiento, accesibilidad o interacción real.

[Comprobaciones documentales realizadas](checks.md)
