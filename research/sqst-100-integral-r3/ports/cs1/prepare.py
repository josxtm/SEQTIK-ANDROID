# SPDX-License-Identifier: GPL-3.0-only
# Transform pinned DOCK CS1 voice/FX headers into serial context ownership.
# No UI, firmware, BSP, worker, preset bank or sample loading. Keep algorithm
# expressions and original single-core branch; fail if source shape changes.
import re,pathlib,shutil,hashlib
root=pathlib.Path('dock/modules/cs1');dst=pathlib.Path('ports/cs1')
def clean(s):return re.sub(r'/\*.*?\*/|//[^\n]*',lambda m:'\n'*m[0].count('\n'),s,flags=re.S)
for name in ['cs1_dsp.h','cs1_tables.h']:shutil.copyfile(root/name,dst/name)
v=clean((root/'cs1_voice.h').read_text());f=clean((root/'cs1_fx.h').read_text())
s=v.replace('#include "cs1_fx.h"',f)
# Explicit stock single-core path. No replacement worker stub.
s,n=re.subn(r'^static void worker_render[^\n]*\n','',s,flags=re.M);assert n==1
s,n=re.subn(r'uint32_t i, t0 = fm1_ticks\(\);','uint32_t i;',s);assert n==1
s,n=re.subn(r'    int submitted;\s*','\n',s);assert n==1
s,n=re.subn(r'    submitted = audio_worker_submit\(worker_render, 0\);\s*voices_render\(0, submitted \? 2u : 1u, g_mix\[0\]\);\s*if \(submitted\) \{\s*audio_worker_join\(\);\s*for \(i = 0; i < HALF_FRAMES; i\+\+\)\s*g_mix\[0\]\[i\] \+= g_mix\[1\]\[i\];\s*\}','    voices_render(0, 1u, g_mix[0]);',s);assert n==1
s,n=re.subn(r'    if \(submitted\) \{\s*for \(i = 0; i < 2u \* HALF_FRAMES; i\+\+\) \{ rv_src\[i\] = g_st\[i\]; g_st\[i\] \+= rv_wet\[i\]; \}\s*\} else \{\s*(fx_reverb\(g_st, rv_wet, HALF_FRAMES\);\s*for \(i = 0; i < 2u \* HALF_FRAMES; i\+\+\) g_st\[i\] \+= rv_wet\[i\];)\s*\}',r'    \1',s);assert n==1
s,n=re.subn(r'^    audio_cycles = fm1_ticks\(\) - t0;\s*','\n',s,flags=re.M);assert n==1
# Move macro dimensions before struct declaration, preserving exact values.
macro_names='NV NCH NTICK CHO_LEN DLY_LEN RV_AP0_L RV_AP0_R RV_D1_L RV_D1_R RV_AP1_L RV_AP1_R RV_D2_L RV_D2_R SH_LEN'.split()
macros=[]
for name in macro_names:
 pattern=r'^#define '+name+r' .*?$';m=re.search(pattern,s,re.M);assert m,name;macros.append(m[0]);s=s[:m.start()]+s[m.end():]
start=s.index('static patch_t patch;')
prefix=s[:start];body=s[start:]
# Extract mutable file-scope declarations. Primitive arrays/structs from
# source use no function-pointer or comma initializer; fail for unexpected.
decl_re=re.compile(r'^static (?!const\b|inline\b)(?:volatile )?(patch_t|voice_t|svf_t|int32_t|uint32_t|uint8_t|uint16_t|int16_t)\s+([^;\n]+);',re.M)
fields=[];init=[];names=[]
def grab(m):
 typ=m[1];d=m[2].replace(' FM1_POOL','').strip()
 if '(' in d: return m[0] # function (none should match because ';' body)
 for item in d.split(','):
  item=item.strip();left,sep,right=item.partition('=');left=left.strip()
  name=re.fullmatch(r'([A-Za-z_]\w*)(?:\s*\[[^]]+\])*',left)
  assert name,(typ,item)
  n=name[1];assert n not in names,n;names.append(n)
  fields.append(typ+' m_'+left+';')
  if sep:init.append(f'ctx->m_{n}={right.strip()};')
 return ''
