import {test} from 'node:test';
import assert from 'node:assert/strict';
import {runStages,stages,main} from './verify-ma.mjs';

test('all seven stages must pass in order',()=>{
  const called=[],reports=[];
  const result=runStages(args=>{called.push(args);return {status:0}},(...r)=>reports.push(r));
  assert.deepEqual(called,stages.map(x=>x[1]));
  assert.deepEqual(reports,stages.map(x=>[x[0],'PASS']));
  assert.deepEqual(result,{ok:true,stage:'ALL'});
});
for(const failure of [{status:1},{status:2},{status:null,signal:'SIGTERM'},{status:null,error:new Error('spawn')},undefined]) {
  test('build failure prevents all later stages: '+String(failure?.status),()=>{
    const called=[];
    assert.deepEqual(runStages(args=>{called.push(args);return failure}),{ok:false,stage:'BUILD'});
    assert.equal(called.length,1);
  });
}
test('later failure prevents subsequent stages',()=>{
  let calls=0;
  assert.deepEqual(runStages(()=>({status:++calls===4?1:0})),{ok:false,stage:'SCENARIO'});
  assert.equal(calls,4);
});
test('missing original directory blocks before workspace creation',()=>assert.equal(main({}),2));
