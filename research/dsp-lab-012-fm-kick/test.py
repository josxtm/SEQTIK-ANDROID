import ctypes as C,sys
lib=C.CDLL(sys.argv[1])
calls=0
def c(name,a,b=0):
    global calls
    f=getattr(lib,name);f.argtypes=[C.c_int,C.c_int];f.restype=C.c_int;calls+=1
    return f(a,b)
assert c('hit',0,128)==-1
assert c('initialize',2)==-1
assert c('initialize',0)==48
assert c('initialize',1)==48
baseline=c('digest',1)
for i in range(48):
    lo,hi=c('minimum',i),c('maximum',i)
    for v in range(lo,hi+1):
        assert c('assign',i,v)==v
        assert c('inspect',0,i)==v
    assert c('assign',i,lo-1)==-1
    assert c('assign',i,hi+1)==-1
    assert c('digest',1)==baseline
assert c('initialize',0)==48
for model in range(7):
    assert c('assign',0,model)==model
    for note in (0,36,60,127):
        for vel in (1,64,127):
            for flags in range(8):
                assert c('hit',0,note|(vel<<7)|(flags<<14))==1
                assert c('active',0)==1
                assert c('active',1)==0
                assert c('digest',1)==baseline
                assert c('panic',0)==0
                assert c('active',0)==0
    assert c('hit',0,36)==-1
    assert c('hit',0,1<<17)==-1
assert c('initialize',0)==48
assert c('digest',0)==baseline
print(f'PASS {calls} calls; no render')
