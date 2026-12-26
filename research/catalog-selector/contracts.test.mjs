import { test } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { CatalogProjection, digest, encode, firmwareKey, parseJson } from "./CatalogProjection.mjs";
import { inspectSelection, projectView, searchCatalog, SelectionPreview } from "./SelectionPreview.mjs";
import { editMetadata, validateMetadata } from "./SoundMetadata.mjs";
import { SoundStoreAdapter } from "./SoundStoreAdapter.mjs";

const read = path => readFile(new URL(path,import.meta.url));
const bytes = await read("./fixtures/catalog.json");
const pin = JSON.parse(await read("./catalog-pin.json")).catalogSha256;
const catalog = await CatalogProjection.load(bytes,pin);
const input = JSON.parse(await read("./fixtures/score-2.json"));
const project = projectView(input);
const req = { schema:"sqst.selection-preview/v1",projectId:project.id,revision:project.revision,trackId:project.tracks[0].id,
  catalogSha256:pin,firmwareId:"felucca",soundId:"fm-bass" };
const inspect = (change = {}, source = project) => inspectSelection(catalog,source,{...req,...change});
async function rawLoad(raw) { return CatalogProjection.load(raw,await digest(raw)); }
function changed(change) {
  const doc = JSON.parse(bytes);
  change(doc);
  return rawLoad(encode(JSON.stringify(doc)));
}
test("CAT pinned bytes load readonly, deterministic and no SHA fallback",async () => {
  const altered = Buffer.concat([bytes,Buffer.from(" ")]);
  await assert.rejects(CatalogProjection.load(altered,pin),/CATALOG_HASH/);
  assert.ok(Object.isFrozen(catalog.records[0].sounds[0]));
  assert.deepEqual((await rawLoad(bytes)).records,catalog.records);
  assert.equal(catalog.firmware("tether").imageSha256,null);
});
for (const [name, raw, code] of [
  ["escaped duplicate",'{"scope":1,"sc\\u006fpe":2}',"DUPLICATE_KEY"],
  ["truncated",'{"schema":',"JSON"], ["trailing",'{} {}',"JSON"],
  ["nonfinite literal",'{"revision":NaN}',"JSON"], ["overflow number",'{"revision":1e999}',"NONFINITE"],
  ["oversized","x".repeat(262145),"SIZE"], ["excess depth","[".repeat(35)+"0"+"]".repeat(35),"DEPTH"],
]) test(`CAT rejects ${name}`,async () => assert.rejects(rawLoad(encode(raw)),new RegExp(code)));
for (const [name,change,error] of [
  ["scope", d=>d.scope="REAL","SCOPE"],
  ["unknown field", d=>d.records[0].playable=true,"FIELDS"],
  ["duplicate firmware", d=>d.records.push(d.records[0]),"DUPLICATE_FIRMWARE"],
  ["duplicate sound", d=>d.records[0].sounds.push(d.records[0].sounds[0]),"DUPLICATE_SOUND"],
  ["unverified patch", d=>d.records[0].sounds[0].patchRef="opaque","UNVERIFIED_REFERENCE"],
  ["unverified snapshot", d=>d.records[0].sounds[0].snapshotRef="opaque","UNVERIFIED_REFERENCE"],
  ["zero SHA", d=>d.records[0].imageSha256="0".repeat(64),"HASH"],
  ["path", d=>d.records[0].transferProfile="../bad","ID"],
  ["rights type confusion", d=>d.records[0].rights=[],"FIELDS"],
  ["unknown license as documented", d=>d.records[0].rights.patch.state="DOCUMENTED","LICENSE"],
  ["capability inflation", d=>d.records[0].capabilities.PRESET=true,"CAPABILITY"],
  ["measured rate inflation", d=>d.records[0].effectiveRate=44118,"UNVERIFIED_FORMAT"],
  ["guessed preset", d=>d.records[0].sounds[0].presetId="fm-bass","UNVERIFIED_PRESET"],
  ["unverified parameters", d=>d.records[0].sounds[0].parameters=[{id:"gain",type:"integer",min:0,max:10,unit:"dB"}],"UNVERIFIED_PARAMETERS"],
  ["boolean revision", d=>d.revision=true,"REVISION"],
  ["identity collision", d=>d.records.push({...d.records[0],id:"colliding"}),"IDENTITY_COLLISION"],
]) test(`CAT rejects ${name}`,async () => assert.rejects(changed(change),new RegExp(error)));
test("CAT keeps same release conflicts and separates versions, forks and image kinds",async () => {
  const augmented=await changed(d=>{
    const row=d.records[0];
    d.records.push({...row,id:"alternate", imageSha256:"a".repeat(64)},
      {...row,id:"other-version",version:"1.8.5"},
      {...row,id:"fork",namespace:"fork"},
      {...row,id:"host-wasm",imageKind:"APP_WASM"});
  });
  assert.deepEqual(augmented.conflicts,[["felucca","alternate"]]);
  assert.equal(new Set(augmented.records.map(firmwareKey)).size,augmented.records.length);
});
test("SEL explicit immutable preview preserves Voice, tracks and project", () => {
  const before = JSON.stringify(input);
  const a=inspect(), b=inspect({trackId:project.tracks[1].id});
  assert.equal(a.state,"PREVIEW_ONLY");
  assert.equal(a.selection,"BLOCKED_FOR_SELECTION");
  assert.equal(a.confidence,null);
  assert.equal(a.playable,false);
  assert.equal(a.exportable,false);
  assert.equal(a.firmware.transferProfile,"felucca");
  assert.deepEqual(a.voice,project.tracks[0].voice);
  assert.notEqual(a.trackId,b.trackId);
  assert.deepEqual(a,inspect());
  assert.equal(JSON.stringify(input),before);
});
for(const [name, change, error] of [
  ["stale revision",{revision:3},"STALE_PROJECT"], ["wrong project",{projectId:"unknown"},"STALE_PROJECT"],
  ["boolean revision",{revision:false},"STALE_PROJECT"], ["wrong track",{trackId:"missing"},"UNKNOWN_TRACK"],
  ["changed catalog",{catalogSha256:"a".repeat(64)},"STALE_CATALOG"], ["unknown firmware",{firmwareId:"missing"},"UNKNOWN_FIRMWARE"],
  ["duplicate-name fallback",{soundId:"FM6 FM BASS"},"ID"], ["cross firmware sound",{soundId:"flute"},"UNKNOWN_SOUND"],
  ["unknown execute request",{execute:true},"FIELDS"],
]) test(`SEL rejects ${name} with source unchanged`, () => {
  const before=JSON.stringify(project);
  assert.throws(()=>inspect(change),new RegExp(error));
  assert.equal(JSON.stringify(project),before);
});
test("SEL browsing families, names and favorites", () => {
  assert.deepEqual(searchCatalog(catalog,{query:" fÉlucca ",family:"bass"}).map(x=>x.sound.id),["fm-bass"]);
  assert.ok(searchCatalog(catalog,{query:"tether"}).some(x=>x.sound===null));
  assert.deepEqual(searchCatalog(catalog,{favorites:true}),[]);
  const metadata=editMetadata([],inspect(),{favorite:true,tags:["Mío"]});
  assert.equal(searchCatalog(catalog,{query:"mio",favorites:true},metadata).length,1);
});
test("SEL sessions isolate selection and stale project, track and catalog clear it", async () => {
  const a=new SelectionPreview(), b=new SelectionPreview(), other=projectView(JSON.parse(await read("./fixtures/score-4.json")));
  a.bind(catalog,project,req.trackId);
  b.bind(catalog,other,other.tracks[0].id);
  a.choose("felucca","fm-bass");
  assert.equal(b.current(other,catalog,other.tracks[0].id),null);
  assert.throws(()=>a.current({...project,revision:1},catalog,req.trackId),/STALE/);
  a.choose("felucca","fm-bass");
  assert.throws(()=>a.current(project,catalog,project.tracks[1].id),/STALE/);
  a.choose("felucca","fm-bass");
  const newer=await changed(doc=>doc.revision++);
  assert.throws(()=>a.current(project,newer,req.trackId),/STALE/);
  a.choose("felucca","fm-bass");
  a.bind(catalog,other,other.tracks[1].id);
  assert.equal(a.current(other,catalog,other.tracks[1].id),null);
});
function fixtureStore() {
  let pair=null;
  const backend={
    async read() { return structuredClone(pair); },
    async replace(expected,next) {
      if (backend.fail) throw new Error("ENOSPC");
      assert.equal(JSON.stringify(pair),JSON.stringify(expected),"STALE_STORE");
      pair=structuredClone(next);
    },
    corrupt() { pair.current.body+=" "; },
    bytes() { return JSON.stringify(pair); },
  };
  return { backend, store:new SoundStoreAdapter(catalog,backend) };
}
const marked=()=>editMetadata([],inspect(),{favorite:true,tags:["bajo"],addReference:true});
test("SND stable bytes round-trip, explicit reference, previous and rollback",async()=>{
  const {store,backend}=fixtureStore(), data=marked(), source=JSON.stringify(input);
  await store.save(0,data);
  const before=backend.bytes();
  const reopened=new SoundStoreAdapter(catalog,backend);
  assert.deepEqual((await reopened.open()).entries,data);
  assert.equal(backend.bytes(),before);
  await reopened.save(1,[]);
  assert.deepEqual((await reopened.previous()).entries,data);
  assert.deepEqual(await reopened.rollback(2),{schema:"sqst.sound-metadata/v1",catalogSha256:pin,revision:3,entries:data});
  assert.equal(JSON.stringify(input),source);
});
test("SND injected ENOSPC leaves current and previous unchanged",async()=>{
  const {store,backend}=fixtureStore();
  await store.save(0,marked());
  await store.save(1,[]);
  const before=backend.bytes();
  backend.fail=true;
  await assert.rejects(store.save(2,marked()),/ENOSPC/);
  assert.equal(backend.bytes(),before);
  assert.equal((await store.previous()).revision,1);
});
test("SND corrupt current recovers previous explicitly and rejects stale revision",async()=>{
  const {store,backend}=fixtureStore();
  await store.save(0,marked());
  await store.save(1,[]);
  backend.corrupt();
  await assert.rejects(store.open(),/STORE_DIGEST/);
  assert.deepEqual((await store.previous()).entries,marked());
  await assert.rejects(store.rollback(1),/STALE_STORE/);
  assert.deepEqual((await store.rollback(2)).entries,marked());
});
test("SND concurrent writers allow one commit, subsequent stale write rejected",async()=>{
  const {store,backend}=fixtureStore();
  const second=new SoundStoreAdapter(catalog,backend);
  const outputs=await Promise.allSettled([store.save(0,marked()),second.save(0,[])]);
  assert.equal(outputs.filter(x=>x.status==="fulfilled").length,1);
  assert.match(outputs.find(x=>x.status==="rejected").reason.message,/STALE_STORE/);
  await assert.rejects(store.save(0,marked()),/STALE_STORE/);
});
test("SND mismatched pins, paths and unverified patch metadata cannot be saved",async()=>{
  const {store,backend}=fixtureStore();
  const data=marked();
  assert.throws(()=>validateMetadata([{...data[0],firmwareKey:"other"}],catalog),/SOUND_REFERENCE/);
  await assert.rejects(store.save(0,[{...data[0],patchRef:"/user/private"}]),/FIELDS/);
  await assert.rejects(store.save(0,[{...data[0],snapshotRef:"opaque"}]),/FIELDS/);
  assert.equal(backend.bytes(),"null");
});
test("CAT strict parser refuses invalid UTF-8 bytes",()=>{
  assert.throws(()=>parseJson(Uint8Array.from([0xc3,0x28])),/JSON/);
});

test("SND refuses forged preview references", () => {
  assert.throws(()=>editMetadata([],{...inspect()},{favorite:true,tags:[],addReference:true}),/PREVIEW_REQUIRED/);
});
