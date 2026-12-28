/* SPDX-License-Identifier: GPL-3.0-only */
/* Owner-owned independent state, derived from Joakim Eriksson's DOCK v1.2.0 effects. */
#ifndef DOCK_FX_CANDIDATE_H
#define DOCK_FX_CANDIDATE_H
#include <stdint.h>
typedef struct {int32_t shift,hold,wet,val[3],held[2],count;} Crush;
typedef struct {uint32_t inc,ph;int32_t half,fb,wetg,dryg,val[4],zs[2][4],last[2];} Phaser;
typedef struct {uint32_t inc,ph;int32_t depth;} Tremolo;
typedef struct {uint32_t inc;int32_t base,depth,fb,wet,dry;} sw_coef_t;
typedef struct {int16_t sw_buf[1024];sw_coef_t sw_c,sw_next;uint32_t sw_new,sw_w,sw_ph;int32_t val[4];} Flanger;
typedef struct {unsigned kind;int params[4];union {Crush crush;Phaser phaser;Tremolo tremolo;Flanger flanger;} state;} DockFx;
int dockfx_init(DockFx *,unsigned);
int dockfx_set(DockFx *,unsigned,int);
int dockfx_process(DockFx *,int32_t *,unsigned);
#endif
