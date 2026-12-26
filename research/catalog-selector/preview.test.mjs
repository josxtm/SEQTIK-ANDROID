import { test, after, before } from "node:test";
import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { mkdtemp, copyFile, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
import { createHash } from "node:crypto";

const require = createRequire(import.meta.url);
const { chromium } = require(process.env.PLAYWRIGHT_MODULE ?? "playwright");
let browser, directory, html;
const interceptedUrl = "http://127.0.0.1:4173/sqst008/preview.html";
before(async () => {
  directory = await mkdtemp(join(tmpdir(),"sqst008-"));
  html = join(directory,"preview.html");
  await copyFile(new URL("./preview.html",import.meta.url),html);
  browser = await chromium.launch({ executablePath:process.env.CHROMIUM_PATH ?? "/usr/bin/chromium", args:["--no-sandbox"] });
});
after(async () => {
  await browser?.close();
  if (directory) await rm(directory,{recursive:true,force:true});
});

async function ready(page) {
  await page.waitForFunction(()=>document.querySelector("#status").textContent.includes("Metadatos r"));
}
const bass = page => page.getByRole("button",{name:/FM6 FM BASS/});
async function navigate(page) {
  await page.route(interceptedUrl, route => route.fulfill({ path:html, contentType:"text/html; charset=utf-8" }));
  await page.goto(interceptedUrl);
}
async function open(context) {
  const page = await context.newPage();
  await navigate(page);
  await ready(page);
  return page;
}
const status = (page,text) => page.waitForFunction(str=>document.querySelector("#status").textContent.includes(str),text);
const get = (page,id) => page.locator("#"+id);

test("D file:// opens the standalone HTML with zero subrequests",async t=>{
  const context=await browser.newContext({offline:true});
  try {
    const page=await context.newPage();
    const url=pathToFileURL(html).href;
    const requests=[], errors=[];
    page.on("request",r=>requests.push(r.url()));
    page.on("pageerror",error=>errors.push(error.message));
    try { await page.goto(url); }
    catch (error) {
      if (error.message.includes("ERR_BLOCKED_BY_ADMINISTRATOR")) {
        t.skip("Chromium administrado bloquea el esquema file://");
        return;
      }
      throw error;
    }
    await page.waitForFunction(()=>document.querySelector("#status").textContent.includes("Catálogo r"));
    await bass(page).click();
    assert.equal(await get(page,"title").textContent(),"FM6 FM BASS");
    assert.deepEqual(requests.filter(request=>request!==url),[]);
    assert.deepEqual(errors,[]);
  } finally { await context.close(); }
});

for (const [width,height,touch] of [[1024,768,true],[1440,900,false],[1920,1200,true],[820,1180,true]]) {
  test(`D offline ${width}×${height}: búsqueda, foco, detalle y dimensiones táctiles`, async () => {
    const context=await browser.newContext({viewport:{width,height},offline:true,hasTouch:touch});
    try {
      const page=await context.newPage(), requests=[], errors=[];
      page.on("request",r=>requests.push(r.url()));
      page.on("pageerror",error=>errors.push(error.message));
      await navigate(page);
      await ready(page);
      await page.keyboard.press("Tab");
      assert.ok(await page.evaluate(()=>document.activeElement.matches("select,button,input,summary")));
      await get(page,"query").fill("FM BASS");
      if (touch) await bass(page).tap();
      else {
        await bass(page).focus();
        await page.keyboard.press("Enter");
      }
      assert.equal(await get(page,"title").textContent(),"FM6 FM BASS");
      assert.match(await get(page,"claims").textContent(),/Derechos pendientes/);
      assert.match(await get(page,"identity").textContent(),/fdc33af18/);
      assert.equal(await page.getByRole("button",{name:/reproducir|transferir|extraer/i}).count(),0);
      assert.deepEqual(errors,[]);
      assert.deepEqual(requests.filter(url=>url!==interceptedUrl),[]);
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth <= innerWidth &&
        document.documentElement.scrollHeight <= innerHeight+1));
      assert.ok((await bass(page).boundingBox()).height >= 44);
      if (width===1920 && process.env.SQST_SCREENSHOT) await page.screenshot({path:process.env.SQST_SCREENSHOT});
    } finally { await context.close(); }
  });
}

