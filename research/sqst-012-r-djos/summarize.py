import json,pathlib,statistics,sys
p=pathlib.Path(sys.argv[1] if len(sys.argv)>1 else 'evidence')
work=['alu8','alu31','ram','gpio'];runs={}
for i in range(1,4):
 for v in ['stock','candidate']:
  rows=[l.split() for l in (p/f'{v}-{i}.log').read_text().splitlines()]; assert len(rows)==48 and all(len(r)==8 for r in rows)
  runs[v,i]=rows
matches=sum(x[:4]+x[5:]==y[:4]+y[5:] for i in range(1,4) for x,y in zip(runs['stock',i],runs['candidate',i]))
out={'comparisons':144,'matching':matches,'samples_per_variant_per_workload':27,'warmup_exclusion':'pass 0','workloads':{},'wall_s':{},'user_cpu_s':{},'system_cpu_s':{},'peak_rss_kib_cumulative':{}}
for w in work:
 ts={v:[int(r[4])/1e6 for i in range(1,4) for r in runs[v,i] if r[0]==w and r[2]!='0'] for v in ['stock','candidate']}
 out['workloads'][w]={v:dict(median_ms=statistics.median(t),min_ms=min(t),max_ms=max(t)) for v,t in ts.items()};out['workloads'][w]['speedup']=statistics.median(ts['stock'])/statistics.median(ts['candidate'])
for v in ['stock','candidate']:
 js=[json.loads((p/f'{v}-{i}.json').read_text()) for i in range(1,4)];assert all(j['exit']==0 for j in js)
 for out_name,jkey in [('wall_s','wall_s'),('user_cpu_s','user_s'),('system_cpu_s','sys_s'),('peak_rss_kib_cumulative','child_peak_rss_kib_cumulative')]:out[out_name][v]=[j[jkey] for j in js]
out['whole_probe_wall_speedup']=statistics.median(out['wall_s']['stock'])/statistics.median(out['wall_s']['candidate'])
print(json.dumps(out,indent=2));sys.exit(0 if matches==144 else 1)
