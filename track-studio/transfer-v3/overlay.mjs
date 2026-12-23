/* V0.3: extend the V0.2 authoring core without modifying its files. */
import {readFileSync,writeFileSync,mkdirSync} from 'node:fs';
import {dirname,resolve} from 'node:path';import {fileURLToPath} from 'node:url';import assert from 'node:assert/strict';
const root=dirname(fileURLToPath(import.meta.url)),out=resolve(root,'generated');mkdirSync(out,{recursive:true});
const read=n=>readFileSync(resolve(root,'../transfer-v2',n),'utf8');
function once(src,a,b){assert.equal(src.split(a).length,2,'base drift: '+a);return src.replace(a,b);}
let p=read('project.mjs');
p=once(p," jiant:Object.freeze", " dxsloop:Object.freeze({version:'4.0.2',tracks:2,sections:1,poly:3,steps:[16,32,64]}),\n melodee:Object.freeze({version:'1.6.1',tracks:2,sections:1,poly:3,steps:[16,32,64]}),\n x0x:Object.freeze({version:'1.3.1',tracks:1,sections:1,poly:1,steps:[16,32,64]}),\n jiant:Object.freeze");
p=once(p,"if(!noteCount)errors.push('SIN_NOTAS');","if(id==='x0x'){loss.velocityUnsupported=noteCount;if(result.some(s=>s.some(t=>t.some(c=>c.notes.some(n=>n<12||n>108)))))errors.push('X0X_ALTURA_12_108');warnings.push('X0X 303A: velocidad MIDI no representable, Accent y Slide no inferidos. Panel virtual y backup de lectura; no restauración.');}\n if(!noteCount)errors.push('SIN_NOTAS');");
p=once(p,"warnings.push('Solo ataques, alturas y velocidad común; gate, timbre y hardware no verificados.', 'Ejecutor nativo de laboratorio: 126 BPM; otros tempos se previsualizan, no se ejecutan.');","warnings.push(id==='x0x'?'Solo ataques y alturas; velocidad no representable, gate, timbre y hardware no verificados.':'Solo ataques, alturas y velocidad común; gate, timbre y hardware no verificados.', 'Ejecutor nativo de laboratorio: 126 BPM; otros tempos se previsualizan, no se ejecutan.');");
writeFileSync(resolve(out,'project.mjs'),p);
writeFileSync(resolve(out,'midi.mjs'),read('midi.mjs'));
writeFileSync(resolve(out,'fixture.mjs'),read('fixture.mjs'));
writeFileSync(resolve(out,'panel.js'),once(read('panel.js'),'Compositor FM1 · V0.2','Compositor FM1 · V0.3'));
writeFileSync(resolve(out,'project.test.mjs'),read('project.test.mjs'));
