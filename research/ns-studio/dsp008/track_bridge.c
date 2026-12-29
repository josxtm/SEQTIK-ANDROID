/* SPDX-License-Identifier: GPL-3.0-only
 * DSP-LAB-008 per-track boundary, derived from DSP-LAB-006 bench.c.
 * No 006 singleton mix, no independent audio output; bare native gate remains closed.
 */
#include "track_bridge.h"
#include <math.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
typedef struct {int64_t handle;const lab_controls *api;void *state;uint8_t held[128];uint64_t deadline;unsigned frames;int qa;} Slot;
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
/* Uncredentialed open remains immutable; QA is a separate,
 * one-context, time/frame-bounded lease consumed by the JNI entry. */
int dsp008_admitted(void){return 0;}
int64_t dsp008_open(int key){(void)key;return SEALED;}
static uint64_t now_ms(void){struct timespec t;if(clock_gettime(CLOCK_MONOTONIC,&t)!=0)return 0;return (uint64_t)t.tv_sec*1000u+(uint64_t)t.tv_nsec/1000000u;}
static int active(const Slot *s){if(!s->qa)return 1;uint64_t now=now_ms();return now&&now<s->deadline&&s->frames<44100u*4u;}
static int64_t open_authorized(int key,int qa){
    int r=enter();if(r)return r;
    const lab_controls *api=lookup(key);int64_t h=BAD;
    if(!api||api->version!=1||api->key!=(unsigned)key||!api->bytes||api->bytes>65536||!api->alignment||api->alignment>_Alignof(max_align_t))goto end;
    h=BUSY;if(fault||live>=MAX_TRACKS||(qa&&live))goto end;
    for(unsigned j=0;j<MAX_TRACKS;j++)if(slots[j].handle&&slots[j].qa)goto end;
    uint64_t now=now_ms();h=RESOURCE;if(!now||now>UINT64_MAX-8000u)goto end;
    h=RESOURCE;if(generation>=((uint64_t)INT64_MAX>>8))goto end;
    if(!key_ready){if(pthread_key_create(&owner_key,NULL))goto end;key_ready=1;}
    unsigned i=0;while(i<MAX_TRACKS&&slots[i].handle)++i;if(i==MAX_TRACKS)goto end;
    void *state=calloc(1,api->bytes);if(!state)goto end;
    r=api->init(state,api->bytes,0);if(r){free(state);h=r;goto end;}
    if(!live&&pthread_setspecific(owner_key,slots)){api->close(state);free(state);goto end;}
    h=(int64_t)((++generation<<8)|((unsigned)key<<2)|i);
    slots[i]=(Slot){.handle=h,.api=api,.state=state,.deadline=now+8000u,.frames=0,.qa=qa};++live;
end:leave();return h;
}
int64_t dsp008_qa_open(int key){return open_authorized(key,1);}
int64_t dsp008_music_open(int key){return open_authorized(key,0);}
int dsp008_command(int64_t h,int key,int op,int a,int b){
    int r=enter();if(r)return r;
    Slot *s=resolve(h,key);r=CLOSED;if(!s)goto end;
    const lab_controls *api=s->api;void *mem=s->state;r=BAD;
    if(op!=NOTE_OFF&&op!=RELEASE&&op!=CLOSE&&(fault||!active(s))){fault=1;r=FAULT;goto end;}
    switch(op){
    case SET_E: if(a>=0)r=api->set_e(mem,(unsigned)a,b);break;
    case NOTE_ON:
        if(a>0&&a<128&&b>0&&b<=(s->qa?90:127)&&!s->held[a]){
            unsigned held=0;for(int i=1;i<128;i++)held+=s->held[i]!=0;
            if(held>=(s->qa?1u:api->voices)){r=BUSY;goto end;}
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
/* Both permitted routes use the original
 * per-voice numeric references, not the F06 full-polyphony budget.
 * A nominal reference is NOT a proven acoustic maximum. Overscale
 * fails closed; the final QA PCM16 path has independent headroom. */
static float domain(int key){
    switch(key){case BASS:return 1;case DRUM:return 32768;case PROPHET_ID:return 48000;case CZ_ID:return 96000;default:return 0;}
}
int dsp008_render(int64_t h,int key,void *dst,int64_t bytes,int frames){
    if(!dst||(uintptr_t)dst%_Alignof(float)||frames!=FRAMES||bytes!=4LL*(frames+1))return BAD;
    float *out=dst;int r=enter();if(r){memset(out,0,4u*(FRAMES+1));return r;}
    memset(out,0,4u*(FRAMES+1));
    Slot *s=resolve(h,key);if(!s){r=SEALED;goto end;}
    if(fault||!active(s)||(s->qa&&s->frames>44100u*4u-FRAMES)){fault=1;r=FAULT;goto end;}
    float mono[FRAMES];
    if(key==BASS)bass_float(s->state,mono,FRAMES);
    else for(int pos=0;pos<FRAMES;pos+=32){
        int32_t raw[32];
        switch(key){case DRUM:sloop_i32(s->state,raw);break;case PROPHET_ID:prophet_i32(s->state,raw);break;case CZ_ID:cz_i32(s->state,raw);break;default:r=BAD;goto end;}
        for(int i=0;i<32;i++)mono[pos+i]=(float)raw[i];
    }
    float scale=domain(key),raw_peak=0;
    for(int i=0;i<FRAMES;i++){
        float raw=mono[i];
        if(!scale||!isfinite(raw)||fabsf(raw)>4*scale*(s->qa?1u:s->api->voices)){fault=1;r=FAULT;goto end;}
        raw_peak=fmaxf(raw_peak,fabsf(raw));
        mono[i]=raw/scale;
    }
    if(!active(s)){fault=1;r=FAULT;goto end;}
    if(s->qa)s->frames+=FRAMES;
    memcpy(out,mono,sizeof mono);out[FRAMES]=raw_peak;r=OK;
end:if(r)memset(out,0,4u*(FRAMES+1));leave();return r;
}
