/* SPDX-License-Identifier: GPL-3.0-only */
#pragma once
#include <stdint.h>
enum ns_status {NS_OK=0, NS_BAD=-1, NS_NOT_READY=-2, NS_BUSY=-3, NS_UNSUPPORTED=-4, NS_CLOSED=-5};
enum {NS_PARTS=4, NS_MAX_FRAMES=1024, NS_CONTROL_FRAMES=32, NS_SAMPLE_RATE=44100};
/* Experimental singleton, one owner render thread. No implicit clamping or modulo.
 * No acquisition outside an admitted tablet. No exported storage/audio endpoints. */
int ns_boot(void);
int ns_select(unsigned part,unsigned engine,unsigned preset);
int ns_ready(unsigned part);
int ns_set_e(unsigned part,unsigned index,int value);
int ns_note_on(unsigned part,unsigned note,unsigned vel);
int ns_note_off(unsigned part,unsigned note);
int ns_render(unsigned frames,float *interleaved,unsigned capacity_floats);
int ns_release(void); /* release tails; not hard panic */
int ns_close(void); /* terminal; fresh process for another context */
