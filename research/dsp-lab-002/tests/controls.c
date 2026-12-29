/* SPDX-License-Identifier: GPL-3.0-only */
#include <stdio.h>
#include <stdlib.h>
#ifdef __ANDROID__
/* Static Bionic test executable requires PT_TLS alignment >= 64 on arm64. */
_Alignas(64) _Thread_local volatile int test_tls;
#endif
/* White-box access for tests only. Never export inspection hooks in the DSO. */
#include "../src/bass303_native.c"
static int checks;
#define CHECK(x) do { ++checks; if (!(x)) { fprintf(stderr, "line %d: %s\n", __LINE__, #x); exit(1); } } while (0)
int main(void) {
#ifdef __ANDROID__
    test_tls = 1;
#endif
    const int max[] = {127,127,127,127,127,1,127,127,127,2,127,127};
    const int def[] = {64,64,64,64,64,0,64,96,0,1,21,7};
    const char *names[] = {"Cutoff","Reso","EnvMod","Decay","Accent","Wave",
                           "Tune","Volume","Drive","DrvTyp","Slide","AccDec"};
    CHECK(ns_ready(0) == NS_CLOSED);
    CHECK(ns_close() == NS_CLOSED);
#ifdef __ANDROID__
    /* Call compiled JNI controls directly under qemu-user. No ART or mock audio. */
    #define JNI(name) Java_org_mwave_seqtik_nativeprobe_NativeSynth_##name
    CHECK(JNI(boot)(NULL,NULL) == NS_OK);
    CHECK(JNI(ready)(NULL,NULL,0) == NS_NOT_READY);
    CHECK(JNI(select)(NULL,NULL,-1,303,0) == NS_BAD);
    CHECK(JNI(setE)(NULL,NULL,0,0,0) == NS_NOT_READY);
    CHECK(JNI(noteOn)(NULL,NULL,0,60,99) == NS_NOT_READY);
    CHECK(JNI(noteOff)(NULL,NULL,0,60) == NS_NOT_READY);
    CHECK(JNI(release)(NULL,NULL) == NS_OK);
#else
    CHECK(ns_boot() == NS_OK);
#endif
    CHECK(ns_boot() == NS_CLOSED);
    CHECK(ns_select(4,303,0) == NS_BAD);
    CHECK(ns_select(0,0,0) == NS_BAD);
    CHECK(ns_select(0,303,1) == NS_BAD);
    CHECK(ns_set_e(0,0,0) == NS_NOT_READY);
    CHECK(ns_note_on(0,60,100) == NS_NOT_READY);
    CHECK(ns_note_off(0,60) == NS_NOT_READY);
    CHECK(bass303_nparams() == 12);
    for (unsigned p = 0; p < 4; ++p) {
#ifdef __ANDROID__
        CHECK(JNI(select)(NULL,NULL,(int)p,303,0) == NS_OK);
#else
        CHECK(ns_select(p,303,0) == NS_OK);
#endif
        CHECK(ns_ready(p) == NS_OK);
    }
    for (unsigned p = 0; p < 4; ++p) {
        Part *a = &provider.parts[p];
        Part before[4];
        memcpy(before, provider.parts, sizeof before);
        for (int i = 0; i < 12; ++i) {
            const x0x_param_t *desc = bass303_param(i);
            CHECK(!strcmp(desc->name,names[i]) && desc->max == max[i] && desc->def == def[i]);
            CHECK(bass303_get(&a->synth,i) == def[i]);
            for (int v = 0; v <= max[i]; ++v) {
                CHECK(ns_set_e(p,i,v) == NS_OK);
                CHECK(bass303_get(&a->synth,i) == v);
            }
            CHECK(ns_set_e(p,i,-1) == NS_BAD);
            CHECK(ns_set_e(p,i,max[i]+1) == NS_BAD);
            CHECK(bass303_get(&a->synth,i) == max[i]);
        }
        CHECK(ns_set_e(p,12,0) == NS_BAD);
        CHECK(ns_set_e(p,~0u,0) == NS_BAD);
        CHECK(ns_select(p,303,0) == NS_OK);
        CHECK(ns_set_e(p,BASS303_CUTOFF,30+p) == NS_OK);
        CHECK(ns_note_on(p,0,1) == NS_BAD && ns_note_on(p,128,1) == NS_BAD);
        CHECK(ns_note_on(p,1,0) == NS_BAD && ns_note_on(p,1,128) == NS_BAD);
        CHECK(ns_note_on(p,60,99) == NS_OK);
        CHECK(ns_select(p,303,0) == NS_BUSY);
        CHECK(ns_note_on(p,60,100) == NS_BUSY);
        bass303_t *b = &a->synth;
        CHECK(b->gate && !b->amp_acc && b->accent_gain == 0 && b->env_c == b->decay_c);
        float first = b->osc_freq, env = b->env_y;
        CHECK(ns_note_on(p,72,100) == NS_OK);
        CHECK(b->amp_acc && b->accent_gain == b->accent && b->accent_gain > 0 && b->env_c == b->accdec_c);
        CHECK(b->osc_freq > first && b->slew_y == first && b->env_y == env);
        CHECK(ns_note_off(p,60) == NS_OK && b->gate && a->current == 72);
        CHECK(ns_note_off(p,60) == NS_BAD);
        CHECK(ns_note_off(p,72) == NS_OK && !b->gate);
        CHECK(ns_note_on(p,127,127) == NS_OK && b->slew_y == b->osc_freq);
        CHECK(ns_note_on(p,1,1) == NS_OK);
        CHECK(ns_note_off(p,1) == NS_OK && !b->gate && !a->current);
        CHECK(ns_note_on(p,50,100) == NS_OK && b->osc_freq == b->slew_y);
        CHECK(ns_set_e(p,BASS303_SLIDE,90) == NS_OK);
        for (unsigned q = 0; q < 4; ++q)
            if (q != p) CHECK(!memcmp(&before[q],&provider.parts[q],sizeof(Part)));
    }
    CHECK(ns_release() == NS_OK);
    for (unsigned p = 0; p < 4; ++p) {
        CHECK(!provider.parts[p].synth.gate && !provider.parts[p].current);
        CHECK(ns_note_off(p,127) == NS_BAD && ns_note_off(p,50) == NS_BAD);
        CHECK(bass303_get(&provider.parts[p].synth,0) == 30+(int)p);
    }
#ifdef __ANDROID__
    CHECK(JNI(close)(NULL,NULL) == NS_OK && ns_close() == NS_CLOSED);
#else
    CHECK(ns_close() == NS_OK && ns_close() == NS_CLOSED);
#endif
    CHECK(ns_boot() == NS_CLOSED && ns_ready(0) == NS_CLOSED && ns_release() == NS_CLOSED);
    printf("PASS %d checks; 4 parts; 12 pots; 1285 values/part; accent, slide, isolation, lifecycle; sizeof(bass303_t)=%zu\n",checks,sizeof(bass303_t));
}
