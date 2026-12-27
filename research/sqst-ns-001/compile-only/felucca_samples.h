/* Compile-only external resource declarations, NOT sample content; do not link.
 * Counts/labels per pinned generator and SQST-017B. SLICE structures absent on purpose.
 * Original build/gen/felucca_samples.h MUST replace this on an admitted tablet build.
 */
#pragma once
#ifndef NS_DECLARATIONS_ONLY
#error "compile-only header cannot enter a runnable build"
#endif
extern const uint8_t SMP_DATA[];
extern const smp_zone_t SMP_ZONES[];
extern const smp_set_t SMP_SETS[5];
extern const preset_t SMP_PRESET_TABLE[5];
extern const uint8_t SMP_SET_ORIG[5];
extern const char *const SMP_SET_NAMES[5];
#define SMP_NSETS 5
#define SMP_NPRESETS 4
#define SMP_PERC_SLOT 4
#define SMP_NALIAS 1
#define SMP_SET_NAMES_INIT "PIANO","PIANO","FLUTE","SAX","PIANO"
#define SLC_BREAK_INIT {0}
#define SLC_PIANO_INIT {0}
