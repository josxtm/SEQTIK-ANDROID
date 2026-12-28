import urllib.request,json,hashlib,pathlib,concurrent.futures as cf
repo='joakimeriksson/fm1-dock';pin='859f94a8efa8e7261e910ccb53dc173446d187ea'
def get(url):return urllib.request.urlopen(url,timeout=60).read()
j=json.loads(get(f'https://api.github.com/repos/{repo}/git/trees/{pin}?recursive=1'))
assert not j['truncated'];pathlib.Path('dock-tree.json').write_text(json.dumps(j))
pfx=('modules/fx','modules/freeverb/','modules/lib/fx_','modules/scintilla/','modules/cs1/','modules/keys/','modules/obervave/','modules/fm106/','firmware/dock/')
paths=[x for x in j['tree'] if x['type']=='blob' and (x['path'].startswith(pfx) or x['path'] in ('LICENSE','LICENSING.md')) and x['path'].endswith(('.c','.h','.inc','.toml','.md','.txt','.py','.cpp','.hpp','LICENSE')) and x.get('size',0)<2_000_000]
def one(x):
 p=pathlib.Path('dock')/x['path'];p.parent.mkdir(parents=True,exist_ok=True)
 b=get(f'https://raw.githubusercontent.com/{repo}/{pin}/{x["path"]}')
 assert hashlib.sha1(f'blob {len(b)}\0'.encode()+b).hexdigest()==x['sha'],x['path']
 p.write_bytes(b);return x['path']
with cf.ThreadPoolExecutor(max_workers=12) as ex:
 for p in ex.map(one,paths):print(p,flush=True)
print('Verified',len(paths))
