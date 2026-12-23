import {readFileSync,writeFileSync} from 'node:fs';
import {parse} from '../rp/json.mjs';
import {validatePlan} from './project.mjs';
const b=readFileSync(process.argv[2]);if(b.length>512*1024)throw Error('SIZE');parse(b);
const grid=await validatePlan(JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b)));
writeFileSync(process.argv[3],JSON.stringify(grid,null,2)+'\n',{flag:'wx'});
console.log(grid.firmware,grid.steps,grid.noteCount,'LAB_ONLY_NO_TX');
