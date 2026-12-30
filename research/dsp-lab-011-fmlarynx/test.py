import ctypes as C,sys
lib=C.CDLL(sys.argv[1])
n=0
def c(name,a,b=0):
    global n
    f=getattr(lib,name);f.argtypes=[C.c_int,C.c_int];f.restype=C.c_int;n+=1
    return f(a,b)
assert c('inspect',0,0)==-1
assert c('initialize',1)==-1
assert c('initialize',0)==18
defaults=[500,500,1000,80,0,1000,0,0,0,0,500,0,1000,1000,0,2,400,0]
assert [c('inspect',0,i) for i in range(18)]==defaults
h=c('digest',0)
for i in range(18):
    lo,hi=c('minimum',i),c('maximum',i)
    for v in range(lo,hi+1):
        assert c('assign',i,v)==v
        assert c('inspect',0,i)==v
    assert c('assign',i,lo-1)==-1
    assert c('assign',i,hi+1)==-1
assert c('assign',18,0)==-1
assert c('assign',65536,0)==-1
assert c('initialize',0)==18
assert c('digest',0)==h
print(f'PASS {n} parameter calls, single instance, no render')
