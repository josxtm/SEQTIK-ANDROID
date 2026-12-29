/* SPDX-License-Identifier: GPL-3.0-only */
#define _GNU_SOURCE
#include "bench.h"
#include <stdatomic.h>
#include <time.h>

/* One foreground run. The Java consent/stop operations serialize creation
 * with revocation. A stop never waits for the DSP owner or the benchmark. */
static _Atomic int64_t deadline;
static int64_t now_ms(void) {
    struct timespec t;
    if (clock_gettime(CLOCK_BOOTTIME,&t)) return -1;
    return (int64_t)t.tv_sec*1000+t.tv_nsec/1000000;
}
void lab_stop(void) { atomic_store(&deadline,0); }
int lab_begin(void) {
#if defined(__ANDROID__) && defined(__aarch64__)
    int64_t now=now_ms();
    if (now>=0) {
        atomic_store(&deadline,now+900000);
        return OK;
    }
#endif
    return SEALED;
}
int lab_admitted(void) {
    int64_t until=atomic_load(&deadline);
    if (!until) return 0;
    int64_t now=now_ms();
    if (now>=0 && now<until) return 1;
    lab_stop();
    return 0;
}
int lab_enabled(void) { return atomic_load(&deadline)!=0; }
