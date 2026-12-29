#include <stdio.h>
#include <stdint.h>
#include <assert.h>
#include <stdlib.h>
typedef struct CS1Ctx CS1Ctx;
extern CS1Ctx *cs1_host_create(void);
extern int cs1_host_destroy(CS1Ctx *);
extern int cs1_host_initial(CS1Ctx *);
extern int cs1_host_note(CS1Ctx *,unsigned,unsigned);
extern unsigned cs1_host_gates(CS1Ctx *);
extern int cs1_host_release(CS1Ctx *);
extern size_t cs1_host_size(void);
int main(void){
 CS1Ctx *a=cs1_host_create(),*b=cs1_host_create();
 assert(a&&b&&a!=b&&cs1_host_size()>200000u);
 assert(cs1_host_note(a,60,90)<0);
 assert(cs1_host_initial(a)==0&&cs1_host_initial(b)==0);
 assert(cs1_host_note(a,60,90)==0&&cs1_host_gates(a)==1&&cs1_host_gates(b)==0);
 assert(cs1_host_note(a,60,0)==0&&cs1_host_gates(a)==0);
 assert(cs1_host_note(b,64,80)==0&&cs1_host_release(b)==0&&cs1_host_gates(b)==0);
 assert(cs1_host_note(b,128,80)<0&&cs1_host_destroy(a)==0&&cs1_host_destroy(b)==0);
 puts("PASS CS-1 explicit state, initial panel patch, note control isolation, release, bounds; no render");
}
