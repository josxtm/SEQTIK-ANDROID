#ifndef SQST_ENGINE_H
#define SQST_ENGINE_H
#include <stddef.h>
#include <stdint.h>
/* All functions serialized on one admitted session; close consumes the handle. */
void *sqst_engine_create(const uint8_t *,size_t);
int32_t sqst_engine_midi(void *,uint8_t,uint8_t,uint8_t);
int32_t sqst_engine_render(void *,uint32_t,float *,size_t);
int32_t sqst_engine_diag(void *,uint64_t *,size_t);
void sqst_engine_close(void *);
#endif
