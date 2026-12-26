import { execFileSync } from "node:child_process";
import { readFile } from "node:fs/promises";
import { strict as assert } from "node:assert";
import { CatalogProjection, digest } from "./CatalogProjection.mjs";

const read = path => readFile(new URL(path, import.meta.url));
const pins = JSON.parse(await read("./source-pins.json"));
const { catalogSha256 } = JSON.parse(await read("./catalog-pin.json"));
const catalog = await CatalogProjection.load(await read("./fixtures/catalog.json"), catalogSha256);
const fm1 = process.argv[2];
assert.ok(fm1, "Usage: node verify-sources.mjs /path/to/FM1-USB-MULTIBOOT-");
const originals = new Map();
for (const pin of pins) {
  const repository = pin.repository.endsWith("SEQTIK-ANDROID") ? new URL("../../", import.meta.url) : fm1;
  const raw = execFileSync("git", ["show", `${pin.revision}:${pin.path}`], { cwd:repository, maxBuffer:16*1024*1024 });
  assert.equal(await digest(raw), pin.sha256, pin.id);
  assert.deepEqual(catalog.sources.find(x => x.id === pin.id),
    { id:pin.id, revision:pin.revision, sha256:pin.sha256 });
  originals.set(pin.id, raw);
  console.log(`PASS ${pin.id} ${pin.sha256}`);
}
for (const count of [2,4]) assert.deepEqual(await read(`./fixtures/score-${count}.json`),originals.get(`fixture-${count}`));
const knowledge = JSON.parse(originals.get("knowledge"));
const emulator = JSON.parse(originals.get("emulator-lab"));
const transfer = JSON.parse(originals.get("transfer"));
for (const row of catalog.records) {
  if (row.evidence.some(x => x.source === "knowledge")) {
    const source = knowledge.hub_rows.find(x => x.key === `hub:${row.id}`);
    assert.equal(row.name,source.name);
    assert.equal(row.version,source.version);
    assert.equal(`${row.namespace}/${row.upstreamId}`,source.repo.toLowerCase());
  }
  if (row.imageSha256) assert.ok(Object.values(emulator.profiles).some(profile =>
    profile.subject_sha256 === row.imageSha256 && profile.subject_kind === row.imageKind));
  if (row.transferProfile) assert.ok(transfer.real_transactions.some(profile => profile.profile === row.transferProfile));
}
console.log("PASS relaciones de Knowledge, huellas #233, perfiles TRANSFER y fixtures Score #65");
