// SPDX-License-Identifier: GPL-3.0-only
// Lifecycle registry only: no DSP algorithm changes, no render API.
// Slot metadata is accessed atomically, payload exclusively by its unique
// owner thread. TLS pointer is a borrowed binding, not engine state.
enum{C2_SLOTS=64};
struct c2_slot{uint64_t handle,owner;unsigned char*arena;unsigned initialized;};
static struct c2_slot c2_slots[C2_SLOTS];
static uint64_t c2_serial,c2_owner_serial;
static _Thread_local uint64_t c2_owner;
#ifdef C2_HOST_DIAGNOSTIC
static _Thread_local unsigned c2_fail_stage;
int c2_fail_next(unsigned stage){if(stage>4||c2_active)return C2_INVALID;c2_fail_stage=stage;return 0;}
static int c2_inject(unsigned stage){if(c2_fail_stage!=stage)return 0;c2_fail_stage=0;return 1;}
#else
static int c2_inject(unsigned stage){(void)stage;return 0;}
#endif
#define C2_RESERVED (~(uint64_t)0)
static uint64_t c2_new_serial(uint64_t *counter,uint64_t limit){
 uint64_t n=__atomic_load_n(counter,__ATOMIC_RELAXED);
 for(;;){if(n>=limit)return 0;uint64_t next=n+1;
  if(__atomic_compare_exchange_n(counter,&n,next,0,__ATOMIC_RELAXED,__ATOMIC_RELAXED))return next;}
}
static uint64_t c2_new_handle(unsigned i){
 uint64_t n=c2_new_serial(&c2_serial,((~(uint64_t)0)>>7)-1);return n?(n<<7)|(i+1):0;
}
static struct c2_slot* c2_resolve(c2_handle h,int*r){
 unsigned idx=(unsigned)(h&127);
 if(!h||h==C2_RESERVED||idx<1||idx>C2_SLOTS){*r=C2_STALE;return ((void*)0);}
 struct c2_slot*s=&c2_slots[idx-1];
 if(__atomic_load_n(&s->handle,__ATOMIC_ACQUIRE)!=h){*r=C2_STALE;return ((void*)0);}
 if(!c2_owner||__atomic_load_n(&s->owner,__ATOMIC_ACQUIRE)!=c2_owner){*r=C2_OWNER;return ((void*)0);}
 if(c2_active){*r=C2_BUSY;return ((void*)0);}
 *r=C2_OK;return s;
}
static struct c2_slot* c2_bind(c2_handle h,int*r,unsigned require_init){
 struct c2_slot*s=c2_resolve(h,r);if(!s)return ((void*)0);
 if(require_init&&!s->initialized){*r=C2_LIFECYCLE;return ((void*)0);}
 c2_active=s->arena;return s;
}
static void c2_unbind(void){c2_active=((void*)0);}
static void c2_retire(struct c2_slot*s){
 __atomic_store_n(&s->handle,C2_RESERVED,__ATOMIC_RELEASE);
 void*a=s->arena;s->arena=((void*)0);s->initialized=0;
 __atomic_store_n(&s->owner,0,__ATOMIC_RELEASE);free(a);
 __atomic_store_n(&s->handle,0,__ATOMIC_RELEASE);
}
unsigned c2_abi_version(void){return 1;}
size_t c2_arena_bytes(void){return C2_ARENA_BYTES;}
c2_handle c2_create(void){
 if(c2_active||C2_ARENA_BYTES>128ULL*1024*1024/C2_SLOTS)return 0;
 if(!c2_owner){c2_owner=c2_new_serial(&c2_owner_serial,(~(uint64_t)0)-1);if(!c2_owner)return 0;}
 for(unsigned i=0;i<C2_SLOTS;i++){
  struct c2_slot*s=&c2_slots[i];uint64_t empty=0;
  if(!__atomic_compare_exchange_n(&s->handle,&empty,C2_RESERVED,0,__ATOMIC_ACQ_REL,__ATOMIC_ACQUIRE))continue;
  if(c2_inject(1)){__atomic_store_n(&s->handle,0,__ATOMIC_RELEASE);return 0;}
  void*m=((void*)0);size_t alignment=C2_ARENA_ALIGN<sizeof(void*)?sizeof(void*):C2_ARENA_ALIGN;
  if(posix_memalign(&m,alignment,C2_ARENA_BYTES)!=0){__atomic_store_n(&s->handle,0,__ATOMIC_RELEASE);return 0;}
  uint64_t h=c2_new_handle(i);if(!h){free(m);__atomic_store_n(&s->handle,0,__ATOMIC_RELEASE);return 0;}
  memset(m,0,C2_ARENA_BYTES);c2_active=m;c2_seed();c2_unbind();
  if(c2_inject(2)){free(m);__atomic_store_n(&s->handle,0,__ATOMIC_RELEASE);return 0;}
  s->arena=m;s->initialized=0;__atomic_store_n(&s->owner,c2_owner,__ATOMIC_RELEASE);
  __atomic_store_n(&s->handle,h,__ATOMIC_RELEASE);return h;
 }
 return 0;
}
int c2_init(c2_handle h){
 int r;struct c2_slot*s=c2_bind(h,&r,0);if(!s)return r;
 if(s->initialized){c2_unbind();return C2_LIFECYCLE;}
 // Real original boot without render. Settle only the splash gate in this
 // *control-only fixture*; NOT a production audio initialization.
 r=probe_boot();if(!r)r=probe_control_fixture();if(!r&&c2_inject(3))r=C2_RESOURCE;
 c2_unbind();if(r){c2_retire(s);return r;}
 s->initialized=1;return 0;
}
int c2_config(c2_handle h,unsigned p,unsigned e,unsigned preset){
 int r;if(!c2_bind(h,&r,1))return r;
 r=ns_select(p,e,preset);c2_unbind();return r;
}
int c2_ready(c2_handle h,unsigned p){int r;if(!c2_bind(h,&r,1))return r;r=probe_ready(p);c2_unbind();return r;}
int c2_param(c2_handle h,unsigned p,unsigned i,int val){int r;if(!c2_bind(h,&r,1))return r;r=probe_set(p,i,val);c2_unbind();return r;}
int c2_note_on(c2_handle h,unsigned p,unsigned n,unsigned v){int r;if(!c2_bind(h,&r,1))return r;r=probe_on(p,n,v);c2_unbind();return r;}
int c2_note_off(c2_handle h,unsigned p,unsigned n){int r;if(!c2_bind(h,&r,1))return r;r=probe_off(p,n);c2_unbind();return r;}
int c2_release(c2_handle h){int r;if(!c2_bind(h,&r,1))return r;r=probe_release();c2_unbind();return r;}
int c2_close(c2_handle h){
 int r;struct c2_slot*s=c2_bind(h,&r,0);if(!s)return r;
 r=s->initialized?probe_close():0;c2_unbind();c2_retire(s);return r;
}
int c2_reset(c2_handle h,c2_handle*replacement){
 if(!replacement)return C2_INVALID;*replacement=0;int r;
 struct c2_slot*s=c2_bind(h,&r,1);if(!s)return r;
 unsigned idx=(unsigned)(h&127)-1;uint64_t fresh=c2_new_handle(idx);
 if(!fresh){c2_unbind();return C2_RESOURCE;}
 // Invalidate prior generation before touching arena. No concurrent owner
 // operations; others resolve stale or foreign without reading its payload.
 __atomic_store_n(&s->handle,C2_RESERVED,__ATOMIC_RELEASE);
 r=probe_close();if(!r&&c2_inject(4))r=C2_RESOURCE;
 if(!r){memset(s->arena,0,C2_ARENA_BYTES);c2_seed();r=probe_boot();if(!r)r=probe_control_fixture();}
 c2_unbind();
 if(r){c2_retire(s);return r;}
 __atomic_store_n(&s->handle,fresh,__ATOMIC_RELEASE);*replacement=fresh;return 0;
}
int c2_inspect(c2_handle h,c2_info*out){
 if(!out)return C2_INVALID;int r;struct c2_slot*s=c2_bind(h,&r,1);if(!s)return r;
 c2_snapshot(out);out->arena=c2_hash(s->arena,C2_ARENA_BYTES,1469598103934665603ULL);c2_unbind();return 0;
}
#ifdef C2_HOST_DIAGNOSTIC
int c2_fx_sentinel(c2_handle h,int16_t value){int r;if(!c2_bind(h,&r,1))return r;c2_write_sentinel(value);c2_unbind();return 0;}
int c2_rng_step(c2_handle h,uint32_t*value){if(!value)return C2_INVALID;int r;if(!c2_bind(h,&r,1))return r;*value=rng();c2_unbind();return 0;}
#endif