body=decl_re.sub(grab,body)
assert len(names)>=60,len(names)
# Remove globals that are now unreachable worker/timing storage only from
# context? Keep their fields for traceability; compiler does not access.
# Add context argument to every static function from voice + FX, including
# pure helpers, so callers never need context globals. Names cannot collide
# with DSP helpers; all referenced calls are rewritten before definitions.
defs=re.compile(r'^static (?:inline )?[\w\s*]+?\b(\w+)\(([^\n]*)\)(?=\s*\{)',re.M)
funcs=[m[1] for m in defs.finditer(body)]
assert len(funcs)>=25,len(funcs)
for fn in funcs:
 pat=r'\b'+fn+r'\('
 body=re.sub(pat,fn+'(ctx, ',body)
 body=body.replace(fn+'(ctx, )',fn+'(ctx)')
 body=re.sub(r'(^static (?:inline )?[\w\s*]+?\b'+fn+r'\()ctx, void\)',r'\1CS1Ctx *ctx)',body,flags=re.M)
 body=re.sub(r'(^static (?:inline )?[\w\s*]+?\b'+fn+r'\()ctx, ',r'\1CS1Ctx *ctx, ',body,flags=re.M)
# Unique mutable identifiers; field references in original source remain literal.
globpat=re.compile(r'(?<![.>])\b('+'|'.join(sorted(names,key=len,reverse=True))+r')\b')
body=globpat.sub(lambda m:'ctx->m_'+m[1],body)
# source authentic INIT_PATCH and exact patch validator: no bank/ROM.
app=clean((root/'cs1/cs1.c').read_text())
initial=re.search(r'static const patch_t INIT_PATCH = \{.*?\n\};',app,re.S)[0]
valid=re.search(r'static int patch_valid\(const patch_t \*p\).*?\n\}',app,re.S)[0]
host='''/* SPDX-License-Identifier: GPL-3.0-only; original CS-1 DSP by twochannels, DOCK adaptation Joakim Eriksson. */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#define FS 44100u
#define HALF_FRAMES 256u
#include "cs1_dsp.h"
'''+ '\n'.join(macros)+'\n'+prefix+'\ntypedef struct CS1Ctx {pthread_t owner;int configured;\n'+'\n'.join(fields)+'\n} CS1Ctx;\n'+body+'\n'+initial+'\n'+valid+'''
static int owns(CS1Ctx *ctx){return ctx&&pthread_equal(ctx->owner,pthread_self());}
CS1Ctx *cs1_host_create(void){CS1Ctx *ctx=calloc(1,sizeof *ctx);if(ctx){ctx->owner=pthread_self();
'''+ '\n'.join(init)+'''
}return ctx;}
int cs1_host_initial(CS1Ctx *ctx){if(!owns(ctx)||ctx->configured||!patch_valid(&INIT_PATCH))return -1;ctx->m_patch=INIT_PATCH;ctx->configured=1;return 0;}
int cs1_host_note(CS1Ctx *ctx,unsigned pitch,unsigned velocity){if(!owns(ctx)||!ctx->configured||pitch<1||pitch>127||velocity>127)return -1;if(velocity)voice_on(ctx,pitch,velocity);else voice_off(ctx,pitch);return 0;}
unsigned cs1_host_gates(CS1Ctx *ctx){if(!owns(ctx)||!ctx->configured)return 0;unsigned n=0;for(unsigned i=0;i<NV;i++)if(ctx->m_voices[i].gate)n++;return n;}
int cs1_host_release(CS1Ctx *ctx){if(!owns(ctx)||!ctx->configured)return -1;for(unsigned i=0;i<NV;i++)ctx->m_voices[i].gate=0;return 0;}
int cs1_host_render_native(CS1Ctx *ctx,int32_t *out,unsigned frames){if(!owns(ctx)||!ctx->configured||!out||frames!=HALF_FRAMES)return -1;memset(out,0,frames*2*sizeof *out);voices_block(ctx,out,frames);return 0;}
int cs1_host_destroy(CS1Ctx *ctx){if(!owns(ctx))return -1;free(ctx);return 0;}
size_t cs1_host_size(void){return sizeof(CS1Ctx);}
'''
(dst/'host.c').write_text(host)
print(f'Extracted {len(names)} mutable fields and explicit context arguments to {len(funcs)} functions; stock serial branch, no worker/BSP.')
print('Fields:',','.join(names))
