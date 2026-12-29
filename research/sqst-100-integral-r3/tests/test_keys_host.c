#include <stdio.h>
#include <stdint.h>
#include <assert.h>
#include <stdlib.h>
typedef struct KeysHost KeysHost;
extern KeysHost *keys_host_create(void);
extern int keys_host_destroy(KeysHost *);
extern int keys_host_preset(KeysHost *,unsigned);
extern int keys_host_cut(KeysHost *);
extern unsigned keys_host_rate_out(KeysHost *);
extern int keys_host_state(KeysHost *,unsigned *,unsigned *);
int main(void){
 KeysHost *a=keys_host_create(),*b=keys_host_create();
 assert(a&&b&&keys_host_rate_out(a)==44100);
 unsigned p=99,phase=99;
 assert(keys_host_preset(a,9)==0&&keys_host_state(a,&p,&phase)==0&&p==9&&phase==0);
 assert(keys_host_state(b,&p,&phase)==0&&p==0&&phase==0);
 assert(keys_host_preset(a,10)<0&&keys_host_cut(a)==0&&keys_host_destroy(a)==0&&keys_host_destroy(b)==0);
 puts("PASS KEYS output-rate contract, preset bounds and per-instance control state, no note/render");
}
