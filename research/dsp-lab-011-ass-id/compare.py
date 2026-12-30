import ctypes as C,sys,json,runpy
# Execute the published suite against host and record each successful call.
orig=C.CDLL
rows=[]
class Wrapper:
    def __init__(self,path):self.lib=orig(path)
    def __getattr__(self,name):
        f=getattr(self.lib,name); f.argtypes=[C.c_int,C.c_int]; f.restype=C.c_int
        def wrapper(a,b):
            v=f(a,b);rows.append([name,a,b,v]);return v
        return wrapper
C.CDLL=Wrapper
sys.argv=['test.py',sys.argv[1]]
runpy.run_path('test.py',run_name='__main__')
with open('vectors.json','w') as f:json.dump(rows,f,separators=(',',':'))
