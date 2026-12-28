import pathlib,hashlib,shutil,re,json,urllib.request
root=pathlib.Path('dock');dst=pathlib.Path('ports/scintilla')
for p in (root/'modules/scintilla/engine').glob('*'):
 if p.name.startswith('sc_presets'):continue # no original panel ROM or preset banks
 shutil.copyfile(p,dst/p.name)
# Move actual scratch to the sole owner instance; no math, rates or tables change.
p=dst/'sc_voice.c';s=p.read_text();i=s.index('typedef struct {\n    int32_t  amp[256]');j=s.index('static sc_lane_t LANE[SC_LANES];',i)+len('static sc_lane_t LANE[SC_LANES];')
struct=s[i:s.index('static sc_lane_t LANE',i)].strip()
s=s[:i]+s[j:];s=s.replace('    sc_voice_render_lane(v, p, out, n, 0);','    sc_lane_t scratch;\n    sc_voice_render_lane(v, p, out, n, &scratch);').replace('uint32_t n, unsigned lane)\n{','uint32_t n, sc_lane_t *w)\n{').replace('    sc_lane_t *const w = &LANE[lane < SC_LANES ? lane : 0];','')
assert 'LANE[' not in s;p.write_text(s)
p=dst/'sc_voice.h';s=p.read_text();s=s.replace('void sc_voice_render_lane(sc_voice_t *v, const sc_prep_t *p, int32_t *out, uint32_t n, unsigned lane);',struct+'\nvoid sc_voice_render_lane(sc_voice_t *v, const sc_prep_t *p, int32_t *out, uint32_t n, sc_lane_t *scratch);');assert struct in s;p.write_text(s)
p=dst/'sc_synth.h';s=p.read_text().replace('    uint32_t w;\n    int32_t lpl, lpr;','    uint32_t w;\n    int32_t scratch_l[256],scratch_r[256];\n    int32_t lpl, lpr;').replace('    sc_limiter_t lim;','    sc_limiter_t lim;\n    sc_lane_t voice_scratch[SC_LANES];\n    int32_t mix_l[256],mix_r[256],layer_l[256],layer_r[256];');p.write_text(s)
p=dst/'sc_synth.c';s=p.read_text().replace('    static int32_t ol[256], orr[256];','    int32_t *ol=r->scratch_l,*orr=r->scratch_r;').replace('    static int32_t L[256], R[256], l2[256], r2[256];','    int32_t *L=s->mix_l,*R=s->mix_r,*l2=s->layer_l,*r2=s->layer_r;').replace('bus[k], n, lane);','bus[k], n, &s->voice_scratch[lane < SC_LANES ? lane : 0]);')
# arrays now pointers: ensure memset size uses fixed length where relevant.
for var in ('L','R','l2','r2','ol','orr'):
 s=s.replace('sizeof '+var+',','256*sizeof(int32_t),').replace('sizeof('+var+')','(256*sizeof(int32_t))')
p.write_text(s)
for name in ('keys_dsp.h','keys_mi.h'): shutil.copyfile(root/'modules/keys'/name,pathlib.Path('ports/keys')/name)
# Exact upstream license, exclude unneeded media.
repo='joakimeriksson/fm1-dock';pin='859f94a8efa8e7261e910ccb53dc173446d187ea'
tree=json.load(open('dock-tree.json'))['tree']
for name in ('modules/keys/LICENSE-MIT-Plaits','modules/lib/hb_fm1.h'):
 x=next(x for x in tree if x['path']==name)
 data=urllib.request.urlopen(f'https://raw.githubusercontent.com/{repo}/{pin}/{name}',timeout=60).read()
 assert hashlib.sha1(f'blob {len(data)}\0'.encode()+data).hexdigest()==x['sha']
 out=root/name;out.parent.mkdir(parents=True,exist_ok=True);out.write_bytes(data)
shutil.copyfile(root/'modules/keys/LICENSE-MIT-Plaits','ports/keys/LICENSE-MIT-Plaits')
shutil.copyfile(root/'LICENSE','ports/LICENSE')
shutil.copyfile(root/'modules/scintilla/LICENSING.md','ports/scintilla/LICENSING.md')
# Extract just the verified KEYS preset literals and original voice type, no host app/board.
s=(root/'modules/keys/keys_module.c').read_text()
a=s.index('typedef struct {\n    const char *name;')
b=s.index('#define NPRESET',a)
pathlib.Path('ports/keys/presets.h').write_text('/* SPDX-License-Identifier: GPL-3.0-only */\n/* Copyright (C) 2026 Joakim Eriksson; exact module preset data. */\n'+s[a:b])
print('isolated SCINTILLA scratch; KEYS source & license pinned, no factory ROM imported')
