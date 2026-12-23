/* SPDX-License-Identifier: GPL-3.0-only */
#include <stdio.h>
#include <stddef.h>
#include "x0x/firmware/src/seq/pattern.h"
int main(void){printf("{\"pattern\":%zu,\"bassOffset\":%zu,\"bassSize\":%zu,\"noteOffset\":%zu,\"flagsOffset\":%zu,\"lenOffset\":%zu,\"rateOffset\":%zu,\"dirOffset\":%zu,\"transposeOffset\":%zu}\n",sizeof(pattern_t),offsetof(pattern_t,bass),sizeof(bpart_t),offsetof(bstep_t,note),offsetof(bstep_t,flags),offsetof(bpart_t,len),offsetof(bpart_t,rate),offsetof(bpart_t,dir),offsetof(bpart_t,transpose));}
