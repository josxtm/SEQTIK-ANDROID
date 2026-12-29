/* SPDX-License-Identifier: GPL-3.0-only */
#include "levels.h"
#include "bench.h"
#include <pthread.h>
#include <stdatomic.h>
#include <stdlib.h>
#include <string.h>

typedef struct {
    int64_t handle;
    const lab_controls *api;
    void *state;
} Slot;
static Slot slots[PARTS];
static unsigned live;
static int fault, armed_count;
static int64_t armed[PARTS];
static float peak[DRUM+1], stage[MAX_FRAMES];
static uint64_t generation;
static atomic_flag locked=ATOMIC_FLAG_INIT;
static pthread_key_t owner_key;
static int key_ready;

static int enter(void) {
    if (atomic_flag_test_and_set_explicit(&locked,memory_order_acquire)) return BUSY;
    /* Thread-specific data disappears on thread exit. No pthread ID recycling. */
    if (live && pthread_getspecific(owner_key)!=slots) {
        atomic_flag_clear_explicit(&locked,memory_order_release);
        return OWNER;
    }
    return OK;
}
static void leave(void) { atomic_flag_clear_explicit(&locked,memory_order_release); }

static const lab_controls *lookup(int key) {
    switch (key) {
    case BASS: return bass_controls();
    case PROPHET_ID: return sq_melp5_f04();
    case CZ_ID: return sq_melcz_f04();
    case DRUM: return sq_slds_f04();
    default: return NULL;
    }
}
static Slot *resolve(int64_t h) {
    if (h<=0) return NULL;
    Slot *s=&slots[h&3];
    return s->handle==h ? s : NULL;
}
static int64_t create(int key,int rate,int preset) {
    const lab_controls *api=lookup(key);
    if (!api || rate!=RATE || preset) return BAD;
    if (api->version!=1 || api->key!=(unsigned)key || !api->bytes ||
        api->bytes>65536 || !api->alignment || api->alignment>_Alignof(max_align_t))
        return UNSUPPORTED;
    if (live==PARTS) return BUSY;
    if (generation >= ((uint64_t)INT64_MAX>>8)) return RESOURCE;
    if (!key_ready) {
        if (pthread_key_create(&owner_key,NULL)) return RESOURCE;
        key_ready=1;
    }
    unsigned i=0;
    while (i<PARTS && slots[i].handle) ++i;
    if (i==PARTS) return BUSY;
    void *mem=calloc(1,api->bytes);
    if (!mem) return RESOURCE;
    int r=api->init(mem,api->bytes,0);
    if (r!=OK) { free(mem); return r; }
    if (!live && pthread_setspecific(owner_key,slots)) {
        api->close(mem); free(mem); return RESOURCE;
    }
    /* Full positive token: monotonic 55-bit generation, 6-bit key and 2-bit slot. */
    int64_t h=(int64_t)((++generation<<8)|((unsigned)key<<2)|i);
    slots[i]=(Slot){h,api,mem};
    lab_stop();
    ++live;
    return h;
}
int64_t lab_open(int key,int rate,int preset) {
    int r=enter();
    if (r) return r;
    int64_t h=create(key,rate,preset);
    leave();
    return h;
}
int lab_key(int64_t h) {
    int r=enter();
    if (r) return r;
    Slot *s=resolve(h);
    r=s?(int)s->api->key:CLOSED;
    leave();
    return r;
}
static int dispatch(Slot *s,int key,int op,int a,int b) {
    if (!s) return CLOSED;
    const lab_controls *api=s->api;
    void *mem=s->state;
    if ((int)api->key!=key) return BAD;
    switch (op) {
    case SET_E: return a<0 ? BAD : api->set_e(mem,(unsigned)a,b);
    case NOTE_ON: return api->note_on(mem,(unsigned)a,(unsigned)b);
    case NOTE_OFF: return b ? BAD : api->note_off(mem,(unsigned)a);
    case RELEASE: return a||b ? BAD : api->release(mem);
    case CLOSE: {
        if (a||b) return BAD;
        lab_stop();
        if (live==1) fault=0;
        *s=(Slot){0}; /* invalidate before reclaiming storage */
        int r=api->close(mem);
        free(mem);
        if (!--live && pthread_setspecific(owner_key,NULL)) {
            /* Never permit the former owner to share the next lease. */
            generation=(uint64_t)INT64_MAX>>8;
            return RESOURCE;
        }
        return r;
    }
    default: return BAD;
    }
}
int lab_command(int64_t h,int key,int op,int a,int b) {
    int r=enter();
    if (r) return r;
    r=dispatch(resolve(h),key,op,a,b);
    leave();
    return r;
}

/* Probe and render use exactly the same planner. All inputs are checked
 * before the first callback. No partial control quantum, padding or pre-roll. */
