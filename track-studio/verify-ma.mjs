// Run only on an authorized QA host. Do not overwrite evidence/ in the checkout.
import { cpSync, mkdirSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve, delimiter } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';
import { spawnSync } from 'node:child_process';

export const stages = Object.freeze([
  ['BUILD', ['build.mjs', '--require-ma']],
  ['INGRESS', ['--test', 'tests/ingress.test.mjs']],
  ['NAVIGATION', ['tests/ma-navigation.test.mjs']],
  ['SCENARIO', ['tests/ma-scenario.test.mjs']],
  ['SHELL', ['tests/ma-shell.test.mjs']],
  ['CJ_V03_BROWSER', ['tests/browser.cjs']],
  ['MA_BROWSER', ['tests/ma-browser.cjs', '--require-ma']]
].map(([name,args])=>Object.freeze([name,Object.freeze(args)])));

export function runStages(run, report=()=>{}) {
  for (const [name,args] of stages) {
    const result=run(args);
    if (result?.status!==0 || result.error || result.signal) {
      report(name,'FAIL_OR_NOT_RUN');
      return {ok:false,stage:name};
    }
    report(name,'PASS');
  }
  return {ok:true,stage:'ALL'};
}

export function main(env=process.env) {
  if (!env.MA_PILOT_DIR) {
    console.error('BLOCKED_ACCESS_ORIGINALS: set MA_PILOT_DIR to the authorized originals');
    return 2;
  }
  const source=dirname(fileURLToPath(import.meta.url));
  const work=mkdtempSync(join(tmpdir(),'seqtik-ma-'));
  const cwd=join(work,'track-studio');
  mkdirSync(join(cwd,'evidence'),{recursive:true});
  mkdirSync(join(work,'docs','track-studio','ts02'),{recursive:true});
  console.log('Private QA workspace:',work);
  for (const item of ['build.mjs','pilot-build.mjs','ingress.mjs','package.json','package-lock.json','src','tests']) {
    cpSync(join(source,item),join(cwd,item),{recursive:true,errorOnExist:true,force:false});
  }
  cpSync(join(source,'..','docs','track-studio','ts02','reference.mjs'),join(work,'docs','track-studio','ts02','reference.mjs'),{errorOnExist:true,force:false});
  const childEnv={...env,MA_PILOT_DIR:resolve(env.MA_PILOT_DIR)};
  // Use only the already provisioned QA dependency. Never install packages here.
  try {
    const req=createRequire(import.meta.url);
    const nodeModules=dirname(dirname(req.resolve('playwright/package.json')));
    childEnv.NODE_PATH=[nodeModules,childEnv.NODE_PATH].filter(Boolean).join(delimiter);
  } catch { /* Existing NODE_PATH may still be sufficient; browser stage will fail closed. */ }
  const result=runStages(args=>spawnSync(process.execPath,args,{cwd,env:childEnv,stdio:'inherit'}),(name,status)=>console.log(name,status));
  console.log(result.ok?'EXECUTION_PASS_PENDING_INDEPENDENT_ACCEPTANCE':'EXECUTION_INCOMPLETE',result.stage);
  return result.ok?0:1;
}

if (process.argv[1] && resolve(process.argv[1])===fileURLToPath(import.meta.url)) {
  try { process.exitCode=main(); } catch(error) { console.error('EXECUTION_INCOMPLETE',error.message);process.exitCode=1; }
}
