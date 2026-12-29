/* SPDX-License-Identifier: GPL-3.0-only */
#pragma once
#include <stdint.h>
#include "control.h"
enum { BASS=2, PROPHET_ID=3, CZ_ID=4, DRUM=5, MAX_TRACKS=4, RATE=44100, FRAMES=128 };
enum { SET_E=1, NOTE_ON, NOTE_OFF, RELEASE, CLOSE, OWNER=-6, SEALED=-7, RESOURCE=-8, FAULT=-9 };
int64_t dsp008_open(int key);
/* Internal only: JNI must first consume the owner-bound one-shot QA permit. */
int64_t dsp008_qa_open(int key);
/* JNI only, after consumption of verified owner-bound music permit. */
int64_t dsp008_music_open(int key);
int dsp008_command(int64_t h,int key,int op,int a,int b);
/* QA direct buffer: 128 mono normalized float scalars plus one raw peak. */
int dsp008_render(int64_t h,int key,void *dst,int64_t bytes,int frames);
int dsp008_admitted(void);
const lab_controls *bass_controls(void);
void bass_float(void *ctx,float *out,unsigned n);
void sloop_i32(void *ctx,int32_t *out);
void prophet_i32(void *ctx,int32_t *out);
void cz_i32(void *ctx,int32_t *out);
