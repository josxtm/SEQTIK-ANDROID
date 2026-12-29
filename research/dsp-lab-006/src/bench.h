/* SPDX-License-Identifier: GPL-3.0-only */
#pragma once
#include "control.h"
enum { BASS=2, PROPHET_ID=3, CZ_ID=4, DRUM=5 };
enum { SET_E=1, NOTE_ON, NOTE_OFF, RELEASE, CLOSE };
enum { OWNER=-6, SEALED=-7, RESOURCE=-8, RATE=44100, PARTS=4, MAX_FRAMES=1024 };
int64_t lab_open(int key, int rate, int preset);
int lab_key(int64_t handle);
int lab_command(int64_t handle,int key,int op,int a,int b);
typedef struct {
    unsigned calls[PARTS], frames[PARTS];
} Schedule;
int lab_probe(const int64_t *handles, int count, int frames, void *target,
              int64_t capacity_bytes, Schedule *stats);
int lab_render(const int64_t *handles, int count, int frames, void *target,
               int64_t capacity_bytes);
int lab_admitted(void);
const lab_controls *bass_controls(void);
void bass_float(void *ctx, float *out, unsigned n);
void sloop_i32(void *ctx, int32_t *out);
void prophet_i32(void *ctx, int32_t *out);
void cz_i32(void *ctx, int32_t *out);
enum { FAULT=-9 };
void lab_stop(void);
int lab_begin(void);
int lab_arm(const int64_t *handles,int count);
int lab_meter(int key);
int lab_enabled(void);
