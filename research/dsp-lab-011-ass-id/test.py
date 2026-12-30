import ctypes as C,sys
lib=C.CDLL(sys.argv[1])
calls=0
def call(name,a,b=0):
    global calls
    f=getattr(lib,name);f.argtypes=[C.c_int,C.c_int];f.restype=C.c_int
    calls+=1
    return f(a,b)
assert call('inspect',0,0)==-1
assert call('assign',0,1)==-1
assert call('initialize',2)==-1
assert call('initialize',0)==26
assert call('initialize',1)==26
defaults=[800,500,500]*8+[0,1000]
for s in range(2):
    assert [call('inspect',s,i) for i in range(26)]==defaults
baseline=call('digest',1)
for i in range(26):
    lo,hi=call('minimum',i),call('maximum',i)
    assert lo==0 and hi==(2 if i==24 else 1000)
    for v in range(lo,hi+1):
        assert call('assign',i,v)==v
        assert call('inspect',0,i)==v
    assert call('assign',i,-1)==-1
    assert call('assign',i,hi+1)==-1
    assert call('digest',1)==baseline
assert call('assign',26,0)==-1
assert call('assign',-1,0)==-1
assert call('assign',2<<16,0)==-1
assert call('initialize',0)==26
assert [call('inspect',0,i) for i in range(26)]==defaults
assert call('digest',0)==baseline
assert call('assign',(1<<16)|25,0)==0
assert call('inspect',0,25)==1000
assert call('initialize',1)==26
assert call('digest',1)==baseline
print(f'PASS {calls} control calls, no render')
