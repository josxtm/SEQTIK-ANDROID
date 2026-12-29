/* SPDX-License-Identifier: GPL-3.0-only */
#include <stdlib.h>
#include "bass303.h"
void __wrap_bass303_render(bass303_t *s,float *out,int n) {
    (void)s; (void)out; (void)n;
    abort();
}
#define STOP(name) void __wrap_##name(void *p,int32_t *b) { (void)p; (void)b; abort(); }
STOP(sloop_i32)
STOP(prophet_i32)
STOP(cz_i32)
int __wrap_lab_render(const int64_t *h,int n,int frames,void *dst,int64_t cap) {
    (void)h; (void)n; (void)frames; (void)dst; (void)cap; abort();
}
