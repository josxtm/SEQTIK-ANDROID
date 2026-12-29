/* SPDX-License-Identifier: GPL-3.0-only */
#include <stdio.h>
#include <stdlib.h>
#ifdef CONTROL_TEST
#include "provider.c"
#else
#include "model.h"
#endif
#ifdef __ANDROID__
/* Bionic static test needs 64-byte TLS alignment, not used in the DSO. */
_Alignas(64) _Thread_local volatile int tls_test;
#endif
static unsigned n;
#define CHECK(x) do { ++n; if (!(x)) { fprintf(stderr,"FAIL line %d %s\n",__LINE__,#x); exit(1); } } while(0)

static void engine(const lab_controls *api, track_t *t) {
#ifdef SLOOP
    CHECK(t->seed==0x1234567u);
    int limits[][2]={{-384,384},{0,7},{0,255}};
    for (unsigned i=0;i<3;i++) {
        for (int j=limits[i][0];j<=limits[i][1];j++) {
            CHECK(api->set_e(t,i,j)==OK);
            CHECK((i==0?t->tune16:i==1?t->decay:t->crush)==j);
        }
        CHECK(api->set_e(t,i,limits[i][0]-1)==BAD);
        CHECK(api->set_e(t,i,limits[i][1]+1)==BAD);
    }
    CHECK(api->set_e(t,3,0)==BAD);
    int32_t semi;
    CHECK(ds_lane(34,&semi)==0 && ds_lane(35,&semi)==14);
    CHECK(ds_lane(82,&semi)==9 && ds_lane(83,&semi)==9);
    unsigned mask=0;
    for (unsigned note=1;note<=127;note++) {
        uint32_t seed=t->seed;
        seed^=seed<<13;seed^=seed>>17;seed^=seed<<5;
        unsigned lane=ds_lane(note,&semi);
        CHECK(lane<16);
        mask|=1u<<lane;
        CHECK(api->note_on(t,note,note)==OK);
        CHECK(t->seed==seed);
        unsigned i=0;
        while(i<NVOICE && t->v[i].age!=t->age) i++;
        CHECK(i<NVOICE);
        dsv_t *s=&t->ds[i];
        CHECK(s->d==&t->kit[lane] && s->crush==255 && s->dk==21);
        CHECK(s->base16==(int)(t->kit[lane].pitch+semi)*16+384);
        CHECK(s->gain==(int)note*258 && s->lfsr==0x4001u && s->t==0);
        CHECK(api->note_off(t,note)==OK && t->v[i].active);
    }
    CHECK(mask==65535);
    for (unsigned h=42;h<=44;h+=2) {
        CHECK(api->init(t,sizeof *t,0)==OK);
        CHECK(api->note_on(t,46,99)==OK);
        CHECK(api->note_on(t,h,101)==OK);
        CHECK(api->note_off(t,46)==BAD && t->v[0].note==h);
    }
    puts("SLOOP: 16 lanes, RNG, tune16/decay/crush, choke and one-shot gates OK");
#elif defined(PROPHET)
    CHECK(t->patch.size==133 && !memcmp(t->patch.raw+P5_NAME,"INIT PROPHET",12));
    CHECK(t->dsp.base_valid && t->dsp.base.wheel==t->dsp.wheel);
    CHECK(t->p[P_VOICE]==V_POLY && t->p[P_ALLOC]==1);
    for (unsigned i=0;i<8;i++) {
        int limit=(i==2||i==3)?24:63;
        for (int v=-limit;v<=limit;v++) {
            CHECK(api->set_e(t,i,v)==OK);
            CHECK(t->p[i]==v && t->dsp.base_e[i]==v);
            if(i==2) CHECK(t->dsp.coarse_a==16*v);
            if(i==3) CHECK(t->dsp.coarse_b==16*v);
        }
        CHECK(api->set_e(t,i,-limit-1)==BAD);
        CHECK(api->set_e(t,i,limit+1)==BAD);
        CHECK(t->p[i]==limit);
        CHECK(api->set_e(t,i,0)==OK);
    }
    CHECK(api->set_e(t,8,0)==BAD);
    CHECK(api->note_on(t,60,99)==OK);
    CHECK(t->dsp.voice[0].amp.stage==1 && t->dsp.voice[0].filter.stage==1);
    CHECK(t->dsp.last_pitch==60*16);
    CHECK(api->note_on(t,60,101)==OK && t->was && !t->v[1].active);
#ifdef CONTROL_TEST
    for(int b=-8192;b<=8191;b++) {
        t->bend_raw=b;
        p5_update_bend(t);
        CHECK(t->bend_target==b*256/(b<0?8192:8191));
    }
    CHECK(p5_cap(t)==5 && !p5_done(t,t->v));
    puts("Prophet: internal bend target 16384/16384 OK");
#endif
    puts("Prophet: INIT, eight signed offsets, cache, legato and gates OK");
#else
    CHECK(sizeof(t->patch.raw)==144 && cz_patch_valid(t->patch.raw));
    CHECK(!memcmp(t->patch.raw+128,"INIT",4));
    CHECK(t->dsp.native_valid && !memcmp(t->dsp.native_raw,t->patch.raw,128));
    for(unsigned i=0;i<8;i++) CHECK(api->set_e(t,i,0)==UNSUPPORTED);
    CHECK(api->set_e(t,8,0)==BAD);
    uint8_t invalid[144];
    memcpy(invalid,t->patch.raw,sizeof invalid);
    invalid[3]=48;
    CHECK(!cz_patch_valid(invalid));
    CHECK(api->note_on(t,60,100)==OK);
    for(unsigned l=0;l<2;l++) for(unsigned e=0;e<3;e++) {
        CHECK(t->dsp.v[0].native_eg[l][e].gate==1);
        CHECK(t->dsp.native_def[l][e].end==(t->patch.raw[CZ_ENV_END[l][e]]&7));
    }
    CHECK(api->note_on(t,60,99)==OK && t->was && !t->v[1].active);
    CHECK(t->dsp.v[0].noise==0x6D2B79F5u);
#ifdef CONTROL_TEST
    CHECK(!cz_native_done(t,t->v));
    t->patch.raw[0]=3; /* two lines, RAM fixture only */
    cz_native_block(t);
    CHECK(t->dsp.native_raw[0]==3);
    t->dsp.v[0].native_eg[0][2].stage=8;
    CHECK(!cz_native_done(t,t->v));
    t->dsp.v[0].native_eg[1][2].stage=8;
    CHECK(cz_native_done(t,t->v));
    puts("CZ: internal two-line cache and end conditions OK");
#endif
    puts("CZ: INIT, disabled banks, six envelopes, reset and gates OK");
#endif
}

