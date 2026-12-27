"""Build-tree adaptations only. GPL-3.0-only. Source inputs stay immutable."""
from pathlib import Path
import hashlib,json,re,zipfile
root=Path('out/source')
pins=Path('../sqst-ns-001')
with zipfile.ZipFile('upstream.zip') as z:z.extractall(root)
for p,h in json.loads((pins/'evidence/source-sha256.json').read_text()).items():
    assert hashlib.sha256((root/p).read_bytes()).hexdigest()==h,p
def edit(path,fn):
    p=root/path
    s=p.read_text()
    t=fn(s)
    assert t!=s,path
    p.write_text(t)
def cut(s,a,b,repl):
    i=s.index(a);j=s.index(b,i)
    return s[:i]+repl+s[j:]
# Retain copyright headers. No physical peripheral implementations, pointers or DMA.
def offline(s):
    head=s[:s.index('#define FM1_',s.index('#include "fm1_cc.h"'))]
    signatures=re.findall(r'^FM1_INLINE ([^\n{]+\))',s,re.M)
    assert signatures
    return head+'/* SEQTIK NS-002: disconnected Android HAL */\n'+''.join(
        'FM1_INLINE '+sig+' { '+('' if sig.startswith('void ') else 'return 0;')+' }\n'
        for sig in signatures)
for path in ('firmware/bsp/chip/fm1_usb.h','firmware/hal/fm1_uart.h'):edit(path,offline)
edit('firmware/bsp/chip/fm1_xip.h',lambda s:s[:s.index('#define FM1_XIP')]+'''
/* SEQTIK NS-002: no XIP window. Only empty local slots for headless tests. */
static const uint8_t *fm1_xip_ptr(uint32_t off) {
    static const uint64_t empty[0x14000/8];
    (void)off; return (const uint8_t *)empty;
}
''')
def sample(s):
    s=cut(s,'static void smp_user_scan(uint32_t k)','/* A missing sample','''/* NS-002: external slots not admitted. No pointer rebasing. */
static void smp_user_scan(uint32_t k){
    if(k<SMP_USER_SLOTS){usr_nz[k]=0; smp_user_gen++; slc_user_scan(k,0);}
}
''')
    a=s.index('{',s.index('static void smp_sine('))
    return s[:a]+'{ abort(); /* never synthesize missing material */ }'+s[s.index('\n}',a)+2:]
edit('firmware/src/eng_sample.c',sample)
# Preserve reserved numeric slots, remove their dispatch, presets and rendering.
for mod in ['eng_sample','eng_grain']:
    edit('firmware/src/'+mod+'.c',lambda s:re.sub(
        r'(static const engine_t ENG_\w+ = \{).*?\n\};',
        r'\1 .name = "EXCLUDED" };',s,flags=re.S))
edit('firmware/src/engines.c',lambda s:s.replace('return e < NENGINES && (FELUCCA_FM4', 'return e < NENGINES && e!=4 && e!=8 && (FELUCCA_FM4'))
for mod in ['eng_sample','eng_grain','ui_graph']:
    edit('firmware/src/'+mod+'.c',lambda s:re.sub(r'SMP_DATA\[([^\]]+)\]',r'ns_resource_byte(\1)',s))
for mod in ['ui_draw','ui_layer']:
    edit('firmware/src/'+mod+'.c',lambda s:re.sub(r'\(uint32_t\)\(uintptr_t\)(sp->fn|sp->p|a->name\(TSEL, a->arg\))',r'ns_ptrhash((uintptr_t)\1)',s))
edit('web/emu/felucca_web.c',lambda s:s.replace('static uint8_t nor[','''static uint32_t ns_ptrhash(uintptr_t n){return (uint32_t)(n^(n>>32));}
_Alignas(8) static uint8_t nor[''').replace('#define EXPORT __attribute__((used, visibility("default")))','#define EXPORT static'))
# Generate the single implementation from DOTJOS, retaining its guarded select/ready lifecycle.
src=(pins/'src/felucca_native.c').read_text()
src=src.replace('if(e!=0 && e!=2 && e!=3 && e!=6 && e!=7 && e!=11)return NS_UNSUPPORTED;',
    'if(e==12 && index==7)return NS_UNSUPPORTED; /* no FM6 SLOT changes */')
src=src.replace('if(note<1||note>=128||vel<1||vel>127)', 'if(!vel)return ns_note_off(part,note);\n if(note<1||note>=128||vel>127)')
src=src.replace('if(web_boot_ms || song.playing', 'if(web_boot_ms || trk[part].xf_on || song.playing')
src=src.replace('if(ns_state)return NS_CLOSED;', 'if(ns_state)return NS_CLOSED;\n if(!ns_catalog_ok())return NS_UNSUPPORTED;')
src=src.replace('static unsigned ns_state;', '#include "identity.h"\nstatic unsigned ns_state;')
Path('out/host.c.gen').write_text(src)
cat=Path('../sqst-014-codex/discovery/felucca-1.8.4.json')
assert hashlib.sha256(cat.read_bytes()).hexdigest()==json.loads((pins/'matrix.json').read_text())['catalog_sha256']
data=json.loads(cat.read_bytes())
allowed={0:12,2:6,3:5,5:4,6:5,7:5,9:9,10:4,11:4,12:8}
data['engines']=[e for e in data['engines'] if e['engineId'] in allowed]
assert {e['engineId']:len(e['presets']) for e in data['engines']}==allowed
Path('out/catalog.json').write_text(json.dumps({'engines':[
    dict(engineId=e['engineId'],name=e['name'],presets=[
        dict(presetId=p['presetId'],name=p['name']) for p in e['presets']])
    for e in data['engines']]}))
checks=[]
for e in data['engines']:
    n=e['engineId']
    checks.append(f'if(strcmp(ENGINES[{n}]->name,"{e["name"]}")||ENGINES[{n}]->npresets!={e["rawCount"]})return 0;')
    for p in e['presets']:
        assert p.get('aliasOf') is None and 0<=p['presetId']<allowed[n]
        t=f'ENGINES[{n}]->presets[{p["presetId"]}]'
        checks.append(f'if(strcmp({t}.name,"{p["name"]}")||memcmp({t}.e,(int8_t[]){{'+','.join(map(str,p['engineValues']))+'},8))return 0;')
Path('out/identity.h').write_text('static int ns_catalog_ok(void){\n'+'\n'.join(checks)+'\nreturn 1;}\n')
edit('firmware/src/core.h',lambda s:s.replace('(NENGINES - !FELUCCA_FM4)', '10'))
edit('firmware/src/engines.c',lambda s:s.replace('2, 3, 4, 5, 6, 7, 8, 9,','2, 3, 5, 6, 7, 9,'))
