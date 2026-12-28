import re,pathlib,hashlib,json
root=pathlib.Path('dock')
contract=json.load(open('f08/dsp-contract.json'))
for e in contract['effects']:
 for source in e['sources']:
  p=root/source['file'];assert hashlib.sha256(p.read_bytes()).hexdigest()==source['sha256'],p
orig=root/'modules/fxcrush/crush.c';stock=orig.read_text();fixed=stock
for c,v in enumerate(('l','r')):
 a=f'held[{c}] = (({v} + ((1 << s) >> 1)) >> s) << s;'
 b=f'held[{c}] = (({v} + ((1 << s) >> 1)) >> s) * (1 << s);'
 assert fixed.count(a)==1;fixed=fixed.replace(a,b)
assert hashlib.sha256(fixed.encode()).hexdigest()==contract['crush_candidate_sha256']
pathlib.Path('fx/crush-fixed.c').write_text(fixed)
def transform(name,source,fields,struct,run='run',prefix=''):
 # Extract only owner callbacks and preserve arithmetic and parameter tables.
 start=source.index('static int init(') if name=='crush' else source.index('static int init(')
 if name=='phaser': start=source.index('#define CENTRE')
 if name=='flanger':start=source.index('static void set(')
 text=source[start:source.index('static const hb_fx_param_t')]
 text=re.sub(r'\b('+'|'.join(fields)+r')\b',lambda m:'q->'+m[0],text)
 text=text.replace('static int init(void)',f'static int {name}_init({struct} *q)').replace('static void set(uint32_t',f'static void {name}_set({struct} *q, uint32_t').replace('static void run(int32_t',f'static void {name}_run({struct} *q, int32_t')
 return prefix+text
parts=['''/* SPDX-License-Identifier: GPL-3.0-only */
/* Copyright (C) 2026 Joakim Eriksson, fm1-dock v1.2.0
 * Host state isolation/admission adapter by DOTJOS, SQST-100 F04.
 * Exact original arithmetic, except reviewed CRUSH signed-shift UB fix.
 * Owner thread only. No live integration or render performed here. */
#include "dock_fx.h"
#include <string.h>
#define STAGES 4
#define SW_FRAMES 512u
''']
parts.append(transform('crush',fixed,['shift','hold','wet','val','held','count'],'Crush'))
parts.append(transform('phaser',(root/'modules/fxphaser/phaser.c').read_text(),['inc','half','fb','wetg','dryg','val','ph','zs','last'],'Phaser'))
parts.append(transform('tremolo',(root/'modules/fxtremolo/tremolo.c').read_text(),['inc','depth','ph'],'Tremolo'))
shared=(root/'modules/lib/fx_sweep.h').read_text()
sw=shared[shared.index('static inline int32_t sw_sat'):shared.rfind('}#') if False else len(shared)]
sw=re.sub(r'\b(sw_buf|sw_c|sw_next|sw_new|sw_w|sw_ph)\b',lambda m:'q->'+m[0],sw).replace('static void sw_run(int32_t','static void flanger_run(Flanger *q, int32_t')
parts.append(sw)
parts.append(transform('flanger',(root/'modules/fxflanger/flanger.c').read_text(),['val','sw_next','sw_new'],'Flanger'))
parts.append('''
static const int ranges[4][4][3]={
 {{2,16,8},{1,40,4},{0,100,100}},
 {{0,100,25},{0,100,70},{0,100,40},{0,100,50}},
 {{1,100,40},{0,100,60}},
 {{0,100,20},{0,100,60},{0,90,55},{0,100,50}}
};
static const unsigned counts[]={3,4,2,4};
int dockfx_set(DockFx *s,unsigned key,int value){
 if(!s||s->kind>=4||key>=counts[s->kind]||value<ranges[s->kind][key][0]||value>ranges[s->kind][key][1])return -1;
 switch(s->kind){case 0:crush_set(&s->state.crush,key,value);break;case 1:phaser_set(&s->state.phaser,key,value);break;case 2:tremolo_set(&s->state.tremolo,key,value);break;case 3:flanger_set(&s->state.flanger,key,value);break;}
 s->params[key]=value;return 0;
}
int dockfx_init(DockFx *s,unsigned kind){
 if(!s||kind>=4)return -1;
 memset(s,0,sizeof(*s));s->kind=kind;
 switch(kind){case 0:crush_init(&s->state.crush);break;case 1:phaser_init(&s->state.phaser);break;case 2:tremolo_init(&s->state.tremolo);break;case 3:flanger_init(&s->state.flanger);break;}
 for(unsigned i=0;i<counts[kind];i++)if(dockfx_set(s,i,ranges[kind][i][2]))return -1;
 return 0;
}
/* Candidate only: caller must be sole owner. The pinned upstream contract
 * expects signed 16-bit domain and stereo interleaved at 44100 Hz.
 * Caller owns downstream master saturation; do not silently chain out-of-range.
 * No processing outside the admitted tablet. */
int dockfx_process(DockFx *s,int32_t *lr,unsigned n){
 if(!s||s->kind>=4||!lr||n==0||n>128)return -1;
 for(unsigned i=0;i<2*n;i++)if(lr[i]<-32767||lr[i]>32767)return -1;
 switch(s->kind){case 0:crush_run(&s->state.crush,lr,n);break;case 1:phaser_run(&s->state.phaser,lr,n);break;case 2:tremolo_run(&s->state.tremolo,lr,n);break;case 3:flanger_run(&s->state.flanger,lr,n);break;}
 return 0;
}
''')
pathlib.Path('fx/dock_fx.c').write_text('\n'.join(parts))
print('9/9 effect source hashes and historical CRUSH fixed source SHA exact')
