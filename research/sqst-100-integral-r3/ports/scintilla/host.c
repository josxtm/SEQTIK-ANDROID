/* SPDX-License-Identifier: GPL-3.0-only */
/* Owner-bound candidate, not an admitted instrument. No bundled patch ROM.
 * The future admitted native provider supplies an original trusted patch. */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include "sc_synth.h"
typedef struct ScHost {pthread_t owner;int configured;sc_synth_t state;} ScHost;
ScHost *sc_host_create(void){ScHost *h=calloc(1,sizeof *h);if(h)h->owner=pthread_self();return h;}
static int owns(ScHost *h){return h&&pthread_equal(h->owner,pthread_self());}
/* Provenance review: no accepted non-ROM original patch in this revision.
 * A license header on generated records is not provenance for ROM bytes.
 * Keep configuration closed until an independently licensed, pinned source
 * and its exact mapping to sc_patch_t pass the separate admission. */
static const int SC_PATCHES_ADMITTED=0;
int sc_host_candidate_receipt(unsigned origin,const char *license,const char *sha){
 if(origin!=2||!license||!sha||strlen(sha)!=64||(!strcmp(license,"GPL-3.0-only")?0:strcmp(license,"BSD-2-Clause")))return -1;
 for(unsigned i=0;i<64;i++)if(!((sha[i]>='0'&&sha[i]<='9')||(sha[i]>='a'&&sha[i]<='f')))return -1;
 return SC_PATCHES_ADMITTED?0:-1;
}
int sc_host_patch_status(ScHost*h){return owns(h)?h->configured:-1;}
/* Source-only: patch is a trusted native struct, not a byte parser. */
int sc_host_configure(ScHost *h,const sc_patch_t *trusted){
 if(!SC_PATCHES_ADMITTED||!owns(h)||!trusted||h->configured||trusted->polyphony<1||trusted->polyphony>SC_VOICES)return -1;
 sc_init(&h->state,trusted);h->configured=1;return 0;
}
int sc_host_note(ScHost *h,int pitch,int velocity){if(!owns(h)||!h->configured||pitch<1||pitch>127||velocity<0||velocity>127)return -1;if(velocity)sc_note_on(&h->state,pitch,(velocity*65536+63)/127);else sc_note_off(&h->state,pitch);return 0;}
int sc_host_release(ScHost *h){if(!owns(h)||!h->configured)return -1;sc_all_off(&h->state);return 0;}
int sc_host_render(ScHost *h,int32_t *out,unsigned frames){if(!owns(h)||!h->configured||!out||frames<1||frames>128)return -1;memset(out,0,frames*2*sizeof *out);sc_render(&h->state,out,frames);return 0;}
int sc_host_destroy(ScHost *h){if(!owns(h))return -1;free(h);return 0;}
size_t sc_host_size(void){return sizeof(ScHost);}
