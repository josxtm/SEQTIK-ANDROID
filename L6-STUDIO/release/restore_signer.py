"""Reconstitute the release key password only in a local private temporary directory.
Inputs: independently recovered DRIVE and LIBRARY custody ZIPs; never use the public repository for either.
Outputs: encrypted PKCS12 and ephemeral password file. No credential is printed.
"""
from pathlib import Path
import argparse,zipfile,base64,os,hmac,subprocess,hashlib
p=argparse.ArgumentParser()
p.add_argument('drive',type=Path);p.add_argument('library',type=Path);p.add_argument('out',type=Path)
a=p.parse_args()
os.umask(0o077)
a.out.mkdir(mode=0o700,parents=True,exist_ok=False)
with zipfile.ZipFile(a.drive) as x,zipfile.ZipFile(a.library) as y:
 assert set(x.namelist())=={'L6-STUDIO-RELEASE.p12','L6-STUDIO-SIGNER-A.bin'}
 assert set(y.namelist())=={'L6-STUDIO-RELEASE.p12','L6-STUDIO-SIGNER-B.bin'}
 assert x.testzip() is None and y.testzip() is None
 k=x.read('L6-STUDIO-RELEASE.p12');assert hmac.compare_digest(k,y.read('L6-STUDIO-RELEASE.p12'))
 s1=x.read('L6-STUDIO-SIGNER-A.bin');s2=y.read('L6-STUDIO-SIGNER-B.bin');assert len(s1)==len(s2)==32
 password=base64.urlsafe_b64encode(bytes(i^j for i,j in zip(s1,s2))).rstrip(b'=')+b'\n'
(a.out/'signer.p12').write_bytes(k)
(a.out/'password').write_bytes(password)
cert=subprocess.run(['keytool','-exportcert','-keystore',str(a.out/'signer.p12'),'-storepass:file',str(a.out/'password'),'-alias','l6-studio-release'],check=True,capture_output=True).stdout
assert hashlib.sha256(cert).hexdigest()==(Path(__file__).parent/'certificate.sha256').read_text().strip()
print('PASS: both independent custody copies restored, certificate matches permanent pin.')
