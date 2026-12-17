// Build only: optional, exact producer originals. No runtime file picker.
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { createHash } from 'node:crypto';
import { strict as assert } from 'node:assert';
import { ingestSyntheticBatch, parseStrictSyntheticJson } from './ingress.mjs';
export const MA_PINS = Object.freeze({
  'batch.json':'be7589469837b87f15b81f3ab447107c0e7f7d42ce79c84e571f18eb1e074b2b',
  'context.json':'922f368d86b297e971c9d12751b02f0f3bbd2140e122835d0036661cf46c2bb5',
  'receipt.json':'5304fb057f79f7acbd91b8330038a63bf29a142fc423c1209fa389d888fdb369'
});
export function checkPilotBytes(raw, file) {
  assert.ok(Object.hasOwn(MA_PINS,file),'unknown MA artifact');
  assert.equal(createHash('sha256').update(raw).digest('hex'),MA_PINS[file],'MA producer digest: '+file);
}
export function pilotProject() {
  // Channel 1 is required by the synthetic oracle schema. Not producer metadata.
  return {schema:'seqtik.track-studio',schemaVersion:1,id:'ma-pilot-project',ppqn:960,
    durationTicks:7680,sampleRate:48000,tempoMap:[{tick:0,bpm:'120'}],
    meterMap:[{tick:0,numerator:4,denominator:4}],
    tracks:[{id:'midi-3',kind:'midi',name:'OBSERVACIONES · MA',channel:1,notes:[]}],
    assets:[],analysis:{origin:'synthetic',revision:'r1'}};
}
export async function loadPilot(directory, oracle, embed) {
  if (!directory) return null;
  const originals = Object.fromEntries(Object.keys(MA_PINS).map(file=>{
    const raw=readFileSync(join(directory,file));
    checkPilotBytes(raw,file);
    return [file,raw];
  }));
  const parse=raw=>JSON.parse(JSON.stringify(parseStrictSyntheticJson(raw)));
  const bytes=originals['batch.json'],context=parse(originals['context.json']),receipt=parse(originals['receipt.json']);
  const project=pilotProject();
  oracle.validate(project);
  for(const key of ['id','ppqn','sampleRate','durationTicks','tempoMap']) assert.deepEqual(context.project[key],project[key]);
  assert.equal(context.project.revision,'r1');
  assert.equal(context.project.durationSamples,oracle.tickToSample(project,project.durationTicks));
  assert.deepEqual(context.project.trackIds,['midi-3']);
  assert.equal(receipt.rawSha256,MA_PINS['batch.json']);
  const result=await ingestSyntheticBatch(bytes,receipt,context);
  assert.equal(result.status,'ADMITTED');
  const rows=result.state.batches[0].rows;
  assert.deepEqual(rows.map(r=>r.source.id),['ma-a-0','ma-a-1','ma-a-2']);
  assert.ok(rows.every(r=>r.source.velocity===null&&r.source.confidence===null&&r.source.selectionState==='BLOCKED_FOR_SELECTION'));
  assert.deepEqual(rows.map(r=>[r.projection.startProjectSample,r.projection.endProjectSample]),[[6001,18001],[24000,36000],[0,1]]);
  assert.deepEqual(rows.map(r=>r.tickView.note?[r.tickView.note.startTick,r.tickView.note.startTick+r.tickView.note.durationTicks]:null),[[240,720],[960,1440],null]);
  return {snapshot:embed(project),bounds:{},sealed:{context,receipt,raw:bytes.toString('base64')},
    originals:{context:originals['context.json'].toString('base64'),receipt:originals['receipt.json'].toString('base64')}};
}
