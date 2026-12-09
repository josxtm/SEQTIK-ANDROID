# Estado SEQTIK-PR

09/12/2026 — Fase 0 iniciada.
- Se comprobó repositorio público josxtm/SEQTIK-ANDROID, main 488a0f77237028d2e2ce362e9a3796a1e7cd70b6; cinco PR abiertas (#1, #2, #3, #6, #7) en consulta.
- Leído plan maestro revisión 891f642fdd4a00d564a6594d152d9e9a80165295 y buzón SYNC #5; los roles/horarios se toman de dichas fuentes y no se cambian. F01-A #6 tiene evidencia CI reportada en plan; no cerrar F01 desde el visor.
- ZIP privado AgendaPR 0.1.2-alpha recuperado, SHA-256 cef9286b7fc928b16b162594c8c7eeae7eb9df5e21452a1457d740b10bc786ae, CRC correcto, contiene index.html y coordination-events.json. HTML inspeccionado: modelo FM1 específico, rutas y registros de coordinación requieren sustitución por fuentes SEQTIK; motor SVG original conservable. No se ha modificado ni publicado el ZIP.
- Branch independiente y documentación solamente. Próximo hito: adaptar datos y topología sobre la copia privada original, comprobar mensajes SYNC con referencias y no inventar nodos/estados, construir shell propio. No se han alterado horarios, tareas, PR ni archivos de otros agentes.

## 09/12/2026 — Ventana de paquetes e instalación limpia
Directiva del propietario: mapa grande como pantalla principal, arrastre libre, no conservar ajustes entre instalaciones, APK directamente instalable. Se sustituye requisito de certificado permanente por firma debug automática; no existe APK sin firma instalable en Android. Sin kit Termux ni exportación de configuración.

Se recuperó y verificó SHA-256 del ZIP privado 0.1.2 de AgendaPR: cef9286b7fc928b16b162594c8c7eeae7eb9df5e21452a1457d740b10bc786ae. Aplicado parche propio de layout sobre copia local del HTML: mapa expandido inicial, modo normal 92dvh en vez de 320px, carril de botones estrecho, SVG ocupa área restante, detalle emergente sin reducir superficie, conserva clamp por CTM. No se publica HTML privado ni se altera maestro.

Chromium headless, fetch simulado (PR vacías, horarios vacíos, otros endpoints 404), almacenamiento simulado, eventos táctiles CDP sobre renderer original: 1536×960 -> SVG expandido 1480×931, normal 1072×852; 800×1200 -> 744×1171, normal 672×1049; 360×800 -> 312×771, normal 254×682. En cada tamaño se arrastró CHOA desde una esquina a la opuesta, comprobando posición dentro de 12px del objetivo, CHOCOR sin movimiento, apertura/cierre de panel de nodo sin modificar tamaño SVG, 0 errores JS. Se utilizan nodos de la base original exclusivamente para pruebas de geometría, no como topología de SEQTIK. Navegación real del navegador bloqueada por entorno (ERR_BLOCKED_BY_ADMINISTRATOR), pruebas mediante set_content; no se certifica red ni WebView Android. Cables y animaciones no revalidados en este lote.

Parche versionado en ui/. Pendiente adaptar fuentes/roles de SEQTIK, pruebas del flujo de paquetes y CI Android. Sin APK nueva. No se modifica AgendaPR, SEQTIK musical, SYNC ni horarios.
