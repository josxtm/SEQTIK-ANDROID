"""Small USB virtual harness using previously audited offline SHOT isolation.
Only run reviewed exact-version synthetic plans; never opens physical ports."""
import os,sys,pathlib,subprocess,hashlib,time,re,json
R=pathlib.Path(__file__).resolve().parent
sys.path.insert(0,str(R.parent/'jiant/runtime'))
import isolation as iso
PINS={'dxsloop':'286ef5db0b3c683b6a4994cce921d467a338b904b82fe34a94a200eadf48fc16','melodee':'8555dc54670a9e39b352e228cf5fb5ecc877fc2b702f19631f155dd85e58ba66','x0x':'bf42d520804739ce298ebbfdb13176731851b85f95c4c451ce646bc31f91d07b'}
ENGINE='83ce9f97758d795c629aceef2340d4816d60c78accb6bc212fc8ba86c6fa308a'
def sha(p):return hashlib.sha256(pathlib.Path(p).read_bytes()).hexdigest()
def need(x,msg):
 if not x:raise RuntimeError(msg)
def fl(c,*a):return bytes([0xf0,0x7d,0x46,0x4c,c,*a,0xf7])
def run(k,role,events,keys='',seed=None):
 fw=R/'originals'/f'{k}.fwsc';need(sha(fw)==PINS[k] and sha(iso.engine)==ENGINE,'ORIGINAL_SHA')
 # isolated mounts from existing audited implementation
 d=R/'runs'/k/role;d.mkdir(parents=True,exist_ok=False)
 (d/'events.txt').write_text(keys);(d/'usb.txt').write_text(';'.join(f'{t}:{b.hex()}' for t,b in events))
 (d/'planned.json').write_text(json.dumps([[t,b.hex()] for t,b in events],indent=2))
 if seed:
  import shutil;shutil.copyfile(seed,d/'flash.bin')
 pre="""import socket,os,errno,pathlib
for f in [socket.AF_INET,socket.AF_INET6,socket.AF_UNIX,socket.AF_NETLINK,socket.AF_PACKET]:
 try: socket.socket(f)
 except OSError as e: assert e.errno==errno.EPERM
 else: raise RuntimeError('socket exposed')
assert not pathlib.Path('/dev/snd').exists() and not pathlib.Path('/dev/bus/usb').exists()
try: os.open('/input.fwsc',os.O_WRONLY)
except OSError as e: assert e.errno in (errno.EROFS,errno.EACCES)
else: raise RuntimeError('original mutable')
assert int(next(x.split()[1] for x in pathlib.Path('/proc/self/status').read_text().splitlines() if x.startswith('CapEff:')),16)==0
assert all(not os.readlink('/proc/self/fd/'+str(i)).startswith('socket:') for i in [0,1,2])
print('PASS: no sockets or physical devices, RO firmware, zero capabilities')"""
 def cmd(extra,f):
  c=iso.command(d,f.fileno(),extra);c[c.index(str(iso.fw))]=str(fw);return c
 with iso.filterpath.open('rb') as filt:
  p=subprocess.run(cmd(['/usr/bin/python3','-c',pre],filt),pass_fds=(filt.fileno(),),stdin=subprocess.DEVNULL,capture_output=True,text=True)
 (d/'preflight.log').write_text(p.stdout+p.stderr);need(p.returncode==0,'ISOLATION')
 with iso.filterpath.open('rb') as filt,(d/'run.log').open('wb') as log:
  c=cmd(['/engine','--midi','none','--fwsc','/input.fwsc','--flash','/work/flash.bin','--shot',str(max(t for t,b in events)+1000),'--usb','--lcd-only'],filt)
  i=c.index('--seccomp');c[i:i]=['--setenv','FM1_USB_SEND','@/work/usb.txt','--setenv','FM1_USB_TRACE','1']
  st=time.monotonic();p=subprocess.run(c,stdin=subprocess.DEVNULL,stdout=log,stderr=subprocess.STDOUT,pass_fds=(filt.fileno(),));sec=time.monotonic()-st
 wire=[(int(m[1]),m[2],bytes.fromhex(m[3])) for m in re.finditer(r'\[\s*(\d+) ms\] usb (out|in):\s+((?:[0-9a-f]{2} ?)+)',(d/'run.log').read_text(errors='replace'))]
 wire=[(t,direction,b) for t,direction,b in wire if b.startswith(b'\xf0') and b.endswith(b'\xf7')]
 result={'firmware':k,'firmware_sha256':sha(fw),'engine_sha256':sha(iso.engine),'exit':p.returncode,'seconds':round(sec,3),'wire':[[t,d,b.hex()] for t,d,b in wire]}
 (d/'receipt.json').write_text(json.dumps(result,indent=2));print(k,role,p.returncode,sec,len(wire),flush=True)
 return d,result,wire
