import { createHash } from 'node:crypto';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { strict as assert } from 'node:assert';
import { loadPilot } from './pilot-build.mjs';

const read = file => readFileSync(file, 'utf8');
const digest = (data, format = 'hex') => createHash('sha256').update(data).digest(format);
const source = read('../docs/track-studio/ts02/reference.mjs');
assert.equal(digest(source), 'c30f7cd702363630d6aa2c9a7b90ac447b9d35fcd17a93a4da487e03593c1055');

// #47 runs its standalone suite on import. Load only the pinned declarations
// in the build process. Neither the oracle nor its exports ship to the UI.
const declarations = source.slice(0, source.indexOf('function runTests('));
const moduleText = declarations + 'export {fixture,validate,sampleToTick,tickToSample};';
const oracle = await import('data:text/javascript;base64,' + Buffer.from(moduleText).toString('base64'));
const project = oracle.fixture();
oracle.validate(project);
const notes = project.tracks.flatMap(track => track.notes ?? []).length;
assert.deepEqual([project.durationTicks, project.tracks.length, notes], [491520, 8, 3200]);

// Convert both endpoints once for the layout, keeping the snapshot untouched.
const bounds = {};
for (const track of project.tracks) {
  for (const clip of track.clips ?? []) {
    const asset = project.assets.find(item => item.id === clip.assetId);
    const seconds = clip.sourceSampleCount / asset.sampleRate;
    const start = clip.startProjectSample;
    const end = start + Math.round(seconds * project.sampleRate);
    bounds[clip.id] = {
      start: oracle.sampleToTick(project, start),
      end: oracle.sampleToTick(project, end),
      seconds
    };
  }
}
// Protect the raw-text boundary even when a test label contains closing tags.
const embed = data => JSON.stringify(data).replaceAll('<', '\\u003c');
const snapshot = embed(project);
// TS-DJ-003 · #58 070733fc898a97bc032d83c71b1bc0ada8d38ff8.
// Preserve the ESM source intact, including exports. Keep the shell in its own scope.
const ingress = read('ingress.mjs');
assert.equal(digest(ingress),'c8e74722808f073e0ae23ea0aa1d0e2ce5b6a67901782ddcc8e48c3650f4fb36');
assert.equal(digest(read('tests/ingress-fixture.mjs')),'0538d6444b9c044d6bc1d6aa070990a34de6ecec64ef7e106cf96435bfe2a642');
const {context,receipt,bytes} = await import('./tests/ingress-fixture.mjs');
assert.equal(digest(bytes),receipt.rawSha256);
for (const k of ['id','ppqn','sampleRate','durationTicks','tempoMap']) {
  assert.deepEqual(context.project[k],project[k]);
}
assert.equal(context.project.durationSamples,oracle.tickToSample(project,project.durationTicks));
const sealed = embed({context,receipt,raw:Buffer.from(bytes).toString('base64')});
const requireMa = process.argv.includes('--require-ma');
if (requireMa && !process.env.MA_PILOT_DIR) throw new Error('BLOCKED_ACCESS_ORIGINALS: MA_PILOT_DIR required');
const pilot = await loadPilot(process.env.MA_PILOT_DIR,oracle,embed);
assert.ok(!requireMa || pilot,'BLOCKED_ACCESS_ORIGINALS: MA pilot required');
const shell = ['dom','viewport','admission','compare','studio'].map(name => read('src/'+name+'.js')).join('\n');
const script = ingress+'\n{\nconst pilot = freezeTree('+embed(pilot)+');\n'
  +'const isPilot = Boolean(pilot && location.hash === "#ma");\n'
  +'const sealed = isPilot ? pilot.sealed : freezeTree('+sealed+');\n'
  +shell+'\n}';
assert.doesNotMatch(script, /<\/script/i);
const html = read('src/index.html')
  .replace('SCRIPT_HASH', digest(script, 'base64'))
  .replace('/* STYLE */', () => read('src/studio.css'))
  .replace('SNAPSHOT', () => snapshot)
  .replace('CLIP_BOUNDS', () => embed(bounds))
  .replace('/* SCRIPT */', () => script);
mkdirSync('dist', { recursive: true });
writeFileSync('dist/track-studio.html', html);
console.log('TS02 fixture SHA256', digest(snapshot));
console.log('dist/track-studio.html SHA256', digest(html));
console.log('MA scenario',pilot?'PINNED SYNTHETIC':'BLOCKED_ACCESS_ORIGINALS');
