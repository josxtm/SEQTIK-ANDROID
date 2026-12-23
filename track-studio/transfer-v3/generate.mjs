import './overlay.mjs';
import {writeFileSync,mkdirSync} from 'node:fs';
const {demo,makePlan,validatePlan}=await import('./generated/project.mjs');
const out=process.argv[2];mkdirSync(out,{recursive:true});
for(const k of ['dxsloop','melodee','x0x'])for(const n of [16,32,64]){
 const p=demo(n),plan=await makePlan(p,k,[0],k==='x0x'?[0]:[0,1],true);
 writeFileSync(out+'/'+k+'-'+n+'-plan.json',JSON.stringify(plan,null,2));
 writeFileSync(out+'/'+k+'-'+n+'-grid.json',JSON.stringify(await validatePlan(plan),null,2));
}
