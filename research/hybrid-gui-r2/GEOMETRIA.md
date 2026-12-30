# Auditoría geométrica diferencial (host + código, NO captura Android)
Las nueve capturas R1 denunciaron errores físicos. Se usa la descripción aprobada #8233791062, no se han recuperado los nueve PNG originales en este turno; no se atribuye fidelidad de píxeles. Valores exactos de las constantes y rutas dibujadas:
| Componente | R1 | R2 | Diferencia |
|---|---:|---:|---:|
| Cabecera límite X | 248 | 212 | −14,52 % |
| Timeline ancho lógico | 1020 | 1056 | +3,53 % |
| Fondo rail edición | altura 720 | 560 | −22,22 %, centrado y contenido 11×50, 5 de borde |
| Fondo rail Mixer | altura 720 | 210 | −70,83 %, centrado con 4×50 |
| Cápsula transporte | 977 | 690 | −29,38 %, centrada desde 295 a 985 |
| Espectro altura gráfico | 224 dp + párrafo | 146 dp | −34,82 % + elimina párrafo |
| Tempo | diálogo genérico hasta 900dp | 340dp | no modal, altura chrome+contenido |
| Selector pistas | diálogo genérico hasta 900dp | 550dp | no modal, reflow |
| Instrumentos | 700dp, chrome estimado | 692dp, grupos 4 columnas, chrome medido | compactación por texto/filas y ajuste, no afirmar sin recorte |
| Dock | FrameLayout de borde completo | cápsula FrameLayout local, medida por número iconos, margen transversal exacto | 0 al cerrar todos; 56dp a densidad lógica 100% sin nombres, ancho 56–392dp (1–8) |
El margen de seguridad del Dock se mantiene para evitar interceptar la composición o transporte; visualmente no es una franja. Fondo root y workspace usa el tema. No reclamar área física sin medir T60. Todas las rutas de dibujo/edición de Pistas comparten LANE_LEFT/LANE_WIDTH; los demás mapeos transformados R1 intactos.
Materiales: nueve perfiles de radio/relieve/tipografía (no texturas), colores claros más distintos. El relieve se acota para mantener contraste 4.5:1 en extremos y estados no dependen solo de color. Los perfiles antiguos/importados conservan sus bytes y preferencias. Se comparan 72 combinaciones. 
