// Run from the disposable track-studio/ after applying NOTE-ID.patch and building.
const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const { readFileSync } = require('node:fs');
const read = file => readFileSync(file, 'utf8');
const sha = (s,enc='hex') => createHash('sha256').update(s).digest(enc);
const snapshot = s => s.match(/<script id="snapshot" type="application\/json">(.*?)<\/script>/s)[1];
const base = read('evidence/track-studio.html');
const built = read('dist/track-studio.html');
const fixture = snapshot(base);
assert.equal(sha(base),'36fdc12e20da527856e2e81cd52bbbbbe01f398b652b823733b654c7f40d02a6');
assert.equal(sha(built),'646e4b00e74d929f129f5cede667845a56f1f75602066ad0514c3c7d293b4b38');
assert.equal(sha(fixture),'fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521');
assert.equal(snapshot(built),fixture);
const script = read('src/studio.js');
assert.equal(built.match(/<script type="module">(.*?)<\/script>/s)[1],script);
const policy = built.match(/<meta http-equiv="Content-Security-Policy" content="([^"]+)">/)[1];
assert.ok(policy.includes("script-src 'sha256-"+sha(script,'base64')+"'"));
assert.ok(policy.includes("connect-src 'none'"));
assert.deepEqual(Object.keys(JSON.parse(read('package-lock.json')).packages),['']);
console.log('PASS snapshot SHA256',sha(fixture));
console.log('PASS patched module, root-only lock and CSP',policy);
console.log('PASS patched build SHA256',sha(built));

// Reconcile the independent report by hashing both the JSON and its HTML envelope.
for (const [offset,tick,expected] of [
  ['audit-plus-one',0,'1535baca4a4d4bc33e5a20c568a90eb616d72ce9a3293ec320e32bec8b15d15e'],
  ['audit-5761',5760,'7a539d4c8036d4313284498cc608eaa821170e8530b95ac5dd63ae16d2d46457']
]) {
  const p = JSON.parse(fixture);
  const a = p.tracks.find(t => t.id==='midi-3').notes;
  const n = a.find(note => note.id==='n3-5760');
  a.push({...n,id:'audit-same-tick',pitch:43},{...n,id:offset,pitch:38,startTick:5761});
  a.sort((x,y) => x.startTick-y.startTick);
  p.tracks.find(t=>t.id==='midi-4').notes.find(note=>note.startTick===tick).id=n.id;
  const json = JSON.stringify(p);
  assert.equal(sha(json),expected);
  const previous = sha(base.replace(fixture,()=>json));
  if (tick===0) assert.equal(previous,'7995d631012e50690dc351f9d26a3ab5ed7f32528c17cff167f69c28e090e71f');
  console.log(offset,'JSON',sha(json),'base HTML',previous,'patched HTML',sha(built.replace(fixture,()=>json)));
}
