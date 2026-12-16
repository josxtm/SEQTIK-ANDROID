import { createHash } from 'node:crypto';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { strict as assert } from 'node:assert';

const read = file => readFileSync(file, 'utf8');
const digest = (data, format = 'hex') => createHash('sha256').update(data).digest(format);
const source = read('../docs/track-studio/ts02/reference.mjs');
assert.equal(digest(source), 'c30f7cd702363630d6aa2c9a7b90ac447b9d35fcd17a93a4da487e03593c1055');

// #47 runs its standalone suite on import. Load only the pinned declarations
// in the build process. Neither the oracle nor its exports ship to the UI.
const declarations = source.slice(0, source.indexOf('function runTests('));
const moduleText = declarations + 'export {fixture,validate,sampleToTick};';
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
const snapshot = JSON.stringify(project);
const script = read('src/studio.js');
const html = read('src/index.html')
  .replace('SCRIPT_HASH', digest(script, 'base64'))
  .replace('/* STYLE */', () => read('src/studio.css'))
  .replace('SNAPSHOT', () => snapshot)
  .replace('CLIP_BOUNDS', () => JSON.stringify(bounds))
  .replace('/* SCRIPT */', () => script);
mkdirSync('dist', { recursive: true });
writeFileSync('dist/track-studio.html', html);
console.log('TS02 fixture SHA256', digest(snapshot));
console.log('dist/track-studio.html SHA256', digest(html));
