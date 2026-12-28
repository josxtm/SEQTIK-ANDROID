#!/usr/bin/env python3
"""Offline QA key custody and read-only APK release admission. No secrets in arguments."""
import argparse, hashlib, json, os, pathlib, re, shutil, struct, subprocess, sys, tempfile, zipfile
PACKAGE='org.mwave.seqtik.studio.qa'
DSP='09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469'
R7='b05b239c9266302db8838d4569039b68a216e2a74085c9e3d1445c78730acfd7'
ALIAS='seqtik-studio-qa'
def require(ok, message):
    if not ok: raise ValueError(message)
def sha(path):
    with open(path,'rb') as f: return hashlib.file_digest(f,'sha256').hexdigest()
def pin(s): return isinstance(s,str) and re.fullmatch('[a-f0-9]{64}',s) is not None
def copy_verified(src,dst):
    src,dst=pathlib.Path(src),pathlib.Path(dst)
    require(src.is_file() and not src.is_symlink() and not dst.is_symlink(),'Invalid custody path')
    require(src.resolve()!=dst.resolve() and (not dst.exists() or not os.path.samefile(src,dst)),'Distinct files required')
    h=sha(src)
    if not dst.exists():
        fd=os.open(dst,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
        with os.fdopen(fd,'wb') as out, open(src,'rb') as inp:
            shutil.copyfileobj(inp,out);out.flush();os.fsync(out.fileno())
    require(dst.is_file() and sha(dst)==h and src.stat().st_size==dst.stat().st_size,'Backup differs; preserve both and investigate.')
    return h
def verify_cert(log,expected):
    require(pin(expected),'Public certificate pin required')
    require(re.search(r'^Verifies\s*$',log,re.M),'APK not verified')
    require(re.search(r'^Verified using v[23](?:\.1)? scheme .*: true$',log,re.M),'Modern signature missing')
    certs=re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})$',log,re.M)
    require(len(certs)==1 and certs[0].lower()==expected,'Signer mismatch or ambiguity')
def verify_badging(log,version,name,previous):
    require(isinstance(version,int) and 10000<=version<=2100000000 and version>previous,'Non-increasing version')
    m=re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",log,re.M)
    require(m and (m.group(1),int(m.group(2)),m.group(3))==(PACKAGE,version,name),'Wrong package/version')
    require(re.search(r"^sdkVersion:'31'\s*$",log,re.M) and re.search(r"^targetSdkVersion:'36'\s*$",log,re.M),'SDK mismatch')
    require(re.search(r"^native-code:\s+'arm64-v8a'\s*$",log,re.M),'Wrong ABI')
    require('android.permission.INTERNET' not in log,'INTERNET not permitted')
def elf_align(data):
    require(len(data)>=64 and data[:6]==b'\x7fELF\x02\x01','Invalid ELF64 little endian')
    e=struct.unpack_from('<16sHHIQQQIHHHHHH',data)
    require(e[2]==183 and e[1]==3 and e[9]==56 and e[5]+e[10]*56<=len(data),'Invalid AArch64 ELF')
    loads=[]
    for i in range(e[10]):
        p=struct.unpack_from('<IIQQQQQQ',data,e[5]+i*56)
        if p[0]==1:
            require(p[-1]>=16384 and p[-1]&(p[-1]-1)==0 and (p[2]-p[3])%16384==0,'ELF load not 16 KiB aligned');loads.append(p[-1])
    require(loads,'No ELF load segments')
    return loads
def verify_receipt(r,expected):
    require(pin(expected) and r.get('schema')=='seqtik.qa.custody/v1','Custody receipt required')
    require(r.get('certificate_sha256')==expected and pin(r.get('backup_sha256')),'Invalid custody pin')
    require(r.get('verified_private_key_access_twice') is True and r.get('owner_confirmed_offline_independent_media') is True,'Custody not established')
def apk_contents(apk,r7):
    require(sha(r7)==R7,'R7 baseline mismatch')
    with zipfile.ZipFile(apk) as z, zipfile.ZipFile(r7) as ref:
        names=z.namelist()
        require(len(names)==len(set(names)) and z.testzip() is None,'Duplicate or corrupt APK member')
        libraries=[n for n in names if n.startswith('lib/') and n.endswith('.so')]
        require(libraries==['lib/arm64-v8a/libns.so'],'Unexpected native libraries')
        b=z.read(libraries[0]);require(hashlib.sha256(b).hexdigest()==DSP,'DSP changed')
        aligns=elf_align(b)
        icons=[n for n in ref.namelist() if '/ic_launcher' in n and n.endswith('.png')]
        require(len(icons)==10 and all(n in names and z.read(n)==ref.read(n) for n in icons),'Official icon raster changed')
        require('res/mipmap-anydpi-v26/ic_launcher.xml' in names,'Adaptive icon missing')
        return {'zip_entries':len(names),'dsp_sha256':DSP,'elf_load_alignments':aligns,'icon_png_identical':len(icons)}
