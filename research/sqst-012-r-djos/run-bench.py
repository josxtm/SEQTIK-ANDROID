import subprocess,time,resource,json,pathlib,statistics,random
p=pathlib.Path('evidence');p.mkdir(exist_ok=True)
for i in range(1,4):
 for v in (('candidate','stock') if i==2 else ('stock','candidate')):
  t=time.monotonic(); pre=resource.getrusage(resource.RUSAGE_CHILDREN)
  with (p/f'{v}-{i}.log').open('w') as f: r=subprocess.run([f'{v}/target/release/examples/perf012'],stdout=f,stderr=subprocess.PIPE,text=True)
  post=resource.getrusage(resource.RUSAGE_CHILDREN)
  (p/f'{v}-{i}.json').write_text(json.dumps(dict(exit=r.returncode,wall_s=time.monotonic()-t,user_s=post.ru_utime-pre.ru_utime,sys_s=post.ru_stime-pre.ru_stime,child_peak_rss_kib_cumulative=post.ru_maxrss,stderr=r.stderr),indent=2))
  print(v,i,r.returncode,flush=True);r.check_returncode()
