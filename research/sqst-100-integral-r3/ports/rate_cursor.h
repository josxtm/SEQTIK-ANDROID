/* SPDX-License-Identifier: GPL-3.0-only */
/* 750000/17 Hz stock clock divided by 44100 Hz = 2500/2499.
 * Per-instance rational phase. No wall clock, no resampling of stored audio. */
#ifndef SQST_RATE_CURSOR_H
#define SQST_RATE_CURSOR_H
#include <stdint.h>
typedef struct {uint32_t phase;} RateCursor;
static inline unsigned rate_next(RateCursor *r){unsigned next=r->phase+2500,n=next/2499;r->phase=next%2499;return n;}
#endif
