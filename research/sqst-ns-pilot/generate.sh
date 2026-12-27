#!/bin/bash
set -eu
cd "$(dirname "$0")"
python3 prepare.py
cp resources.h out/felucca_samples.h
cd out/source
mkdir -p build/gen
python3 tools/gen_aa_font.py build/gen/ui_fonts.h --preset inter-tight
python3 tools/gen_aa_icons.py build/gen/ui_icons.h
python3 tools/gen_aa_keycaps.py build/gen/ui_keycaps.h
python3 tools/gen_ui_palettes.py build/gen/ui_palettes.h
python3 tools/gen_tables.py build/gen/felucca_tables.h
python3 tools/gen_fm6_patches.py build/gen/felucca_fm6.h
