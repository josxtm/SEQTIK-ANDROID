/* SPDX-License-Identifier: GPL-3.0-only */
#include "bench.h"
#include <time.h>
#include <stdio.h>
#include <assert.h>

static int64_t ms;
_Alignas(64) _Thread_local volatile int test_tls;
int test_clock_gettime(clockid_t clock, struct timespec *out) {
    assert(clock==CLOCK_BOOTTIME);
    if (ms<0) return -1;
    out->tv_sec=ms/1000;
    out->tv_nsec=(ms%1000)*1000000;
    return 0;
}
int main(void) {
    test_tls=1;
    ms=100;
    assert(!lab_admitted() && lab_begin()==OK);
    ms+=899999;
    assert(lab_admitted());
    ++ms;
    assert(!lab_admitted() && !lab_enabled());
    assert(lab_begin()==OK);
    ms=-1;
    assert(!lab_admitted() && !lab_enabled() && lab_begin()==SEALED);
    puts("PASS simulated CLOCK_BOOTTIME expiry and failure, admission unit only");
}
