from pathlib import Path
import re,struct,hashlib
text=Path('out/r13-disasm.txt').read_text(errors='replace'); dex=Path('out/r13.dex').read_bytes()
factory=text.split("Class descriptor  : 'Lorg/mwave/seqtik/soundlab/Factory;'")[1].split('Class descriptor')[0]
start=int(re.search(r'^([0-9a-f]+):.*\|0000: const/16 v0, #int 3328',factory,re.M)[1],16)
rows={}
for m in re.finditer(r'fill-array-data v[12], ([0-9a-f]+).*\n.*const/(?:4|16) v[23], #int (\d+).*\n.*aput-object v[12], v0, v[23]',factory):
 at=start+2*int(m[1],16);sig,width,count=struct.unpack_from('<HHI',dex,at);assert (sig,width,count)==(0x300,4,16)
 rows[int(m[2])]=struct.unpack_from('<16i',dex,at+8)
assert len(rows)==62,len(rows)
p=Path('out/helpers');p.mkdir(exist_ok=True)
(p/'Factory.java').write_text('package org.mwave.seqtik.soundlab; final class Factory { static final int[][] values=new int[3328][];static{\n'+''.join(f'values[{i}]=new int[]{{'+','.join(map(str,row))+'};\n' for i,row in sorted(rows.items()))+'}}\n')
pc=hashlib.sha256(Path('src/Sampler.java').read_bytes()).hexdigest()
(p/'Pin.java').write_text(f'package org.mwave.seqtik.soundlab; class Pin {{static final String DSP="09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469";static final String R1="48c8bd5c934c46ae6a68fcb2909020f05d8792c03914de5b058ef29db8305f2b";static final String PCM="{pc}";}}\n')
native=text.split("Class descriptor  : 'Lorg/mwave/seqtik/nativeprobe/NativeSynth;'")[1].split('Class descriptor')[0]
s=Path('src/NativeSynth.java').read_text()
for method,typ in re.findall(r"name          : '(\w+)'\n\s+type          : '([^']+)'\n\s+access\s+: 0x0109 \(PUBLIC STATIC NATIVE\)",native):
 if re.search(r'\b'+method+r'\(',s):continue
 arg,ret=typ.split(')');args=[];arg=arg[1:]
 while arg:
  c=arg[0];arg=arg[1:];assert c in 'IZ',typ;args.append(('int' if c=='I' else 'boolean')+' a'+str(len(args)))
 rt={'I':'int','Ljava/lang/String;':'String','Z':'boolean','V':'void'}[ret]
 s=s.replace('private NativeSynth() {}','private NativeSynth() {}\n    public static native '+rt+' '+method+'('+','.join(args)+');')
(p/'NativeSynth.java').write_text(s)
print('62 exact original factory parameter rows recovered, R13 SHA pin and NativeSynth API declarations from DEX; no APK built')
