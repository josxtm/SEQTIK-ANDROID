#!/usr/bin/env python3
"""Recreate neutral trial from original private stock kit. No firmware or APK."""
import argparse,hashlib,json,os,pathlib,shutil,subprocess,zipfile
HERE=pathlib.Path(__file__).resolve().parent
PIN='b208ec64ad3febef2e8d374d2a4f58452f7706fd16e8deff86346c463bf3233e'

def check(ok,msg):
    if not ok: raise ValueError(msg)

def main():
    ap=argparse.ArgumentParser();ap.add_argument('kit',type=pathlib.Path);ap.add_argument('destination',type=pathlib.Path);ap.add_argument('--rust-bin',type=pathlib.Path);ap.add_argument('--prepare-only',action='store_true');a=ap.parse_args()
    root=a.destination.resolve();check(not root.exists(),'Use a new empty destination')
    check(hashlib.sha256(a.kit.read_bytes()).hexdigest()==PIN,'kit SHA');root.mkdir()
    with zipfile.ZipFile(a.kit) as z:
        check(z.testzip() is None,'CRC')
        manifest=json.loads((HERE/'source-manifest.json').read_text());check(manifest['rev']=='6aa022580b3f264b58ff60a73896436c0775c5e8','revision')
        for entry in manifest['files']:
            name=pathlib.PurePosixPath(entry['path']);check(not name.is_absolute() and '..' not in name.parts,'unsafe name')
            b=z.read('stock-source/'+str(name));check(len(b)==entry['bytes'] and hashlib.sha256(b).hexdigest()==entry['sha256'],'source '+str(name));f=root/'stock'/str(name);f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(b)
    stock=root/'stock';shutil.copyfile(HERE/'workspace-Cargo.toml',stock/'Cargo.toml');(stock/'crates/fm1-core/build.rs').write_text('fn main() { println!("cargo::rustc-check-cfg=cfg(native_jit)"); }\n');(stock/'Cargo.lock').unlink()
    for p in (stock/'crates/fm1-soc/examples',): p.mkdir(parents=True,exist_ok=True);shutil.copyfile(HERE/'perf012.rs',p/'perf012.rs')
    shutil.copytree(stock,root/'candidate');subprocess.run(['patch','-p1','-i',str(HERE/'add-prefix.patch')],cwd=root/'candidate/crates',check=True)
    for v in ['stock','candidate']:
        check(hashlib.sha256((root/v/'crates/fm1-core/src/lib.rs').read_bytes()).hexdigest()=={'stock':'9d512ed493e7e4512cc7997b72f75aa98f9d14c29d6c93cffa8b114158210233','candidate':'c46e0550f0282b0063c71b27174e14791892ebb2ed2d7763a48e1b079a481ade'}[v],v+' core SHA')
    for f in ['measure-isolated.py','summarize.py','run-bench.py']:shutil.copyfile(HERE/f,root/f)
    if a.prepare_only: print('PASS: prepared pinned trees, no build');return
    check(a.rust_bin is not None,'provide path to verified Rust 1.100.1 bin');env=os.environ.copy();env['PATH']=str(a.rust_bin.resolve())+os.pathsep+env['PATH'];env['CARGO_HOME']=str(root/'cargo-home');env['CARGO_NET_OFFLINE']='true';env.pop('RUSTFLAGS',None);env.pop('CARGO_ENCODED_RUSTFLAGS',None)
    for tool in ['rustc','cargo']:
        check(subprocess.check_output([tool,'--version'],env=env,text=True).startswith(tool+' 1.100.1'),'toolchain version')
    for v in ['stock','candidate']:
        with (root/f'build-{v}.log').open('w') as f:subprocess.run(['cargo','build','--offline','--release','-p','fm1-soc','--example','perf012'],cwd=root/v,env=env,stdout=f,stderr=subprocess.STDOUT,check=True)
    subprocess.run(['python3','measure-isolated.py'],cwd=root,check=True)
    with (root/'result-isolated.json').open('w') as f:subprocess.run(['python3','summarize.py','evidence-isolated'],cwd=root,stdout=f,check=True)
if __name__=='__main__':main()
