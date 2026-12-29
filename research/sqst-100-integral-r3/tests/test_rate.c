#include <stdint.h>
#include <stdio.h>
#include <assert.h>
#include "rate_cursor.h"
int main(void){
 RateCursor q={0};unsigned sum=0;
 for(unsigned i=0;i<2499;i++){unsigned n=rate_next(&q);assert(n==1||n==2);sum+=n;}
 assert(sum==2500&&q.phase==0);puts("PASS exact 2500/2499 native/output cadence");
 RateCursor a={0},b={0};uint64_t total=0;for(unsigned i=0;i<44100;i++)total+=rate_next(&a);
 uint64_t expected=(44100ull*2500)/2499;
 assert(total==expected&&a.phase==((44100ull*2500)%2499)&&b.phase==0);puts("PASS 44100 frames drift-free, independent instances");
 return 0;
}
