import { readFile, writeFile } from "node:fs/promises";
import { CatalogProjection, encode } from "./CatalogProjection.mjs";

const read = path => readFile(new URL(path, import.meta.url), "utf8");
const { catalogSha256 } = JSON.parse(await read("./catalog-pin.json"));
const catalog = await read("./fixtures/catalog.json");
await CatalogProjection.load(encode(catalog), catalogSha256);
const scores = await Promise.all([2,4].map(async count => JSON.parse(await read(`./fixtures/score-${count}.json`))));
const modules = await Promise.all(["CatalogProjection","SelectionPreview","SoundMetadata","SoundStoreAdapter","preview-ui"].map(async name => {
  const source = await read(`./${name}.mjs`);
  return source.replace(/^import [^\n]*\n/gm,"").replace(/^export /gm,"");
}));
const safe = value => JSON.stringify(value).replaceAll("<","\\u003c");
const script = `"use strict"; {\nconst catalogInput = ${safe(catalog)};\nconst defaultPin = ${safe(catalogSha256)};\nconst projectInputs = ${safe(scores)};\n${modules.join("\n")}\n}`;
const template = await read("./preview.template.html");
const output = template.replace("/* INLINE */", () => script);
const path = new URL("./preview.html", import.meta.url);
if (process.argv.includes("--check")) {
  if (await read("./preview.html") !== output) throw new Error("STALE_PREVIEW");
} else await writeFile(path,output);