typedef void (*Visitor)(Slot *,unsigned,unsigned,unsigned,void *);
static int walk(const int64_t *handles,int count,int frames,void *dst,int64_t cap,
                Visitor visit,void *data) {
    if (!handles || count<1 || count>PARTS || frames<32 || frames>MAX_FRAMES ||
        frames%32 || !dst || (uintptr_t)dst%_Alignof(float) || cap<8LL*frames)
        return BAD;
    Slot *list[PARTS];
    for (int i=0; i<count; ++i) {
        list[i]=resolve(handles[i]);
        if (!list[i]) return CLOSED;
        for (int j=0; j<i; ++j) if (list[i]==list[j]) return BAD;
    }
    for (int i=0; i<count; ++i) {
        unsigned step=list[i]->api->key==BASS?256:32;
        for (unsigned pos=0; pos<(unsigned)frames; ) {
            unsigned n=(unsigned)frames-pos;
            if (n>step) n=step;
            visit(list[i],i,pos,n,data);
            pos+=n;
        }
    }
    return OK;
}
static void count_only(Slot *s,unsigned i,unsigned pos,unsigned n,void *data) {
    (void)s; (void)pos;
    Schedule *stats=data;
    ++stats->calls[i];
    stats->frames[i]+=n;
}
int lab_probe(const int64_t *handles,int count,int frames,void *dst,int64_t cap,Schedule *stats) {
    if (!stats) return BAD;
    int r=enter();
    if (r) return r;
    *stats=(Schedule){0};
    r=walk(handles,count,frames,dst,cap,count_only,stats);
    leave();
    return r;
}

/* Only the four solo profiles and the exact MIX4 order. Require fresh
 * contexts after a signal fault, even if a different profile is requested. */
static int bind_profile(const int64_t *h,int n) {
    static const unsigned order[PARTS]={BASS,DRUM,PROPHET_ID,CZ_ID};
    if (fault) return FAULT;
    if (!h || (n!=1 && n!=PARTS) || live!=(unsigned)n) return BAD;
    for (int i=0;i<n;++i) {
        Slot *s=resolve(h[i]);
        if (!s) return CLOSED;
        if (n==PARTS && s->api->key!=order[i]) return BAD;
    }
    memcpy(armed,h,sizeof(*h)*n);
    armed_count=n;
    memset(peak,0,sizeof peak);
    return lab_begin();
}
int lab_arm(const int64_t *h,int n) {
    int r=enter();
    if (r) return r;
    lab_stop();
    r=bind_profile(h,n);
    leave();
    return r;
}
int lab_meter(int key) {
    int r=enter();
    if (r) return r;
    if (key==1) r=fault;
    else if (key>=0 && key<=DRUM) r=(int)(peak[key]*1000000.0f+0.5f);
    else r=BAD;
    leave();
    return r;
}
static void observe(unsigned key,float value) {
    float a=fabsf(value);
    if (a>peak[key]) peak[key]=a;
}
static void accumulate(Slot *s,unsigned i,unsigned pos,unsigned n,void *data) {
    (void)i; (void)data;
    if (fault || !lab_enabled()) return;
    unsigned key=s->api->key;
    float mono[256];
    if (key==BASS) {
        bass_float(s->state,mono,n);
    } else {
        int32_t block[32];
        switch (key) {
        case DRUM: sloop_i32(s->state,block); break;
        case PROPHET_ID: prophet_i32(s->state,block); break;
        case CZ_ID: cz_i32(s->state,block); break;
        default: fault=1; return;
        }
        for (unsigned j=0;j<n;++j) mono[j]=(float)block[j];
    }
    for (unsigned j=0;j<n;++j) {
        float part;
        if (contribution(key,mono[j],&part)!=OK) { fault=(int)key; return; }
        observe(key,part);
        stage[pos+j]+=part;
    }
}
int lab_render(const int64_t *h,int n,int frames,void *dst,int64_t cap) {
    int r=enter();
    if (r) { lab_stop(); return r; }
    if (!lab_admitted()) r=SEALED;
    else if (!h || n!=armed_count || memcmp(h,armed,n*sizeof *h)) r=BAD;
    else {
        memset(stage,0,sizeof stage);
        r=walk(h,n,frames,dst,cap,accumulate,NULL);
        if (!r) {
            for (int i=0;i<frames && !fault;++i) {
                if (!safe_total(stage[i])) fault=1;
                else observe(0,stage[i]);
            }
            if (fault) r=FAULT;
            else if (!lab_admitted()) r=SEALED;
            float *out=dst;
            if (!r) for (int i=0;i<frames;++i) out[2*i]=out[2*i+1]=stage[i];
            if (!r && !lab_admitted()) r=SEALED;
            if (r) memset(dst,0,8u*frames);
        }
    }
    if (r) lab_stop();
    leave();
    return r;
}
