/* SPDX-License-Identifier: GPL-3.0-only */
#include "bass303.h"
#include <stdlib.h>
/* Trap accidental calls in every control-only executable. */
void __wrap_bass303_render(bass303_t *b, float *out, int n) {
    (void)b; (void)out; (void)n;
    abort();
}
int __wrap_ns_render(unsigned n, float *out, unsigned cap) {
    (void)n; (void)out; (void)cap;
    abort();
}
