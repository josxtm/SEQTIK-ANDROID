// Linux x86_64 laboratory only. Record offsets, symbolize after the run.
#define _GNU_SOURCE
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/time.h>
#include <ucontext.h>
extern char __executable_start;
static volatile sig_atomic_t count, pcs[8192];
static void hit(int sig, siginfo_t *info, void *ctx) {
    uintptr_t pc=((ucontext_t *)ctx)->uc_mcontext.gregs[REG_RIP];
    uintptr_t off=pc-(uintptr_t)&__executable_start;
    if (count < 8192) {
        pcs[count] = off < INT32_MAX ? (int)off : 0;
        count++;
    }
}
void sample(int enabled) {
    struct sigaction action={.sa_sigaction=hit, .sa_flags=SA_SIGINFO|SA_RESTART};
    struct itimerval timer={0};
    if (enabled) {
        count=0;
        if(sigaction(SIGPROF,&action,NULL)) abort();
        timer.it_interval.tv_usec=timer.it_value.tv_usec=1000;
    }
    if(setitimer(ITIMER_PROF,&timer,NULL)) abort();
    if(!enabled) for(int i=0;i<count;i++) printf("0x%x\n",(unsigned)pcs[i]);
}
#include <time.h>
uint64_t cpu_ns(void) {
    struct timespec t;
    if (clock_gettime(CLOCK_THREAD_CPUTIME_ID,&t)) abort();
    return (uint64_t)t.tv_sec*1000000000+t.tv_nsec;
}
