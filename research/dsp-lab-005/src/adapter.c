/* SPDX-License-Identifier: GPL-3.0-only
 * Compile once per F04 provider. Preserve the exact track_t prototype. */
#include "bench.h"
#ifdef HOST_GUARD
#include "provider.c"
#else
#include "model.h"
#endif
#ifdef SLOOP
#define RUN sq_slds_block
#define BRIDGE sloop_i32
#elif defined(PROPHET)
#define RUN sq_melp5_block
#define BRIDGE prophet_i32
#else
#define RUN sq_melcz_block
#define BRIDGE cz_i32
#endif
#ifndef HOST_GUARD
extern void RUN(track_t *, int32_t *);
#endif
void BRIDGE(void *ctx,int32_t *out) {
#ifdef HOST_GUARD
    (void)ctx; (void)out;
    abort();
#else
    RUN((track_t*)ctx,out);
#endif
}
