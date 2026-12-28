import urllib.request,hashlib,zipfile,pathlib,os
u='https://dl.google.com/android/repository/android-ndk-r27d-linux.zip'
p=pathlib.Path('tools/ndk.zip')
urllib.request.urlretrieve(u,p)
assert hashlib.sha256(p.read_bytes()).hexdigest()=='601246087a682d1944e1e16dd85bc6e49560fe8b6d61255be2829178c8ed15d9'
with zipfile.ZipFile(p) as z:
 for info in z.infolist():
  x=info.filename
  if x.startswith('android-ndk-r27d/toolchains/llvm/prebuilt/linux-x86_64/'):
   z.extract(info,'tools')
   mode=info.external_attr>>16
   if mode&0o111 and not info.is_dir():os.chmod(pathlib.Path('tools')/x,0o755)
print('NDK pinned SHA verified; LLVM extracted')
