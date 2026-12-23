import '../transfer-v3/overlay.mjs';
import {writeFileSync,mkdirSync} from 'node:fs';
const {demo,edit,makePlan,validatePlan}=await import('../transfer-v3/generated/project.mjs');
const out=process.argv[2];mkdirSync(out,{recursive:true});
let j=0;
for(const k of ['felucca','skiff','sloop','jiant','dxsloop','melodee','x0x']){
 const p=edit(demo(16),0,0,0,[57+j++],95);const plan=await makePlan(p,k,[0],['jiant','x0x'].includes(k)?[0]:[0,1],true);
 writeFileSync(out+'/'+k+'-plan.json',JSON.stringify(plan,null,2));
 writeFileSync(out+'/'+k+'-grid.json',JSON.stringify(await validatePlan(plan),null,2));
}
