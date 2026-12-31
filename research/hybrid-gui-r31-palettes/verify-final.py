#!/usr/bin/env python3
"""Read-only admission of staging or a future signed QA APK; no signing or rendering."""
import hashlib, pathlib, re, sys, struct, zipfile, subprocess, xml.etree.ElementTree as ET
PINS={'lib/arm64-v8a/libns.so':'09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469','lib/arm64-v8a/libsq_dsp008.so':'a7d64ff42467dcc22f4f809122798aec85a49bbd7696184a76e5711963163264'}
CERT='e254271830a775ad82e9022d18034c5534a046fd2e76ef06544afe2cd2f40c29'
PACKAGE='org.mwave.seqtik.studio.hybridr31'
EXPERIMENTAL_CERT='3a6d92c14e01121954591eda83c68634f35adf7307a6f3fd31eabe75654660c8'
A='{http://schemas.android.com/apk/res/android}'
def require(condition,msg):
    if not condition: raise ValueError(msg)
def sha(b):return hashlib.sha256(b).hexdigest()
def elf(b):
    require(b[:6]==b'\x7fELF\x02\x01' and len(b)>=64,'ELF64')
    e=struct.unpack_from('<16sHHIQQQIHHHHHH',b)
    require(e[1:3]==(3,183) and e[9]==56 and e[5]+e[10]*56<=len(b),'AArch64 ET_DYN')
    loads=[struct.unpack_from('<IIQQQQQQ',b,e[5]+i*56) for i in range(e[10])]
    loads=[p for p in loads if p[0]==1]
    require(loads and all(p[-1]>=16384 and p[-1]&(p[-1]-1)==0 and (p[2]-p[3])%16384==0 and p[1]&3!=3 for p in loads),'ELF LOAD alignment/RWX')
def check_libs(read,paths):
    require(set(p for p in paths if p.startswith('lib/') and p.endswith('.so'))==set(PINS),'Unexpected library/ABI')
    for p,h in PINS.items():
        b=read(p);require(sha(b)==h,p+' hash mismatch');elf(b);print('PASS',p,h)
def stage(root):
    root=pathlib.Path(root)
    paths=[str(p.relative_to(root)) for p in root.rglob('*') if p.is_file()]
    require(not any(p.is_symlink() for p in root.rglob('*')),'symlink')
    require(not any(pathlib.Path(p).suffix.lower() in {'.apk','.dex','.p12','.jks','.keystore','.wav','.mp3','.flac','.ogg','.pcm'} for p in paths),'forbidden staging content')
    check_libs(lambda p:(root/p).read_bytes(),paths)
    tree=ET.parse(root/'AndroidManifest.xml').getroot()
    require(tree.attrib['package']==PACKAGE and tree.attrib[A+'versionCode']=='10014' and tree.attrib[A+'versionName']=='1.0-hybrid.3.1','identity')
    require(not any(x.tag.startswith('uses-permission') for x in tree),'permissions')
    sdk=tree.find('uses-sdk');require(sdk.attrib[A+'minSdkVersion']=='31' and sdk.attrib[A+'targetSdkVersion']=='36','SDK')
    app=tree.find('application');require(app.attrib[A+'allowBackup']=='false' and app.attrib[A+'extractNativeLibs']=='true','policy')
    require(sha((root/'tools/certificate.der').read_bytes())==CERT,'F00C public reference preserved')
    require(sha((root/'tools/experimental-certificate.der').read_bytes())==EXPERIMENTAL_CERT,'HYBRID experimental public certificate')
    require(len(list((root/'res').glob('mipmap-*/*.png')))==10,'icon')
    require((root/'res/mipmap-anydpi-v26/ic_launcher.xml').is_file(),'adaptive icon')
    require(not any(pathlib.PurePath(p).name.startswith(('Test','Run')) for p in paths if p.endswith('.class')),'test classes')
    manifest=root/'SHA256SUMS'
    if manifest.exists():
        entries={}
        for line in manifest.read_text().splitlines():
            h,n=line.split('  ',1);require(n not in entries,'duplicate manifest entry');entries[n]=h
        require(set(entries)==set(paths)-{'SHA256SUMS'},'manifest coverage')
        for p,h in entries.items():require(sha((root/p).read_bytes())==h,p+' staged pin')
    print('PASS stage identity, policy, certificate, icons, classes, manifest; no APK, DEX, audio or key')
def apk(file,bt,stage_root,previous):
    require(0<=previous<10014,'versionCode must exceed installed/last released code')
    root=pathlib.Path(stage_root);stage(root)
    bt=pathlib.Path(bt);file=pathlib.Path(file)
    run=lambda tool,*args:subprocess.check_output([str(bt/tool),*map(str,args)],text=True)
    sig=run('apksigner','verify','--verbose','--print-certs',file)
    require(re.search(r'^Verifies\s*$',sig,re.M) and re.search(r'^Verified using v[23](?:\.1)? scheme .*: true$',sig,re.M),'signature')
    require(re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$',sig,re.M)==[EXPERIMENTAL_CERT],'wrong signer')
    bad=run('aapt','dump','badging',file)
    require("package: name='"+PACKAGE+"' versionCode='10014' versionName='1.0-hybrid.3.1'" in bad,'identity')
    require("sdkVersion:'31'" in bad and "targetSdkVersion:'36'" in bad and "native-code: 'arm64-v8a'" in bad,'SDK/ABI')
    require(not re.search(r'^uses-permission',bad,re.M),'permissions')
    run('zipalign','-c','-P','16','4',file)
    with zipfile.ZipFile(file) as z:
        names=z.namelist();require(len(names)==len(set(names)) and z.testzip() is None,'ZIP CRC/duplicates')
        check_libs(z.read,names)
        for p in (root/'res').glob('mipmap-*/*.png'):
            from PIL import Image
            from io import BytesIO
            c=[n for n in names if n.rsplit('/',1)[0] in ('res/'+p.parent.name,'res/'+p.parent.name+'-v4') and n.endswith('/'+p.name)];require(len(c)==1,'icon missing or ambiguous')
            a=Image.open(p).convert('RGBA');b=Image.open(BytesIO(z.read(c[0]))).convert('RGBA');require(a.size==b.size and a.tobytes()==b.tobytes(),'icon pixels changed')
        require('res/mipmap-anydpi-v26/ic_launcher.xml' in names,'adaptive icon')
    print('PASS signed APK',sha(file.read_bytes()),file.stat().st_size)
if __name__=='__main__':
    try:
        if len(sys.argv)==3 and sys.argv[1]=='stage':stage(sys.argv[2])
        elif len(sys.argv)==6 and sys.argv[1]=='apk':apk(sys.argv[2],sys.argv[3],sys.argv[4],int(sys.argv[5]))
        else:raise ValueError('usage: stage DIR | apk APK BUILD_TOOLS STAGE LAST_VERSION_CODE')
    except (ValueError,OSError,subprocess.CalledProcessError) as e:
        print('NO-GO:',e,file=sys.stderr);sys.exit(1)
