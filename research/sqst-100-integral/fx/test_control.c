/* SPDX-License-Identifier: GPL-3.0-only. Arithmetic and metadata only:
 * never invoke processing/render or produce audio. */
#include "dock_fx.h"
#include <assert.h>
#include <stdio.h>
#include <string.h>
int main(void){
 int count=0;for(unsigned i=0;i<4;i++){DockFx a,b;assert(!dockfx_init(&a,i)&&!dockfx_init(&b,i));assert(!memcmp(&a,&b,sizeof a));DockFx orig=b;
  int min=i==0?2:i==2?1:0;assert(!dockfx_set(&a,0,min));assert(memcmp(&a,&b,sizeof a));assert(!memcmp(&b,&orig,sizeof b));assert(dockfx_set(&a,9,0)==-1);assert(dockfx_set(&a,0,-1)==-1);assert(!memcmp(&b,&orig,sizeof b));
  assert(dockfx_process(&a,NULL,1)==-1);printf("PASS independent state and bounds kind %u, %zu bytes\n",i,sizeof a);count++;
 }
 /* Validate the corrected signed integer expression independently, not audio. */
 unsigned long long cases=0;for(int s=0;s<=14;s++){int step=1<<s;
   for(int v=-32767;v<=32767;v++){
    int q=v+(step>>1),expect=q/step;if(q<0&&q%step)expect--;
    int actual=((v+((1<<s)>>1))>>s)*(1<<s);
    assert(actual==expect*step);cases++;
   }}
 printf("PASS %llu integer rounding cases; zero render calls, %d independent controls\n",cases,count);
 return 0;
}
