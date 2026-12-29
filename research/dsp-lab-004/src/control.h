/* SPDX-License-Identifier: GPL-3.0-only */
#pragma once
#include <stdint.h>
#include <stddef.h>

/* F04 control-only ABI. A caller owns stable, aligned storage for one part.
 * Do not move or memcpy an initialized instance. One owner per context. */
enum { OK=0, BAD=-1, BUSY=-3, UNSUPPORTED=-4, CLOSED=-5 };
typedef struct {
    uint32_t version, key, voices, bytes, alignment;
    int (*init)(void *,size_t,unsigned preset);
    int (*set_e)(void *,unsigned index,int value);
    int (*note_on)(void *,unsigned note,unsigned velocity);
    int (*note_off)(void *,unsigned note);
    int (*release)(void *);
    int (*close)(void *);
} lab_controls;
#define EXPORTED __attribute__((visibility("default")))
EXPORTED const lab_controls *sq_slds_f04(void);
EXPORTED const lab_controls *sq_melp5_f04(void);
EXPORTED const lab_controls *sq_melcz_f04(void);
