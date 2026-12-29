#include <stdio.h>
#include <stdint.h>
#include <assert.h>
#include <stdlib.h>
typedef struct ScHost ScHost;
extern ScHost *sc_host_create(void);
extern int sc_host_destroy(ScHost*);
extern int sc_host_patch_status(ScHost*);
extern int sc_host_note(ScHost*,int,int);
extern int sc_host_candidate_receipt(unsigned,const char*,const char*);
int main(void){
 ScHost*a=sc_host_create(),*b=sc_host_create();assert(a&&b&&a!=b);
 assert(sc_host_patch_status(a)==0&&sc_host_patch_status(b)==0&&sc_host_note(a,60,90)<0);
 assert(sc_host_candidate_receipt(1,"GPL-3.0-only","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")<0); /* ROM always refused */
 assert(sc_host_candidate_receipt(2,"BSD-2-Clause","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")<0); /* no independently admitted source */
 assert(sc_host_candidate_receipt(2,"","")<0);
 assert(sc_host_destroy(a)==0&&sc_host_destroy(b)==0);
 puts("PASS SCINTILLA provenance gate closed, ROM/unknown resource rejected; independent unconfigured owners, no render");
}
