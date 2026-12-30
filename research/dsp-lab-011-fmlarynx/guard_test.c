/* Independent arithmetic probe; not the FMLARYNX engine. */
#include <assert.h>
#include <stdint.h>
#include <stdio.h>
#include <limits.h>
/* Exact mathematical intent of signed difference << 8, without signed shift. */
static int guarded_ramp(int32_t from,int32_t to,uint32_t n,int32_t *out){
    if(!out||n==0||n>256)return 0;
    int64_t delta=((int64_t)to-(int64_t)from)*256;
    int64_t q=delta/(int64_t)n;
    if(q<INT32_MIN||q>INT32_MAX)return 0;
    *out=(int32_t)q;return 1;
}
/* The original control quantum must not be crossed in one call. */
static uint32_t next_piece(uint32_t phase,uint32_t remaining){
    if(phase>=256||!remaining)return 0;
    uint32_t limit=256-phase;
    return remaining<limit?remaining:limit;
}
int main(void){
    unsigned long long ramps=0,splits=0;
    const int32_t values[]={0,1,7,10,256,1145,16384,2048,23170,23405,32767,50000,-1,INT32_MIN,INT32_MAX};
    for(unsigned a=0;a<sizeof(values)/sizeof(*values);a++)for(unsigned b=0;b<sizeof(values)/sizeof(*values);b++)for(uint32_t n=1;n<=256;n++){
        int32_t out=123;
        int64_t expected=((int64_t)values[b]-values[a])*256/n;
        int ok=guarded_ramp(values[a],values[b],n,&out);
        assert(ok==(expected>=INT32_MIN&&expected<=INT32_MAX));
        if(ok)assert(out==expected);else assert(out==123);
        ramps++;
    }
    int32_t v=1;assert(!guarded_ramp(0,1,0,&v));assert(!guarded_ramp(0,1,257,&v));assert(!guarded_ramp(0,1,1,0));
    for(uint32_t phase=0;phase<256;phase++)for(uint32_t len=1;len<=1024;len++){
        uint32_t p=phase,left=len,total=0,quanta=0;
        while(left){uint32_t x=next_piece(p,left);assert(x&&x<=left&&p+x<=256);p+=x;left-=x;total+=x;if(p==256){p=0;quanta++;}}
        assert(total==len&&p==(phase+len)%256&&quanta==(phase+len)/256);splits++;
    }
    assert(!next_piece(256,1));assert(!next_piece(0,0));
    printf("PASS %llu ramp cases; %llu block partition cases; no DSP/render\n",ramps,splits);
}