test("D real IndexedDB persists tags and references across reload, rejects second writer and rolls back", async () => {
  const context=await browser.newContext({offline:true});
  try {
    const a=await open(context), b=await open(context);
    await bass(a).click();
    await bass(b).click();
    await get(a,"tags").fill("Grabación, bajo");
    await get(a,"favorite").click();
    await get(a,"reference").click();
    await status(a,"Metadatos guardados · r1");
    await get(b,"tags").fill("No sobrescribir");
    await get(b,"save").click();
    await status(b,"STALE_STORE");
    await a.reload();
    await ready(a);
    await bass(a).click();
    assert.equal(await get(a,"tags").inputValue(),"Grabación, bajo");
    assert.equal(await get(a,"favorite").getAttribute("aria-pressed"),"true");
    assert.match(await get(a,"refs").textContent(),/r0/);
    await get(a,"tags").fill("cambio");
    await get(a,"save").click();
    await status(a,"Metadatos guardados · r2");
    await get(a,"restore").click();
    await status(a,"Revisión restaurada · r3");
    assert.equal(await get(a,"tags").inputValue(),"Grabación, bajo");
  } finally { await context.close(); }
});

test("D track/project changes clear selection and the sidecar remains untouched",async()=>{
  const context=await browser.newContext({offline:true});
  try {
    const page=await open(context);
    await bass(page).click();
    await get(page,"tags").fill("sin guardar");
    await get(page,"track").selectOption({index:1});
    assert.equal(await get(page,"meta").isVisible(),false);
    await bass(page).click();
    assert.equal(await get(page,"tags").inputValue(),"");
    await get(page,"project").selectOption({index:1});
    assert.equal(await get(page,"meta").isVisible(),false);
    await get(page,"family").selectOption("bass");
    assert.equal(await get(page,"results").getByRole("button").count(),1);
    await get(page,"favorites").click();
    assert.equal(await get(page,"results").getByRole("button").count(),0);
    await status(page,"Metadatos r0");
  } finally { await context.close(); }
});

test("D corrupt current is read-only until explicit restoration from previous",async()=>{
  const context=await browser.newContext({offline:true});
  try {
    const page=await open(context);
    await bass(page).click();
    await get(page,"tags").fill("anterior");
    await get(page,"save").click();
    await status(page,"r1");
    await get(page,"tags").fill("actual");
    await get(page,"save").click();
    await status(page,"r2");
    await page.evaluate(()=>new Promise((resolve,reject)=>{
      const db=indexedDB.open("sqst-sound-metadata-v1");
      db.onerror=()=>reject(db.error);
      db.onsuccess=()=>{
        const tx=db.result.transaction("revisions","readwrite");
        const cursor=tx.objectStore("revisions").openCursor();
        cursor.onsuccess=()=>{
          const row=cursor.result;
          const pair=row.value;
          pair.current.body+=" ";
          row.update(pair);
        };
        tx.oncomplete=()=>{db.result.close();resolve();};
        tx.onabort=()=>reject(tx.error);
      };
    }));
    await page.reload();
    await status(page,"Metadatos ilegibles");
    await bass(page).click();
    assert.equal(await get(page,"save").isDisabled(),true);
    await get(page,"restore").click();
    await status(page,"Revisión restaurada · r3");
    assert.equal(await get(page,"tags").inputValue(),"anterior");
  } finally { await context.close(); }
});

test("D local catalogue import validates external pin and renders injected text literally",async()=>{
  const context=await browser.newContext({offline:true});
  try {
    const page=await open(context);
    await bass(page).click();
    const doc=JSON.parse(await readFile(new URL("./fixtures/catalog.json",import.meta.url)));
    doc.revision=2;
    const injection='<img src="https://invalid.example/x" onerror="globalThis.injected=true">';
    doc.records[0].sounds[0].label=injection;
    const buffer=Buffer.from(JSON.stringify(doc));
    const externalPin=createHash("sha256").update(buffer).digest("hex");
    const requests=[];
    page.on("request",r=>requests.push(r.url()));
    await page.getByText("Catálogo local",{exact:true}).click();
    await get(page,"catalog-file").setInputFiles({name:"fixture.json",mimeType:"application/json",buffer});
    await get(page,"catalog-pin").fill("a".repeat(64));
    await get(page,"load-catalog").click();
    await status(page,"CATALOG_HASH");
    assert.equal(await get(page,"title").textContent(),"FM6 FM BASS");
    await get(page,"catalog-pin").fill(externalPin);
    await get(page,"load-catalog").click();
    await status(page,"Catálogo r2");
    assert.equal(await get(page,"meta").isVisible(),false);
    await page.getByRole("button",{name:new RegExp("invalid.example")}).click();
    assert.equal(await get(page,"title").textContent(),injection);
    assert.equal(await page.locator("img").count(),0);
    assert.deepEqual(requests,[]);
    assert.equal(await page.evaluate(()=>globalThis.injected),undefined);
  } finally { await context.close(); }
});
