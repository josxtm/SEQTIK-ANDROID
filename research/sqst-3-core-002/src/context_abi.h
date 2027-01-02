// SPDX-License-Identifier: GPL-3.0-only
#ifndef SEQTIK_FELUCCA_CONTEXT_ABI_H
#define SEQTIK_FELUCCA_CONTEXT_ABI_H
#include <stdint.h>
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif
/* Research-only ABI 1, no render entry. Status >? original ns status codes
 * remain distinct within operation results. Handle zero is failure. */
enum { C2_OK=0, C2_STALE=-100, C2_OWNER=-101, C2_BUSY=-102, C2_INVALID=-103,
       C2_RESOURCE=-104, C2_LIFECYCLE=-105 };
typedef uint64_t c2_handle;
typedef struct { uint64_t controls; uint64_t arena; uint32_t rng,mod_rng; int32_t delay,chorus,reverb;
                 uint32_t parts,voice_limit,voices,held,zero_render,rebased; } c2_info;
#define C2_EXPORT __attribute__((visibility("default")))
C2_EXPORT unsigned c2_abi_version(void);
C2_EXPORT size_t c2_arena_bytes(void);
C2_EXPORT c2_handle c2_create(void);
C2_EXPORT int c2_init(c2_handle h);
/* Only initializes same-engine presets immediately; different engine remains
 * NOT_READY until the ORIGINAL render path would settle it (not exposed). */
C2_EXPORT int c2_config(c2_handle h,unsigned part,unsigned engine,unsigned preset);
C2_EXPORT int c2_ready(c2_handle h,unsigned part);
C2_EXPORT int c2_param(c2_handle h,unsigned part,unsigned slot,int value);
C2_EXPORT int c2_note_on(c2_handle h,unsigned part,unsigned pitch,unsigned velocity);
C2_EXPORT int c2_note_off(c2_handle h,unsigned part,unsigned pitch);
C2_EXPORT int c2_release(c2_handle h);
/* Reset invalidates old generation; publishes new handle only after reseed/init. */
C2_EXPORT int c2_reset(c2_handle h,c2_handle *replacement);
C2_EXPORT int c2_close(c2_handle h);
C2_EXPORT int c2_inspect(c2_handle h,c2_info *out);
/* Host-only diagnostic sentinel, never exported from Android library. */
#ifdef C2_HOST_DIAGNOSTIC
C2_EXPORT int c2_fx_sentinel(c2_handle h,int16_t value);
C2_EXPORT int c2_rng_step(c2_handle h,uint32_t *value);
C2_EXPORT int c2_fail_next(unsigned stage);
#endif
#ifdef __cplusplus
}
#endif
#endif