def run(args,capture=False):
    return subprocess.run([str(x) for x in args],check=True,text=True,stdout=subprocess.PIPE if capture else None).stdout
def export_and_prove(store,d):
    cert=d/'cert.der'; csr=d/'proof.csr'
    # keytool reads passwords interactively from the owner's terminal, never from argv or a file.
    run(['keytool','-exportcert','-storetype','PKCS12','-keystore',store,'-alias',ALIAS,'-file',cert])
    run(['keytool','-certreq','-storetype','PKCS12','-keystore',store,'-alias',ALIAS,'-file',csr])
    require(cert.stat().st_size>0 and csr.stat().st_size>0,'Missing public proof')
    return cert.read_bytes()
def provision(a):
    require(sys.stdin.isatty(),'Run in an interactive owner terminal')
    o,b,p=map(pathlib.Path,(a.original,a.backup,a.public_output))
    require(o.parent.is_dir() and b.parent.is_dir() and p.is_dir(),'Create private local directories first')
    require(o.parent.resolve()!=b.parent.resolve() and o.resolve()!=b.resolve(),'Independent backup path required')
    require(not o.is_symlink() and not b.is_symlink(),'No links')
    require(input('Confirm private non-synced original and separate offline backup medium (write SI): ' )=='SI','Owner confirmation required')
    require(not (p/'certificate.der').exists() and not (p/'custody.json').exists(),'Public result already exists; preserve it')
    if a.create:
        require(not o.exists() and not b.exists(),'Existing key or backup; do NOT create a replacement')
        if os.name!='nt':os.umask(0o077)
        run(['keytool','-genkeypair','-keystore',o,'-storetype','PKCS12','-alias',ALIAS,'-keyalg','RSA','-keysize','3072','-validity','3650','-dname','CN=SEQTIK Studio QA, O=MWAVE-FM1'])
    require(o.is_file(),'Existing persistent PKCS12 required')
    with tempfile.TemporaryDirectory() as td:
        d=pathlib.Path(td); (d/'a').mkdir();(d/'b').mkdir()
        ca=export_and_prove(o,d/'a');h=copy_verified(o,b);cb=export_and_prove(b,d/'b')
        require(ca==cb and sha(o)==h and sha(b)==h,'Recovery mismatch')
        r={'schema':'seqtik.qa.custody/v1','certificate_sha256':hashlib.sha256(ca).hexdigest(),'backup_sha256':h,'verified_private_key_access_twice':True,'owner_confirmed_offline_independent_media':True}
        with open(p/'certificate.der','xb') as f:f.write(ca)
        with open(p/'custody.json','x',encoding='utf-8') as f:json.dump(r,f,indent=2);f.write('\n')
        print('Public certificate SHA256:',r['certificate_sha256'])
        print('PASS local key + independent encrypted PKCS12 reread. Share ONLY certificate.der and custody.json via an authorized channel.')
def verify(a):
    r=json.loads(pathlib.Path(a.receipt).read_text());verify_receipt(r,a.cert_sha256)
    require(sha(a.cert_der)==a.cert_sha256,'DER differs from registered pin')
    log=run([a.apksigner,'verify','--verbose','--print-certs',a.apk],True);verify_cert(log,a.cert_sha256)
    badging=run([a.aapt,'dump','badging',a.apk],True);verify_badging(badging,a.version_code,a.version_name,a.previous_version)
    run([a.zipalign,'-c','-P','16','4',a.apk])
    result=apk_contents(a.apk,a.r7)
    result.update({'sha256':sha(a.apk),'size':pathlib.Path(a.apk).stat().st_size,'certificate_sha256':a.cert_sha256,'package':PACKAGE,'version_code':a.version_code,'version_name':a.version_name,'apk_signature':'VERIFIED','zipalign_16KiB':'VERIFIED'})
    print(json.dumps(result,indent=2))
def main():
    p=argparse.ArgumentParser();sub=p.add_subparsers(dest='cmd',required=True)
    s=sub.add_parser('custody');s.add_argument('original');s.add_argument('backup');s.add_argument('public_output');s.add_argument('--create',action='store_true');s.set_defaults(func=provision)
    s=sub.add_parser('verify');s.add_argument('apk');s.add_argument('r7');s.add_argument('receipt');s.add_argument('cert_der');s.add_argument('cert_sha256');s.add_argument('--previous-version',required=True,type=int);s.add_argument('--version-code',required=True,type=int);s.add_argument('--version-name',required=True)
    for t in ('aapt','apksigner','zipalign'):s.add_argument('--'+t,default=t)
    s.set_defaults(func=verify);a=p.parse_args()
    try: a.func(a)
    except (ValueError,OSError,subprocess.CalledProcessError) as e:
        print('NO GO:',str(e),file=sys.stderr);return 1
    return 0
if __name__=='__main__':sys.exit(main())
