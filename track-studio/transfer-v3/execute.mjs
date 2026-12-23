/* Validates the exact downloaded envelope before invoking a pinned private isolated lab.
 No physical devices, no network-enabled worker, no automatic retry. */
import './overlay.mjs';
import {readFileSync,writeFileSync,mkdirSync,existsSync} from 'node:fs';
import {resolve,dirname,basename} from 'node:path';import {fileURLToPath} from 'node:url';
import {execFileSync} from 'node:child_process';
import {parse} from '../rp/json.mjs';
const {validatePlan}=await import('./generated/project.mjs');
const [input,labRoot,output]=process.argv.slice(2);
if(!input||!labRoot||!output)throw Error('usage: node execute.mjs PLAN.json private-lab-dir fresh-output-dir');
const lab=resolve(labRoot),out=resolve(output),b=readFileSync(input);if(b.length>512*1024)throw Error('SIZE');
parse(b);const x=await validatePlan(JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b)));
if(!['dxsloop','melodee','x0x'].includes(x.firmware)||x.bpm!==126||x.grid.length!==1)throw Error('LAB_PROFILE_OR_TEMPO');
if(x.firmware==='x0x'?x.grid[0].length!==1:!(x.grid[0].length>=1&&x.grid[0].length<=2))throw Error('RUNNER_TRACK_SCOPE_1_X0X_2_FL');
// Physical authority is never inferred from plan; private lab is separately provisioned.
if(existsSync(out))throw Error('OUTPUT_ALREADY_EXISTS');
mkdirSync(out,{recursive:true});const grid=resolve(out,'grid.json');writeFileSync(grid,JSON.stringify(x,null,2),{flag:'wx'});
// User prepares the validated original source and isolated worker workspace per README.
const file=resolve(out,'receipt.json');const argv=x.firmware==='x0x'?
 ['-c',"from x0x_panel import program; import sys; sys.exit(0 if program(sys.argv[1],sys.argv[2]) else 1)",grid,file]:
 ['-c',"from transfer_fl import transfer; import sys,json,pathlib; x=json.loads(pathlib.Path(sys.argv[1]).read_text()); r=transfer(x['firmware'],x['grid'][0],x['steps'],x['planSha256']); pathlib.Path(sys.argv[2]).write_text(json.dumps(r,indent=2));sys.exit(0 if r['status']=='PASS' else 1)",grid,file];
execFileSync('python3',argv,{cwd:lab,stdio:'inherit'});
const r=JSON.parse(readFileSync(file,'utf8'));if(r.status!=='PASS'||r.planSha256!==x.planSha256||r.notes!==x.noteCount)throw Error('RECEIPT');
console.log('PASS',x.firmware,x.noteCount,r.cells,r.planSha256);
