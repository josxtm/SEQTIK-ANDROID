import './overlay.mjs';
import {readFileSync,writeFileSync} from 'node:fs';
import {parse} from '../rp/json.mjs';
const {validatePlan}=await import('./generated/project.mjs');
const b=readFileSync(process.argv[2]);if(b.length>512*1024)throw Error('SIZE');parse(b);
const x=await validatePlan(JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b)));
writeFileSync(process.argv[3],JSON.stringify(x,null,2)+'\n',{flag:'wx'});
console.log(x.firmware,x.steps,x.noteCount,'LAB_ONLY_NO_TX');
