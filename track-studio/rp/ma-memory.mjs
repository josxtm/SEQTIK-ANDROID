// Alternate transport for the isolated verify-ma workspace only.
// Keep the original suite and assertions intact. Never serve on a socket.
import { readFileSync, writeFileSync, unlinkSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import assert from 'node:assert/strict';
const original = readFileSync('tests/ma-browser.cjs','utf8');
const patched = original.replace('url=pathToFileURL(file).href', "url='http://127.0.0.1/'")
  .replace('const errors=[],requests=[];', `const errors=[],requests=[];
 await context.route('**/*', route=>{
   const req=route.request();
   if(req.url()===url && req.isNavigationRequest() && req.frame()===page.mainFrame())
     return route.fulfill({body:html, contentType:'text/html; charset=utf-8'});
   errors.push(req.url());
   return route.abort();
 });`);
assert.ok(patched.includes('route.fulfill') && !patched.includes('url=pathToFileURL'));
const file = 'tests/ma-in-memory.cjs';
writeFileSync(file,patched,{flag:'wx'});
try {
  process.exitCode = spawnSync(process.execPath,[file,'--require-ma'],{stdio:'inherit'}).status ?? 1;
} finally {
  unlinkSync(file);
}
