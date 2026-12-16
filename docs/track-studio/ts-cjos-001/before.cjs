// TS-CJOS-001. Observe only the three defects in the published #52 document.
const { readFileSync } = require('node:fs');
const { createHash } = require('node:crypto');
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const hash = data => createHash('sha256').update(data).digest('hex');
const html = readFileSync(process.argv[2], 'utf8');
assert.equal(hash(html), '36fdc12e20da527856e2e81cd52bbbbbe01f398b652b823733b654c7f40d02a6');
const raw = html.match(/<script id="snapshot" type="application\/json">(.*?)<\/script>/s)[1];
const project = JSON.parse(raw);
const notes = id => project.tracks.find(track => track.id === id).notes;
const bass = notes('midi-3');
const i = bass.findIndex(n => n.startTick === 5760);
bass.splice(i+1, 0, {...bass[i], id:'audit-same-tick', pitch:43},
  {...bass[i], id:'audit-5761', pitch:38, startTick:5761});
notes('midi-4').find(n => n.startTick === 5760).id = 'n3-5760';
const copy = JSON.stringify(project);
const url = 'http://127.0.0.1/';
async function observe(browser,width,height) {
  const context = await browser.newContext({viewport:{width,height}, hasTouch:true,
    offline:true, serviceWorkers:'block'});
  const page = await context.newPage();
  const requests = [], errors = [];
  page.setDefaultTimeout(5000);
  page.on('request', r => requests.push(r.url()));
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', m => errors.push(m.text()));
  await context.route('**/*', route => {
    const r = route.request();
    if (r.url() === url && r.isNavigationRequest() && r.frame() === page.mainFrame())
      return route.fulfill({body:html.replace(raw, () => copy),contentType:'text/html; charset=utf-8'});
    return route.abort();
  });
  await page.goto(url);
  const duplicate = await page.locator('[id="n3-5760"]').evaluateAll(list => list.map(b => b.dataset.track));
  console.log(width+'x'+height, 'Arrange', JSON.stringify({id:'n3-5760',tracks:duplicate}));
  assert.deepEqual(duplicate,['midi-3','midi-4']);
  await page.click('#Piano');
  for (const [id,tick] of [['audit-5761',5761],['audit-same-tick',5760]]) {
    const button = page.locator('.note[title^="'+id+' ·"]');
    await button.tap();
    const actual = {target:id,tick:await page.inputValue('#tick'),context:await page.innerText('#context')};
    console.log(width+'x'+height, 'Piano', JSON.stringify(actual));
    assert.equal(actual.tick,String(tick));
    assert.match(actual.context,/^n3-5760 · tick 5760 · altura 36 /);
  }
  assert.deepEqual(requests,[url]);
  assert.deepEqual(errors,[]);
  console.log(width+'x'+height,'#52 FAIL identity × 2, FAIL DOM uniqueness × 1. Reproduced. Extra requests: 0.');
  await context.close();
}
(async () => {
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM || '/usr/bin/chromium'});
  try {
    console.log('Chromium',browser.version(),'Playwright',require('playwright/package.json').version);
    console.log('Base HTML SHA256',hash(html));
    console.log('Test-only copy SHA256',hash(copy));
    for (const size of [[1440,900],[1024,768]]) await observe(browser,...size);
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
