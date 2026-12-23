import {writeFileSync,mkdirSync} from 'node:fs';
import {importMidi} from './midi.mjs';
import {syntheticMidi} from './fixture.mjs';
import {demo,makePlan,validatePlan} from './project.mjs';
const out=process.argv[2];mkdirSync(out,{recursive:true});
writeFileSync(out+'/fixture.mid',syntheticMidi());
for(const fw of ['felucca','skiff','sloop','jiant'])for(const n of [16,32,64]){
 const p=demo(n),plan=await makePlan(p,fw,[0],fw==='jiant'?[0]:[0,1],true);
 writeFileSync(out+'/'+fw+'-'+n+'-plan.json',JSON.stringify(plan,null,2));
 writeFileSync(out+'/'+fw+'-'+n+'-grid.json',JSON.stringify(await validatePlan(plan),null,2));
}
