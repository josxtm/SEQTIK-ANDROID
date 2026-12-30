import fs from 'node:fs';
import assert from 'node:assert/strict';
const mod=await WebAssembly.compile(fs.readFileSync('B01.wasm'));
assert.equal(WebAssembly.Module.imports(mod).length,0);
const instance=await WebAssembly.instantiate(mod,{}),e=instance.exports;
const names=['assign','digest','initialize','inspect','maximum','memory','minimum'];
assert.deepEqual(Object.keys(e).sort(),names);
assert.equal(e.memory.buffer.byteLength,1048576);
assert.throws(()=>e.memory.grow(1),RangeError);
let n=0;
for(const [f,a,b,v] of JSON.parse(fs.readFileSync('vectors.json','utf8'))){assert.equal(e[f](a,b),v,`${f}(${a},${b}) call ${n}`);n++;}
console.log(`PASS ${n} direct C vs WASM control calls; 0 imports; fixed 1 MiB; no render`);
