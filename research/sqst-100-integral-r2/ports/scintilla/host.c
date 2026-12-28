/* SPDX-License-Identifier: GPL-3.0-only */
/* Owner-bound candidate, not an admitted instrument. No bundled patch ROM.
 * The future admitted native provider supplies an original trusted patch. */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include "sc_synth.h"
typedef struct {pthread_t owner;int configured;sc_synth_t state;} ScHost;
ScHost *sc_host_create(void){ScHost *h=calloc(1,sizeof *h);if(h)h->owner=pthread_self();return h;}
static int owns(ScHost *h){return h&&pthread_equal(h->owner,pthread_self());}
/* Source-only: patch is a trusted native struct, not a byte parser. */
int sc_host_configure(ScHost *h,const sc_patch_t *trusted){
 if(!owns(h)||!trusted||h->configured||trusted->polyphony<1||trusted->polyphony>SC_VOICES)return -1;
 sc_init(&h->state,trusted);h->configured=1;return 0;
}
int sc_host_note(ScHost *h,int pitch,int velocity){if(!owns(h)||!h->configured||pitch<1||pitch>127||velocity<0||velocity>127)return -1;if(velocity)sc_note_on(&h->state,pitch,(velocity*65536+63)/127);else sc_note_off(&h->state,pitch);return 0;}
int sc_host_release(ScHost *h){if(!owns(h)||!h->configured)return -1;sc_all_off(&h->state);return 0;}
int sc_host_render(ScHost *h,int32_t *out,unsigned frames){if(!owns(h)||!h->configured||!out||frames<1||frames>128)return -1;memset(out,0,frames*2*sizeof *out);sc_render(&h->state,out,frames);return 0;}
int sc_host_destroy(ScHost *h){if(!owns(h))return -1;free(h);return 0;}
size_t sc_host_size(void){return sizeof(ScHost);}
