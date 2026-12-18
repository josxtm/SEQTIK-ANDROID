import {schema, proposal, disclaimer, producer, digest} from './adapter.mjs';

export const scenarios = {mixed:'Sesión mixta', single:'Una observación', empty:'Sin observaciones',
  edge:'Límite y FIN', long:'8 192 observaciones'};
export const destination = {id:'TS-RP', revision:'r2', tempoRevision:'t1'};
const archive = 'a'.repeat(64), wav = 'b'.repeat(64);
export function fixture(name = 'mixed') {
  const count = {mixed:9, single:1, empty:0, edge:2, long:8192}[name];
  const mixed = name === 'mixed';
  const engine = 'sim-01';
  const candidates = Array.from({length:count}, (_,i) => {
    const quarantine = mixed && i === 8;
    const index = quarantine ? 0 : i;
    const key = archive + (quarantine ? ':quarantine:' : ':accepted:') + index;
    const start = (i % 200) / 10;
    const [onset,end] = name === 'edge' ? [[0,0.125],[19.9,20]][i] :
      mixed ? [[0.125,0.375],[0.50001,0.75001],[0.00001,0.00003],[1.99,2.01],
        [2.4,2.7],[3,3.000001],[4,4.35],[5,5.25],['invalid',null]][i] : [start,start+0.05];
    return {candidate_id:key, archive_row:index, wav_sha256:wav, archive_sha256:archive, engine,
      model_sha256:null, model_family:null, model_id:null, model_revision:null, pitch:52+(i*7)%28,
      onset,end,duration:null,raw_score:i===0 ? 0.731 : null,track_id:null,role:null,
      stage:'unknown_stock_output', quarantine,reason:quarantine ? 'Invalid onset' : null,
      relations:null,reference_scope:null,confidence:null};
  });
  const raw = {schema:proposal,status:disclaimer,source:{wav_sha256:wav,archive_sha256:archive,
    quarantine_count:Number(mixed)},candidates};
  const asset = {id:'wav-A',wavSha256:wav,pcmSha256:null,format:null,sampleRate:44100,channels:2,
    frameCount:882000,clipOrigin:0,anchor:{frame:0,sample:0,evidence:'c'.repeat(64),drift:false}};
  const project = {id:destination.id,revision:'r2',sampleRate:48000,durationSamples:960000,durationTicks:32640,ppqn:960,
    tempo:{revision:'t1', map:[{tick:0,bpm:'120'},{tick:3840,bpm:'100'}]},
    alternate:{revision:'alt',map:[{tick:0,bpm:'100'}]}};
  const context = {schema,kind:'synthetic',principal:'qa',runId:'demo-'+name,batchId:'batch-1',producerCommit:producer,
    exportSchema:proposal,archiveSha256:archive,wavSha256:wav,engine,modelSha256:null,configSha256:null,
    unit:'seconds',endSemantics:'detected_end',accepted:count-Number(mixed),quarantine:Number(mixed),
    assets:mixed ? [asset,{...asset,id:'wav-B',anchor:null}] : [asset],
    bindings:candidates.map((r,i)=>({candidateId:r.candidate_id,assetId:mixed && i===4?'wav-B':'wav-A'})),project};
  return {raw,context};
}
export function encode(value) {
  return new TextEncoder().encode(JSON.stringify(value));
}
export function packet(name, rawHash) {
  const {raw, context} = fixture(name);
  return [encode(raw),encode({...context,candidateExportSha256:rawHash})];
}
// Build/test only. The offline review receives precomputed pins.
export async function seal({raw,context}, text = JSON.stringify(raw)) {
  const bytes = new TextEncoder().encode(text);
  const rawHash = await digest(bytes);
  const manifest = encode({...context,candidateExportSha256:rawHash});
  const auth = {authorized:true, scope:'synthetic-review', principal:context.principal,
    runId:context.runId, batchId:context.batchId, projectId:context.project.id,
    revision:context.project.revision, tempoRevision:context.project.tempo.revision,
    validFrom:0, expiresAt:4102444800000, rawHash, contextHash:await digest(manifest)};
  return [bytes,manifest,auth];
}
