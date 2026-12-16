const assert = require('node:assert/strict');

module.exports = async function v03({page, fixture, load, checkProject, digest, width, log, layout, setTick}) {
  const tap = selector => page.locator(selector).tap();
  const press = key => page.keyboard.press(key);
  const text = selector => page.locator(selector).innerText();
  const shot = name => page.screenshot({path:'evidence/'+width+'-'+name+'.png'});
  const edge = JSON.parse(fixture);
  const track = edge.tracks[3];
  track.notes = [
    {id:'floor',pitch:0,startTick:0,durationTicks:3840,velocity:75},
    {id:'bridge',pitch:125,startTick:3500,durationTicks:4200,velocity:85},
    {id:'ceiling',pitch:127,startTick:5760,durationTicks:480,velocity:95},
    {id:'right',pitch:124,startTick:7680,durationTicks:120,velocity:65}
  ];
  edge.tracks[5].notes = [];
  const edgeHash = digest(JSON.stringify(edge));
  await load(edge);
  const extremes = await page.locator('.note[data-track="midi-3"]').evaluateAll(nodes => nodes.map(n => {
    const lane = n.parentElement.getBoundingClientRect(), box = n.getBoundingClientRect();
    return box.top>=lane.top && box.bottom<=lane.bottom && box.height>0;
  }));
  assert.deepEqual(extremes,[true,true,true,true]);
  await tap('[data-note-id="ceiling"]');
  await tap('#Piano');
  assert.equal(await text('#range'),'120 – 127');
  assert.match(await text('#hiddenNotes'),/↓ 1/);
  assert.match(await text('#context'),/altura 127/);
  await shot('127');
  const visited = await page.evaluate(() => {
    const pitches = new Set();
    for (let top=7; top<=127; top++) {
      const slider = document.getElementById('pitch');
      slider.value = top;
      slider.dispatchEvent(new Event('change',{bubbles:true}));
      for (const key of document.querySelectorAll('.key')) pitches.add(Number(key.textContent.split(' · ')[1]));
    }
    return [...pitches].sort((a,b)=>a-b);
  });
  assert.deepEqual(visited,Array.from({length:128}, (_,i)=>i));
  await tap('#pitchDown');
  await page.focus('#pitch');
  await press('Home');
  assert.equal(await text('#range'),'0 – 7');
  assert.match(await text('#hiddenNotes'),/↑ 3/);
  assert.equal(await page.locator('[data-note-id="floor"]').count(),1);
  await page.selectOption('#rows','24');
  assert.equal(await text('#range'),'0 – 23');
  await tap('#reveal');
  assert.equal(await text('#range'),'104 – 127');
  assert.equal(await page.getAttribute('.note[aria-current=true]','data-note-id'),'ceiling');
  assert.equal(await page.inputValue('#tick'),'5760');
  await page.selectOption('#track','midi-5');
  assert.equal(await page.locator('.key').count(),8);
  assert.equal(await page.locator('.note').count(),0);
  assert.equal(await text('#hiddenNotes'),'Pista MIDI vacía');
  await layout();
  await shot('empty');
  await page.selectOption('#track','midi-3');
  await checkProject(edgeHash);
  log('V03-01 PASS · 128/128 pitches, pan, 8/24 rows, hidden counts, reveal and empty MIDI');

  await tap('#in');
  await tap('#in');
  assert.equal(await text('#ruler'),'002');
  for (const view of ['Piano','Arrange','Comparar']) {
    await tap('#'+view);
    const bridge = page.locator('[data-note-id="bridge"]');
    assert.equal(await bridge.count(),1);
    assert.deepEqual(await bridge.evaluate(n => [n.style.left,n.style.width,n.dataset.left,n.dataset.right]),
      ['0%','100%','true','true']);
    assert.match(await bridge.getAttribute('title'),/tick 3500 .*4200 ticks/);
    assert.equal(await page.locator('[data-note-id="floor"],[data-note-id="right"]').count(),0);
    assert.equal(await page.inputValue('#tick'),'5760');
  }
  await tap('#next');
  assert.equal(await page.locator('[data-note-id="right"]').count(),1);
  assert.equal(await page.getAttribute('[data-note-id="bridge"]','data-right'),'false');
  await setTick(491520);
  assert.equal(await text('#position'),'FIN');
  await checkProject(edgeHash);
  log('V03-02 PASS · half-open [3840,7680), 4200-tick note clipped on both sides, source unchanged');

  await load(JSON.parse(fixture));
  await tap('#Comparar');
  const status = code => page.waitForSelector('#result[data-status="'+code+'"]');
  // Fault injection in the test realm only. Damage one decoded byte before
  // validation, without touching the embedded receipt, script, CSP or state.
  async function damageOnce() {
    await page.evaluate(() => {
      const decode = window.atob;
      window.atob = raw => {
        window.atob = decode;
        return '!' + decode(raw).slice(1);
      };
    });
  }
  await damageOnce();
  await tap('#admit');
  await status('REJECTED');
  assert.equal(await page.getAttribute('#result','data-code'),'BYTE_DIGEST_MISMATCH');
  assert.equal(await page.locator('#preview,#observation').count(),0);
  await page.evaluate(() => {
    document.getElementById('admit').click();
    document.getElementById('admit').click();
  });
  await status('ADMITTED');
  await layout();
  await shot('admitted');
  const rows = () => page.locator('#observation option').allTextContents();
  assert.deepEqual(await rows(),['unknown','cross-tempo','tiny']);
  const before = await text('.inspector');
  await damageOnce();
  await tap('#admit');
  await status('REJECTED');
  assert.equal(await text('.inspector'),before);
  await tap('#admit');
  await status('DUPLICATE');
  assert.equal(await text('.inspector'),before);
  assert.equal((await rows()).length,3);
  assert.equal(await page.inputValue('#tick'),'5760');
  await checkProject(digest(fixture));
  log('V03-03 PASS · rejected before and after commit, serialized admission, duplicate and rollback');

  assert.equal(await text('#origin'),'882–1764');
  assert.equal(await text('#samples'),'1480–2440');
  assert.equal(await text('#values'),'null / null');
  assert.equal(await text('#ticks'),'70–115');
  await tap('#trial');
  assert.equal(await text('#trialTicks'),'59–98');
  assert.equal(await text('#samples'),'1480–2440');
  assert.equal(await text('#values'),'null / null');
  await page.selectOption('#observation','1');
  assert.equal(await text('#ticks'),'245640–245880');
  assert.notEqual(await text('#trialTicks'),await text('#ticks'));
  await tap('#locate');
  assert.equal(await page.inputValue('#tick'),'245640');
  assert.equal(await text('#tempo'),'141 BPM');
  await setTick(245760);
  assert.equal(await text('#tempo'),'138,5 BPM');
  assert.equal(await text('#samples'),'5226383–5231535');
  await layout();
  await shot('tempo');
  await page.selectOption('#observation','2');
  assert.equal(await text('#ticks'),'Sin intervalo');
  assert.equal(await page.locator('#preview').count(),0);
  assert.equal(await page.isDisabled('#locate'),true);
  assert.equal(await text('#samples'),'0–1');
  await checkProject(digest(fixture));
  log('V03-04 PASS · anchors, frames, nulls, alternate 120 BPM projection, tempo boundary and tick collapse');

  const attack = JSON.parse(fixture);
  const label = '\"><img id=x src=x onerror=alert(1)></script><svg id=y onload=alert(2)> & ñ';
  attack.tracks[3].name = label;
  attack.tracks[6].name = label;
  await load(attack);
  for (const view of ['Arrange','Piano','Steps','Mixer','FM1','Comparar']) {
    await tap('#'+view);
    assert.equal(await page.locator('#track option:checked').textContent(),'04 · '+label);
    if (view==='Piano') assert.ok((await page.locator('.note').first().getAttribute('aria-label')).startsWith(label));
    else if (view==='Comparar') assert.equal(await page.locator('#stem option:checked').textContent(),label);
    else assert.equal(await page.locator('#pick-midi-3').textContent(),label);
    assert.equal(await page.locator('img,#x,#y,[onerror],[onload],iframe,object').count(),0);
  }
  await page.selectOption('#track','audio-0');
  await tap('#Piano');
  assert.equal(await page.locator('.empty strong').textContent(),label+' · SIN PCM');
  await checkProject(digest(JSON.stringify(attack)));
  log('V03-05 PASS · hostile labels remain inert in options, text, attributes and empty state');

  await load(JSON.parse(fixture));
  await tap('#Comparar');
  assert.equal(await page.locator('.compare .lane').count(),4);
  assert.equal(await page.locator('.compare .cursor').count(),1);
  assert.equal(await text('#peaks'),'Picos sintéticos');
  assert.equal(await page.locator('.peaks[aria-label*="sintéticos"]').count(),2);
  assert.match(await text('.compare'),/Sin reconstrucción/);
  assert.equal(await page.locator('.peaks').first().locator('i').count(),256);
  await tap('#out');
  await tap('#out');
  assert.equal(await page.locator('.peaks.dense').first().locator('i').count(),1024);
  assert.equal(await page.locator('.cursor').count(),1);
  await tap('#in');
  await tap('#in');
  await tap('#peaks');
  assert.equal(await page.locator('.peaks i').count(),0);
  await page.selectOption('#stem','audio-1');
  await tap('#peaks');
  assert.equal(await page.locator('.peaks').last().locator('i').first().evaluate(n=>n.style.left),'25%');
  await tap('#in');
  assert.equal(await page.locator('.peaks').last().locator('i').first().evaluate(n=>n.style.left),'50%');
  assert.equal(await page.inputValue('#tick'),'5760');
  await layout();
  log('V03-06 PASS · aligned lanes, labelled synthetic peaks, stem offset and time zoom');

  await tap('[data-note-id="n3-5760"]');
  await tap('#Piano');
  await page.focus('#pitch');
  await press('End');
  assert.equal(await page.locator('.note[aria-current=true]').count(),0);
  await tap('#reveal');
  await tap('#Comparar');
  assert.equal(await page.getAttribute('.note[aria-current=true]','id'),'note:midi-3:n3-5760');
  await checkProject(digest(fixture));
  log('V03-07 PASS · composite identity across views and pitch navigation, source frozen offline');
};
