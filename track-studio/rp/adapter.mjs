import { Lexeme, check, fields, integer, parse, maxBytes } from './json.mjs';
import { grid, projectRow } from './clock.mjs';

export const schema = 'seqtik.analysis-observations/v1-draft';
export const proposal = 'FM1-CANDIDATE-EXPORT-PROPOSAL/0';
export const producer = 'd847b6ffaa1d00c8c5c41b30c3fd21a18c1c6f53';
export const exactProducer = 'd5cf7cb66f4b8f38c4ca704c723fcdf9ff820721';
export const exactProfile = 'exact-time';
export const disclaimer = 'propuesta de ingeniería; no es contrato científico aceptado ni etiqueta de verdad';
const id = s => typeof s === 'string' && /^[a-zA-Z0-9._:-]{1,160}$/.test(s);
const hash = s => typeof s === 'string' && /^[a-f0-9]{64}$/.test(s);
const label = s => typeof s === 'string' && s.trim().length > 0 && s.length <= 256;
export async function digest(bytes) {
  const result = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(result), b => b.toString(16).padStart(2,'0')).join('');
}
function freeze(value) {
  if (value && typeof value === 'object' && !Object.isFrozen(value)) {
    Object.freeze(value);
    Object.values(value).forEach(freeze);
  }
  return value;
}
function geometry(c) {
  const p = c.project;
  fields(p, 'id revision sampleRate durationSamples durationTicks ppqn tempo alternate');
  check(id(p.id) && id(p.revision) && integer(p.ppqn) === 960);
  const project = {rate:integer(p.sampleRate,8000,192000), samples:integer(p.durationSamples,1,1e10),
    ticks:integer(p.durationTicks,1,491520)};
  const clocks = [grid(project,p.tempo), grid(project,p.alternate)];
  check(clocks[0].revision !== clocks[1].revision && clocks[0].end === project.samples, 'PROJECT');
  const assets = new Map();
  check(Array.isArray(c.assets) && c.assets.length >= 1 && c.assets.length <= 8, 'ASSETS');
  let wavGeometry;
  for (const asset of c.assets) {
    fields(asset, 'id wavSha256 pcmSha256 format sampleRate channels frameCount clipOrigin anchor');
    check(id(asset.id) && !assets.has(asset.id) && asset.wavSha256 === c.wavSha256);
    check((asset.pcmSha256 === null && asset.format === null) || (hash(asset.pcmSha256) && label(asset.format)));
    const rate = integer(asset.sampleRate,8000,192000);
    const frames = integer(asset.frameCount,10*rate,30*rate);
    const signature = [rate,frames,integer(asset.channels,1,32),asset.pcmSha256,asset.format];
    if (wavGeometry) check(signature.every((v,i)=>v===wavGeometry[i]), 'WAV_GEOMETRY');
    wavGeometry = signature;
    // This profile supports WAV-local seconds only. Never infer a clip offset.
    check(integer(asset.clipOrigin) === 0, 'ORIGIN');
    const a = asset.anchor;
    let anchor = null;
    if (a !== null) {
      fields(a, 'frame sample evidence drift');
      check([true,false,null].includes(a.drift) && (a.evidence === null || hash(a.evidence)));
      anchor = {frame:integer(a.frame,0,frames), sample:integer(a.sample,0,project.samples),
        proved:a.drift === false && a.evidence !== null};
    }
    assets.set(asset.id, {rate, frames, anchor});
  }
  return {project, clocks, assets};
}
function validate(raw, c, auth, rawHash) {
  fields(c, 'schema kind principal runId batchId producerCommit exportSchema candidateExportSha256 archiveSha256 wavSha256 engine modelSha256 configSha256 unit endSemantics accepted quarantine assets bindings project');
  check(c.schema === schema && c.kind === 'synthetic' && (c.producerCommit === producer || c.producerCommit === exactProducer) && c.exportSchema === proposal);
  if (c.producerCommit === exactProducer) {
    check(auth.producerCommit === exactProducer && auth.emissionProfile === exactProfile && auth.exportSchema === proposal, 'PROFILE');
  } else {
    check(auth.producerCommit === undefined || auth.producerCommit === producer, 'PROFILE');
    check(auth.emissionProfile === undefined, 'PROFILE');
    check(auth.exportSchema === undefined || auth.exportSchema === proposal, 'PROFILE');
  }
  check(id(c.batchId) && c.batchId === auth.batchId && id(c.runId) && id(c.principal) && c.runId === auth.runId && c.principal === auth.principal);
  check(hash(c.archiveSha256) && hash(c.wavSha256) && c.candidateExportSha256 === rawHash);
  check(id(c.engine) && (c.modelSha256 === null || hash(c.modelSha256)) &&
    (c.configSha256 === null || hash(c.configSha256)));
  check(c.unit === 'seconds' && c.endSemantics === 'detected_end');
  fields(raw, 'schema status source candidates');
  fields(raw.source, 'wav_sha256 archive_sha256 quarantine_count');
  check(raw.schema === proposal && raw.status === disclaimer && raw.source.wav_sha256 === c.wavSha256 &&
    raw.source.archive_sha256 === c.archiveSha256, 'SOURCE');
  const {project, clocks, assets} = geometry(c);
  const accepted = integer(c.accepted), quarantine = integer(c.quarantine);
  check(integer(raw.source.quarantine_count) === quarantine && Array.isArray(raw.candidates) &&
    raw.candidates.length === accepted + quarantine && Array.isArray(c.bindings) &&
    c.bindings.length === raw.candidates.length, 'COUNTS');
  const bindings = new Map();
  for (const b of c.bindings) {
    fields(b, 'candidateId assetId');
    check(id(b.candidateId) && !bindings.has(b.candidateId) && assets.has(b.assetId), 'BINDING');
    bindings.set(b.candidateId,b.assetId);
  }
  let admitted = 0;
  const rows = raw.candidates.map(source => {
    fields(source, 'candidate_id archive_row wav_sha256 archive_sha256 engine model_sha256 model_family model_id model_revision pitch onset end duration raw_score track_id role stage quarantine reason relations reference_scope confidence');
    const {candidate_id:key,quarantine:q} = source;
    const index = integer(source.archive_row,0,raw.candidates.length - 1);
    check(typeof q === 'boolean' && key === c.archiveSha256 + (q ? ':quarantine:' : ':accepted:') + index &&
      source.archive_sha256 === c.archiveSha256 && source.wav_sha256 === c.wavSha256 &&
      source.engine === c.engine && source.model_sha256 === c.modelSha256 && bindings.has(key), 'IDENTITY');
    check(source.stage === 'unknown_stock_output' && source.relations === null &&
      source.reference_scope === null && source.confidence === null);
    const assetId = bindings.get(key);
    bindings.delete(key);
    const base = {key, assetId, source, velocity:null, exportable:false};
    if (q) {
      check(label(source.reason), 'REASON');
      return {...base, status:'QUARANTINE'};
    }
    check(index < accepted && source.reason === null);
    admitted++;
    if (c.producerCommit === exactProducer) check(source.duration instanceof Lexeme, 'DURATION');
    integer(source.pitch,0,127);
    for (const item of [source.model_family,source.model_id,source.model_revision,source.role,source.track_id])
      check(item === null || label(item));
    check(source.raw_score === null || source.raw_score instanceof Lexeme);
    return {...base, ...projectRow(source,assets.get(assetId),project,clocks)};
  });
  check(admitted === accepted && rows.length - admitted === quarantine, 'COUNTS');
  return rows;
}

