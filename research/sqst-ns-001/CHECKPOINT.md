# SQST-NS-001 — checkpoint de investigación

Fecha UTC: 2026-12-27. Estado: IN_PROGRESS; no audio, firmware, APK ni R9 modificada.

- Base de catálogo SQST-017B: `bc86f99170828b6384e7b0586076f8f80c2fb2bd` ([SYNC](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8119822255)). 13 motores/71 presets; 72 filas con alias SAMPLE 1. No se repite acreditación binaria.
- Felucca `a099e112dafc1654127ad5c9e560257dd0d31159` (v1.8.4); gitlink Engines `9a304aac5b2c29b14f38b8c7777f2dea5531bb92` MIT; BSP `9670b5d34082700d0a7413eb6264abe1756c0ece` MPL-2.0. Verificados por árbol GitHub.
- `research/platforms` `d187f2fb33564db862219f3c155e629bd8ffd5f2` usa otro gitlink Engines `1fa016b9702a76e2767b2bd9f108333f7c46e592`: referencia de port, no sustitución de versión. PortMaster ARM64 Linux documentado, no Android ni probado en handheld.
- Host web GPL-3.0-only conserva CPU DSP C de firmware; no emula ISA. Seis motores MIT/37 presets pueden compilarse de forma independiente, pero host mínimo no conserva toda envolvente/modulación/FX. Pendiente compilación NDK y contrato.
- NDK r27d oficial: ZIP 663956036 B, SHA1 `22105e410cf29afcf163760cc95522b9fb981121` coincide con repositorio oficial, SHA256 `601246087a682d1944e1e16dd85bc6e49560fe8b6d61255be2829178c8ed15d9`, CRC íntegro. Descargado de Google sin instalación global.
- No ejecutar goldens/render en host; todos los sonidos y derivados solo en tablet. R9 y SQST-015 intactos.
