import {readFileSync, writeFileSync, mkdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {scenarios, fixture, seal} from './fixtures.mjs';

const pins = {};
for (const name of Object.keys(scenarios)) pins[name] = (await seal(fixture(name)))[2];
const read = name => readFileSync(new URL(name,import.meta.url),'utf8').replaceAll('\r\n','\n');
const code = ['json','clock','adapter','fixtures','ui'].map(name =>
  read(name+'.mjs').replace(/^import .*;$/gm,'').replace(/^export /gm,'')).join('\n');
const script = "'use strict';\nconst pins = "+JSON.stringify(pins)+';\n'+code;
const css = read('style.css');
const sha = (s,fmt='base64') => createHash('sha256').update(s).digest(fmt);
const html = read('index.html').replace('@JS@',sha(script)).replace('@CSS@',sha(css))
  .replace('@STYLE@',()=>css).replace('@SCRIPT@',()=>script);
mkdirSync('dist',{recursive:true});
writeFileSync('dist/observations.html',html);
console.log('observations.html', Buffer.byteLength(html), sha(html,'hex'));
