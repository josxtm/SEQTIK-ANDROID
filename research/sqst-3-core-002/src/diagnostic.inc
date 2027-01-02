// SPDX-License-Identifier: GPL-3.0-only
// C2VAR resolves each object to its context field (or the single original
// reference object). No output buffers are returned and no renderer called.
static uint64_t c2_hash(const void *p,size_t n,uint64_t h){
 const unsigned char *b=(const unsigned char *)p;
 for(size_t i=0;i<n;i++){h^=b[i];h*=1099511628211ULL;}return h;
}
static void c2_snapshot(c2_info *o){
 memset(o,0,sizeof *o);uint64_t h=1469598103934665603ULL;
 #define HASH(x) h=c2_hash((const void *)&C2VAR(x),sizeof(C2VAR(x)),h)
 HASH(trk);HASH(ns_held);HASH(ns_chosen);HASH(ns_state);HASH(rng_state);HASH(mod_seed);
 HASH(formant_nz);HASH(phys_nz);HASH(dly_buf);HASH(cho_buf);HASH(rev_comb);HASH(lim_env);HASH(panic_req);
 #undef HASH
 o->controls=h;o->rng=C2VAR(rng_state);o->mod_rng=C2VAR(mod_seed);
 o->delay=C2VAR(dly_buf)[0];o->chorus=C2VAR(cho_buf)[0];o->reverb=C2VAR(rev_comb)[0];
 o->parts=probe_parts();o->voice_limit=probe_voice_limit();o->voices=probe_voices();
 for(unsigned p=0;p<o->parts;p++)for(unsigned n=0;n<128;n++)o->held+=(probe_held(p,n)==1);
 o->zero_render=probe_zero_render();
 // All three initial pointer dependencies discovered by compiler AST.
 o->rebased=(C2VAR(mpc_io)==C2VAR(ui).mpc)+(C2VAR(ml_io)==C2VAR(ui).ml.io)+(C2VAR(ml_tab)==C2VAR(favorites).factory[14]);
}
static void c2_write_sentinel(int16_t v){
 C2VAR(dly_buf)[0]=v;C2VAR(cho_buf)[0]=v;C2VAR(rev_comb)[0]=v;
}
