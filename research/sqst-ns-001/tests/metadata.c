/* SPDX-License-Identifier: MIT */
#include <stdio.h>
#include <string.h>
extern unsigned ns_mit_presets(unsigned);
extern const char* ns_mit_name(unsigned,unsigned);
extern int ns_mit_valid(unsigned,unsigned,unsigned,int);
extern int ns_mit_has_render(unsigned);
extern unsigned ns_mit_rate(void),ns_mit_block(void);
int main(void){
 static const unsigned ids[]={0,2,3,6,7,11}, counts[]={12,6,5,5,5,4};
 unsigned n=0;
 for(unsigned i=0;i<6;i++){
  unsigned id=ids[i],want=counts[i];
  if(ns_mit_presets(id)!=want||!ns_mit_has_render(id)||ns_mit_name(id,want)||
      ns_mit_valid(id,0,8,0)||ns_mit_valid(id,want,0,0))return 1;
  for(unsigned p=0;p<want;p++)if(!ns_mit_name(id,p)||!*ns_mit_name(id,p))return 2;else n++;
 }
 if(n!=37||ns_mit_presets(1)||ns_mit_has_render(13)||ns_mit_rate()!=44100||
    ns_mit_block()!=32||strcmp(ns_mit_name(0,4),"ACID")||
    ns_mit_valid(0,0,0,10000)||ns_mit_valid(0,0,0,-10000))return 3;
 puts("PASS metadata: 6 motors, 37 presets, ANALOG ACID, bounds, reserved/unknown, rate/block; zero render calls");
 return 0;
}
