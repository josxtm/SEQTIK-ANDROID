/* SPDX-License-Identifier: GPL-3.0-only */
#include "bench.h"
/* Separate translation unit, no LTO. No flag, property or JNI method can enable audio. */
int lab_admitted(void) { return 0; }
