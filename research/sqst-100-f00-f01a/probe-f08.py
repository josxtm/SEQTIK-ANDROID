"""Only new diagnostic edges on the hash-pinned handoff; no audio or product modifications.
Usage: python probe-f08.py path/to/extracted-handoff"""
import hashlib,sys,importlib.util,pathlib
p=pathlib.Path(sys.argv[1])/'control.py'
digest=hashlib.sha256(p.read_bytes()).hexdigest()
if digest!='79486359b8836f54c2a0521151b4759156fb9f2ccc2289fdd5e06bae7849ef42': raise SystemExit('Pin mismatch')
print('control.py',digest)
spec=importlib.util.spec_from_file_location('handoff_control',p)
m=importlib.util.module_from_spec(spec);sys.modules[spec.name]=m;spec.loader.exec_module(m)
# The real source uses one opaque owner per note; test a chord token collision.
l=m.Ledger();l.on('touch',1,60,90)
try:l.on('touch',1,64,90)
except ValueError: print('GAP one touch token cannot directly own two pitches; expand to one immutable ID per note')
else:raise AssertionError('unexpected behavior')
# Per-note event identity and arbitrary ordering; new multi-source chord case.
l=m.Ledger()
assert l.on(('touch',1,60),1,60,80)==[(1,60,80)]
assert l.on(('touch',1,64),1,64,80)==[(1,64,80)]
assert l.on(('sequence',1,64),1,64,90)==[]
assert l.off(('touch',1,60))==[(1,60,0)]
assert l.off(('touch',1,64))==[]
assert l.off(('sequence',1,64))==[(1,64,0)]
assert l.panic()==[]
print('PASS_REFERENCE per-note composite identities preserve held pitch')
# Clock loss during running differs from stop: original timeout no-op.
c=m.Clock();c.midi(0xfa);c.midi(0xf8);c.timeout();assert c.running and c.tick==40
c.midi(0xf8);assert c.tick==80
print('GAP running timeout remains armed; loss policy/explicit re-admission needed')
# Capacity not enforced by original Ledger.
l=m.Ledger()
for j in range(129): l.on(('seq',j),1,60,64)
assert len(l.owners)==129 and len(l.refs)==1
print('GAP no admission capacity in Ledger; reference count does not bound owners')
# Stale epoch filtering provided by contract but not Ledger alone.
a=m.Admission(4,2);assert a.offer(4,128)=='QUEUED' and a.offer(3,128)=='STALE'
assert a.offer(4,256)=='QUEUED' and a.offer(4,384)=='FULL' and a.offer(4,512)=='FULL'
print('PASS_REFERENCE stale generation and latched overflow admission (not a queue implementation)')
print('5/5 diagnostic expectations; 2 reference controls, 3 integration gaps')
