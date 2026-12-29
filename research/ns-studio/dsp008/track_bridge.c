/* SPDX-License-Identifier: GPL-3.0-only
 * DSP-LAB-008 per-track boundary, derived from DSP-LAB-006 bench.c.
 * No 006 singleton mix, no independent audio output; closed native gate.
 */
#include "track_bridge.h"
#include <math.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdlib.h>
#include <string.h>
typedef struct {int64_t handle;const lab_controls *api;void *state;uint8_t held[128];} Slot;
static Slot slots[MAX_TRACKS];
static unsigned live;static uint64_t generation;
static int fault,key_ready;
static atomic_flag locked=ATOMIC_FLAG_INIT;
static pthread_key_t owner_key;
static int enter(void){
    if(atomic_flag_test_and_set_explicit(&locked,memory_order_acquire))return BUSY;
    if(live&&pthread_getspecific(owner_key)!=slots){atomic_flag_clear_explicit(&locked,memory_order_release);return OWNER;}
    return OK;
}
static void leave(void){atomic_flag_clear_explicit(&locked,memory_order_release);}
static const lab_controls *lookup(int key){
    switch(key){case BASS:return bass_controls();case DRUM:return sq_slds_f04();case PROPHET_ID:return sq_melp5_f04();case CZ_ID:return sq_melcz_f04();default:return NULL;}
}
static Slot *resolve(int64_t h,int key){
    if(h<=0)return NULL;
    Slot *s=&slots[h&3];return s->handle==h&&s->api&&s->api->key==(unsigned)key?s:NULL;
}
/* Intentionally immutable and independent of UI/device identity. A later
 * admission review must replace this with an attested, bounded gate. */
int dsp008_admitted(void){return 0;}
int64_t dsp008_open(int key){
    int r=enter();if(r)return r;
    const lab_controls *api=lookup(key);int64_t h=BAD;
    if(!api||api->version!=1||api->key!=(unsigned)key||!api->bytes||api->bytes>65536||!api->alignment||api->alignment>_Alignof(max_align_t))goto end;
    h=BUSY;if(live==MAX_TRACKS||fault)goto end;
    h=RESOURCE;if(generation>=((uint64_t)INT64_MAX>>8))goto end;
    if(!key_ready){if(pthread_key_create(&owner_key,NULL))goto end;key_ready=1;}
    unsigned i=0;while(i<MAX_TRACKS&&slots[i].handle)++i;if(i==MAX_TRACKS)goto end;
    void *state=calloc(1,api->bytes);if(!state)goto end;
    r=api->init(state,api->bytes,0);if(r){free(state);h=r;goto end;}
    if(!live&&pthread_setspecific(owner_key,slots)){api->close(state);free(state);goto end;}
    h=(int64_t)((++generation<<8)|((unsigned)key<<2)|i);
    slots[i]=(Slot){.handle=h,.api=api,.state=state};++live;
end:leave();return h;
}
int dsp008_command(int64_t h,int key,int op,int a,int b){
    int r=enter();if(r)return r;
    Slot *s=resolve(h,key);r=CLOSED;if(!s)goto end;
    const lab_controls *api=s->api;void *mem=s->state;r=BAD;
    if(fault&&op!=RELEASE&&op!=CLOSE){r=FAULT;goto end;}
    switch(op){
    case SET_E: if(a>=0)r=api->set_e(mem,(unsigned)a,b);break;
    case NOTE_ON:
        if(a>0&&a<128&&b>0&&b<128&&!s->held[a]){
            r=api->note_on(mem,(unsigned)a,(unsigned)b);if(r==OK)s->held[a]=1;
        }break;
    case NOTE_OFF:
        if(a>0&&a<128&&!b&&s->held[a]){
            r=api->note_off(mem,(unsigned)a);
            /* SLOOP chokes/decays and polyphonic providers can steal an
             * already owned voice. Late off of that known key is idempotent.
             * Unknown keys and every other DSP error remain rejected. */
            if(r==BAD&&key!=BASS)r=OK;
            if(r==OK)s->held[a]=0;
        }break;
    case RELEASE:
        if(!a&&!b){r=api->release(mem);if(!r)memset(s->held,0,sizeof s->held);}break;
    case CLOSE:
        if(!a&&!b){*s=(Slot){0};r=api->close(mem);free(mem);
            if(!--live){fault=0;if(pthread_setspecific(owner_key,NULL)){generation=(uint64_t)INT64_MAX>>8;r=RESOURCE;}}
        }break;
    }
end:leave();return r;
}
static float domain(int key){
    switch(key){case BASS:return 1;case DRUM:return 196608;case PROPHET_ID:return 240000;case CZ_ID:return 768000;default:return 0;}
}
int dsp008_render(int64_t h,int key,void *dst,int64_t bytes,int frames){
    if(!dst||(uintptr_t)dst%_Alignof(float)||frames!=FRAMES||bytes<4LL*frames)return BAD;
    float *out=dst;int r=enter();if(r){memset(out,0,4u*FRAMES);return r;}
    memset(out,0,4u*FRAMES);
    if(!dsp008_admitted()){r=SEALED;goto end;}
    Slot *s=resolve(h,key);if(!s){r=CLOSED;goto end;}
    if(fault){r=FAULT;goto end;}
    float mono[FRAMES];
    if(key==BASS)bass_float(s->state,mono,FRAMES);
    else for(int pos=0;pos<FRAMES;pos+=32){
        int32_t raw[32];
        switch(key){case DRUM:sloop_i32(s->state,raw);break;case PROPHET_ID:prophet_i32(s->state,raw);break;case CZ_ID:cz_i32(s->state,raw);break;default:r=BAD;goto end;}
        for(int i=0;i<32;i++)mono[pos+i]=(float)raw[i];
    }
    for(int i=0;i<FRAMES;i++){float scale=domain(key);if(!scale||!isfinite(mono[i])||fabsf(mono[i])>4*scale){fault=1;r=FAULT;goto end;}mono[i]=mono[i]/scale*.125f;}
    if(!dsp008_admitted()){r=SEALED;goto end;}
    memcpy(out,mono,sizeof mono);r=OK;
end:if(r)memset(out,0,4u*FRAMES);leave();return r;
}