int main(void) {
#ifdef __ANDROID__
    tls_test=1;
#endif
    const lab_controls *api=ENTRY();
    CHECK(api->version==1 && api->key==KEY && api->voices==NVOICE);
    CHECK(api->bytes==sizeof(track_t) && api->alignment==_Alignof(track_t));
    track_t a[4], before[4];
    CHECK(api->init(NULL,sizeof(track_t),0)==BAD);
    CHECK(api->init((uint8_t*)a+1,sizeof(track_t),0)==BAD);
    CHECK(api->init(a,sizeof(track_t)-1,0)==BAD);
    CHECK(api->init(a,sizeof(track_t),1)==BAD);
    for (int k=0;k<4;k++) CHECK(api->init(a+k,sizeof *a,0)==OK);
    for (int k=0;k<4;k++) {
        track_t *t=a+k;
        memcpy(before,a,sizeof a);
        CHECK(api->note_on(t,0,1)==BAD && api->note_on(t,128,1)==BAD);
        CHECK(api->note_on(t,1,0)==BAD && api->note_on(t,1,128)==BAD);
        CHECK(api->note_off(t,60)==BAD && api->set_e(t,~0u,0)==BAD);
        CHECK(!memcmp(before,a,sizeof a));
        if (!k) engine(api,t);
        CHECK(api->init(t,sizeof *t,0)==OK);
        for(unsigned i=0;i<NVOICE;i++) {
            CHECK(api->note_on(t,60+i,100)==OK);
            CHECK(t->v[i].active && t->v[i].gate);
        }
        CHECK(api->note_on(t,100,1)==OK && t->v[0].note==100);
        CHECK(api->note_off(t,60)==BAD);
        CHECK(api->note_off(t,100)==OK && !t->v[0].gate);
        CHECK(api->note_off(t,100)==BAD);
        CHECK(api->release(t)==OK);
        for(unsigned i=0;i<NVOICE;i++) CHECK(!t->v[i].gate);
        for(int j=0;j<4;j++) if(j!=k) CHECK(!memcmp(&a[j],&before[j],sizeof *t));
    }
    for(int i=0;i<4;i++) {
        CHECK(api->close(a+i)==OK);
        CHECK(api->close(a+i)==CLOSED && api->note_on(a+i,1,1)==CLOSED);
        CHECK(api->release(a+i)==CLOSED && api->set_e(a+i,0,0)==CLOSED);
    }
    printf("PASS key=%u checks=%u bytes/context=%u voices=%u isolation=4 contexts\n",
           api->key,n,api->bytes,api->voices);
}
