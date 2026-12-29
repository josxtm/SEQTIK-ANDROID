/* SPDX-License-Identifier: GPL-3.0-only */
#include "bench.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#ifdef __ANDROID__
_Alignas(64) _Thread_local volatile int test_tls;
#endif
static unsigned n;
#define REQUIRE(x) do { ++n; if (!(x)) { fprintf(stderr,"line %d: %s\n",__LINE__,#x); exit(1); } } while(0)
static int64_t h[4];
static _Alignas(16) unsigned char memory[8192];
static void *second_owner(void *acquire) {
    if (acquire) {
        int64_t b=lab_open(BASS,RATE,0);
        REQUIRE(b>0 && lab_key(b)==BASS);
        REQUIRE(lab_command(b,BASS,CLOSE,0,0)==OK);
    } else {
        Schedule s;
        REQUIRE(lab_key(h[0])==OWNER);
        REQUIRE(lab_open(DRUM,RATE,0)==OWNER);
        REQUIRE(lab_command(h[2],CZ_ID,CLOSE,0,0)==OWNER);
        REQUIRE(lab_probe(h,4,128,memory,sizeof memory,&s)==OWNER);
    }
    return NULL;
}
static void check_owner(void *arg) {
    pthread_t t;
    int rc=pthread_create(&t,NULL,second_owner,arg);
    if (rc) abort();
    rc=pthread_join(t,NULL);
    REQUIRE(!rc);
}
int main(void) {
#ifdef __ANDROID__
    test_tls=1;
#endif
    REQUIRE(!lab_admitted());
    REQUIRE(lab_open(1,RATE,0)==BAD);
    REQUIRE(lab_open(2,48000,0)==BAD);
    REQUIRE(lab_open(5,RATE,1)==BAD);
    REQUIRE(lab_key(0)==CLOSED && lab_key(-1)==CLOSED);
    for(int i=0;i<4;i++) {
        int key=i+2;
        h[i]=lab_open(key,RATE,0);
        REQUIRE(h[i]>0 && lab_key(h[i])==key);
        REQUIRE(lab_key(h[i]^4)==CLOSED);
        REQUIRE(lab_command(h[i],key,99,0,0)==BAD);
        REQUIRE(lab_command(h[i],key+1,NOTE_ON,60,99)==BAD);
        REQUIRE(lab_command(h[i],key,NOTE_ON,1,1)==OK);
        REQUIRE(lab_command(h[i],key,NOTE_ON,127,127)==OK);
        REQUIRE(lab_command(h[i],key,NOTE_ON,128,127)==BAD);
        REQUIRE(lab_command(h[i],key,NOTE_ON,1,-1)==BAD);
        REQUIRE(lab_command(h[i],key,NOTE_OFF,1,0)==OK);
        REQUIRE(lab_command(h[i],key,NOTE_OFF,1,0)==BAD);
    }
    REQUIRE(lab_open(2,RATE,0)==BUSY);
    REQUIRE(lab_command(h[0],BASS,NOTE_ON,127,100)==BUSY);
    REQUIRE(lab_command(h[0],BASS,SET_E,10,127)==OK);
    REQUIRE(lab_command(h[0],BASS,SET_E,9,3)==BAD);
    REQUIRE(lab_command(h[1],PROPHET_ID,SET_E,7,-63)==OK);
    REQUIRE(lab_command(h[1],PROPHET_ID,SET_E,7,-64)==BAD);
    REQUIRE(lab_command(h[2],CZ_ID,SET_E,0,0)==UNSUPPORTED);
    REQUIRE(lab_command(h[2],CZ_ID,SET_E,8,0)==BAD);
    REQUIRE(lab_command(h[3],DRUM,SET_E,2,255)==OK);
    REQUIRE(lab_command(h[3],DRUM,SET_E,2,256)==BAD);
    check_owner(NULL);
    Schedule stats;
    memset(memory,0xa5,sizeof memory);
    for(int frames=32;frames<=1024;frames+=32) {
        REQUIRE(lab_probe(h,4,frames,memory,frames*8,&stats)==OK);
        for(int i=0;i<4;i++) {
            REQUIRE(stats.frames[i]==(unsigned)frames);
            REQUIRE(stats.calls[i]==(unsigned)(i ? frames/32 : (frames+255)/256));
        }
    }
    int64_t duplicate[]={h[0],h[0]};
    REQUIRE(lab_probe(duplicate,2,128,memory,1024,&stats)==BAD);
    REQUIRE(stats.calls[0]==0);
    REQUIRE(lab_probe(h,4,128,memory,1023,&stats)==BAD);
    REQUIRE(lab_probe(h,4,128,memory+1,1024,&stats)==BAD);
    REQUIRE(lab_probe(h,4,128,NULL,1024,&stats)==BAD);
    REQUIRE(lab_probe(h,4,33,memory,1024,&stats)==BAD);
    REQUIRE(lab_probe(h,4,1056,memory,1024,&stats)==BAD);
    REQUIRE(lab_probe(h,5,128,memory,1024,&stats)==BAD);
    for(size_t i=0;i<sizeof memory;i++) if(memory[i]!=0xa5) abort();
    for(int i=0;i<4;i++) {
        REQUIRE(lab_command(h[i],i+2,NOTE_OFF,127,0)==OK);
        REQUIRE(lab_command(h[i],i+2,RELEASE,0,0)==OK);
        REQUIRE(lab_command(h[i],i+2,CLOSE,0,0)==OK);
        REQUIRE(lab_command(h[i],i+2,CLOSE,0,0)==CLOSED);
    }
    check_owner(h);
    for(int k=2;k<=5;k++) {
        for(int i=0;i<4;i++) {
            int64_t old=h[i];
            h[i]=lab_open(k,RATE,0);
            REQUIRE(h[i]>old && lab_key(old)==CLOSED);
            REQUIRE(lab_command(old,k,CLOSE,0,0)==CLOSED);
            REQUIRE(lab_command(h[i],k,NOTE_ON,60,99)==OK);
        }
        REQUIRE(lab_command(h[0],k,RELEASE,0,0)==OK);
        for(int i=0;i<4;i++) {
            REQUIRE(lab_command(h[i],k,NOTE_OFF,60,0)==(i?OK:BAD));
            REQUIRE(lab_command(h[i],k,CLOSE,0,0)==OK);
        }
    }
    printf("PASS %u checks, handles/owner/controls, 32 dry sizes, sentinel unchanged, gate sealed\n",n);
}
