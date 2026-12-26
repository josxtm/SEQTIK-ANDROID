import json,os,pathlib,subprocess,sys,time,resource
if len(sys.argv)==3:
 v,i=sys.argv[1:]; p=pathlib.Path('evidence-isolated');p.mkdir(exist_ok=True)
 cpu=min(os.sched_getaffinity(0));os.sched_setaffinity(0,{cpu})
 t=time.monotonic()
 with (p/f'{v}-{i}.log').open('w') as f: r=subprocess.run([f'{v}/target/release/examples/perf012'],stdout=f,stderr=subprocess.PIPE,text=True)
 post=resource.getrusage(resource.RUSAGE_CHILDREN)
 (p/f'{v}-{i}.json').write_text(json.dumps(dict(exit=r.returncode,wall_s=time.monotonic()-t,user_s=post.ru_utime,sys_s=post.ru_stime,child_peak_rss_kib_cumulative=post.ru_maxrss,cpu=cpu,rss_scope='one child in fresh wrapper',stderr=r.stderr),indent=2));sys.exit(r.returncode)
for i in range(1,4):
 for v in (('candidate','stock') if i==2 else ('stock','candidate')):
  subprocess.run([sys.executable,__file__,v,str(i)],check=True);print(v,i,flush=True)
