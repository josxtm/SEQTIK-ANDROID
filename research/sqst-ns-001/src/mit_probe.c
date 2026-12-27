/* SPDX-License-Identifier: MIT
 * DOTJOS SQST-NS-001: compile/link and metadata only. No render is executed.
 * Upstream source remains at its pinned revision. Pattern follows upstream fe_host.c.
 */
#include <stdint.h>
#include <stddef.h>
#include "fe_tables.h"
#define NVOICE 8
#define NPART 4
#include "felucca_engine.h"
enum { P_ATK, P_REL, P_FTYPE, P_E0, P_E1, P_E2, P_E3, P_E4, P_E5, P_E6, P_E7, P_COUNT };
typedef struct track { int16_t p[P_COUNT]; voice_t v[NVOICE]; } track_t;
static track_t trk[NPART];
#include "dsp.c"
#include "eng_analog.c"
#include "eng_phase.c"
#include "eng_lofi.c"
#include "eng_trio.c"
#include "eng_wheel.c"
#include "eng_noise.c"
#define API __attribute__((visibility("default")))
static const struct { unsigned id; const engine_t *e; } rows[]={
 {0,&ENG_ANALOG},{2,&ENG_PHASE},{3,&ENG_LOFI},{6,&ENG_TRIO},{7,&ENG_WHEEL},{11,&ENG_NOISE}
};
static const engine_t *find(unsigned id) {
 for (size_t i=0;i<NELEM(rows);i++) if(rows[i].id==id)return rows[i].e;
 return 0;
}
API unsigned ns_mit_presets(unsigned id){const engine_t *e=find(id);return e?e->npresets:0;}
API const char *ns_mit_name(unsigned id,unsigned p){const engine_t *e=find(id);return e&&p<e->npresets?e->presets[p].name:0;}
API int ns_mit_valid(unsigned id,unsigned p,unsigned param,int value) {
 const engine_t *e=find(id);
 return e&&p<e->npresets&&param<8&&value>=e->edit[param].min&&value<=e->edit[param].max;
}
API unsigned ns_mit_rate(void){return FS;}
API unsigned ns_mit_block(void){return CTL;}
/* Referencing actual render function proves it is present in the linked object.
 * Does not call the engine or create PCM. Not a public rendering endpoint. */
API int ns_mit_has_render(unsigned id){const engine_t *e=find(id);return e&&e->note_on&&e->render;}