// The caller supplies independent trusted pins, never taken from the payload.
// One slot per scenario. Every switch and every newer attempt invalidates prior work.
export function review(destination) {
  let epoch = 0, state = null, target = structuredClone(destination);
  function reset(next) {
    epoch++;
    target = structuredClone(next);
    state = null;
  }
  async function admit(bytes, contextBytes, receipt) {
    const ticket = ++epoch;
    const result = (status,code=status) => ticket === epoch ? {status,state,code} : {status:'STALE',state:null,code:'STALE'};
    try {
      check(bytes instanceof Uint8Array && contextBytes instanceof Uint8Array &&
        bytes.length + contextBytes.length <= maxBytes, 'SIZE');
      check(bytes.buffer instanceof ArrayBuffer && contextBytes.buffer instanceof ArrayBuffer, 'BUFFER');
      const raw = new Uint8Array(bytes), context = new Uint8Array(contextBytes);
      const {scope,authorized,principal,runId,batchId,projectId,revision,tempoRevision,
        rawHash:expectedRaw,contextHash:expectedContext,validFrom,expiresAt,
        producerCommit,emissionProfile,exportSchema} = receipt;
      const auth = {principal,runId,batchId,producerCommit,emissionProfile,exportSchema};
      const current = () => Date.now() >= validFrom && Date.now() < expiresAt;
      check(scope === 'synthetic-review' && authorized === true && Number.isSafeInteger(validFrom) &&
        Number.isSafeInteger(expiresAt) && current(), 'AUTHORIZATION');
      const [rawHash, contextHash] = await Promise.all([digest(raw),digest(context)]);
      if (ticket !== epoch) return result('STALE');
      check(rawHash === expectedRaw && contextHash === expectedContext, 'DIGEST');
      const c = parse(context);
      const rows = validate(parse(raw),c,auth,rawHash);
      const p = c.project;
      check(p.id === projectId && p.revision === revision && p.tempo.revision === tempoRevision && current(), 'RECEIPT');
      if (p.id !== target.id || p.revision !== target.revision || p.tempo.revision !== target.tempoRevision)
        return result('CONFLICT','DESTINATION_REVISION');
      if (state) return result(state.rawHash === rawHash && state.contextHash === contextHash ? 'DUPLICATE' : 'CONFLICT');
      const next = freeze({context:c, rawHash, contextHash, rows});
      check(current(), 'AUTHORIZATION');
      if (ticket !== epoch) return result('STALE');
      state = next;
      return result('ADMITTED');
    } catch (error) {
      const code = /^[A-Z_]{1,32}$/.test(error?.message) ? error.message : 'INVALID_INPUT';
      return result('REJECTED',code);
    }
  }
  return {admit, reset, invalidate(){epoch++;}, get state() { return state; }};
}
