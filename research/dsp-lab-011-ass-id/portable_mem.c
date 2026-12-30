/* SPDX-License-Identifier: GPL-3.0-or-later */
/* Freestanding lab only. Not a substitute for Bionic's loader. */
#include <stddef.h>
__attribute__((visibility("hidden"))) void *memset(void *dst,int c,size_t n){
    volatile unsigned char *p=dst;
    for(size_t i=0;i<n;i++)p[i]=(unsigned char)c;
    return dst;
}
