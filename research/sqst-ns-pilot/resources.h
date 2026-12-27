/* SPDX-License-Identifier: GPL-3.0-only
 * Android host metadata adapted from tools/gen_samples.py (Felucca 1.8.4,
 * Copyright 2026 Leo Kuroshita, Hügelton Instruments). No sample bytes.
 * Only the standalone regression process can admit the original payload.
 */
#pragma once
#define SMP_NSETS 5
#define SMP_NPRESETS 4
#define SMP_PERC_SLOT 4
#define SMP_NALIAS 1
#define SMP_SET_NAMES_INIT "PIANO","PIANO","FLUTE","SAX","PIANO"
static const char *const SMP_SET_NAMES[]={SMP_SET_NAMES_INIT};
static const uint8_t SMP_SET_ORIG[]={0,0,2,3,0};
static const smp_set_t SMP_SETS[]={{"PIANO",0,5},{"PIANO",0,5},{"FLUTE",5,3},{"SAX",8,3},{"PIANO",0,5}};
#define PIANO_META {"PIANO",{0,0,0,1,127,0,0,0},{0,127,127,70},0,0}
static const preset_t SMP_PRESET_TABLE[]={
    PIANO_META, PIANO_META, {"FLUTE",{2,0,0,1,127,0,0,0},{12,80,120,60},0,0},
    {"SAX",{3,0,0,1,127,0,0,0},{12,80,120,60},0,0}, PIANO_META
};
static smp_zone_t SMP_ZONES[11];
static const uint8_t *ns_material;
static uint8_t ns_resource_byte(uint32_t pos){
    if(!ns_material || pos>=126244u)abort();
    return ns_material[pos];
}
