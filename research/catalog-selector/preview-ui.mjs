import { CatalogProjection, check, encode, FAMILIES, LIMIT } from "./CatalogProjection.mjs";
import { projectView, searchCatalog, SelectionPreview } from "./SelectionPreview.mjs";
import { editMetadata } from "./SoundMetadata.mjs";
import { openIndexedStore, SoundStoreAdapter } from "./SoundStoreAdapter.mjs";

const el = id => document.getElementById(id);
const label = { drum:"Percusión", bass:"Bajo", lead:"Principal", pad:"Pad", pluck:"Pulsado", keys:"Teclas",
  strings:"Cuerdas", wind:"Viento", texture:"Textura", fx:"Efectos", unknown:"Sin clasificar" };
const rightLabel = { code:"Código", firmware:"Firmware", banks:"Bancos", patch:"Patch" };
const rightState = { DOCUMENTED:"documentados", REVIEW_REQUIRED:"pendientes de revisión", RESTRICTED:"restringidos" };
const scopeLabel = { SOURCE:"Fuente", LCD:"LCD", HISTORICAL_VIRTUAL_AUDIO:"Audio virtual histórico", PHYSICAL:"Físico", SYNTHETIC:"Sintético" };
const selection = new SelectionPreview();
const views = new Map(projectInputs.map(score => [score.id, projectView(score)]));
let catalog, adapter, backend, preview, inspected, snapshot = { revision: 0, entries: [] };
let target, trackId, previousHead, working = false, storeReadable = false;
const say = message => { el("status").textContent = message; };

function add(parent, name, value) {
  const node = document.createElement(name);
  if (value !== undefined) node.textContent = value;
  parent.append(node);
  return node;
}
function option(parent, value, title) {
  add(parent,"option",title).value = value;
}
function chosen(button, on, off, value) {
  button.setAttribute("aria-pressed", String(value));
  button.textContent = value ? on : off;
}
function bindTarget() {
  selection.bind(catalog, target, trackId);
  preview = null;
  inspected = null;
  render();
}
function renderResults() {
  const matches = searchCatalog(catalog, {
    query: el("query").value, family: el("family").value, firmwareId: el("firmware").value,
    favorites: el("favorites").getAttribute("aria-pressed") === "true",
  }, snapshot.entries);
  if (el("sort").value === "name") {
    matches.sort((a,b) => (a.sound?.label ?? a.firmware.name).localeCompare(b.sound?.label ?? b.firmware.name,"es"));
  }
  el("results").replaceChildren();
  el("count").textContent = `${matches.length} ${matches.length === 1 ? "resultado" : "resultados"}`;
  if (!matches.length) add(el("results"), "p", "No hay resultados con estos filtros.");
  for (const { firmware, sound, favorite } of matches) {
    const button = add(el("results"), "button");
    button.className = "result";
    button.type = "button";
    const content = add(button, "span", sound?.label ?? firmware.name);
    add(content, "small", sound ? `${firmware.name} · ${firmware.version ?? "versión pendiente"}` : `${firmware.version ?? "versión pendiente"} · ficha de instrumento`);
    add(button, "small", favorite ? "★" : sound ? label[sound.family] : firmware.imageKind);
    button.setAttribute("aria-pressed", String(inspected?.id === firmware.id && (preview?.sound.id ?? null) === (sound?.id ?? null)));
    button.onclick = () => {
      if (working) return;
      inspected = firmware;
      selection.clear();
      preview = sound ? selection.choose(firmware.id,sound.id) : null;
      for (const item of el("results").querySelectorAll("button")) item.setAttribute("aria-pressed",String(item === button));
      renderDetail();
    };
  }
}
function renderDetail() {
  const row = inspected;
  el("title").textContent = preview?.sound.label ?? row?.name ?? "Ficha de selección";
  el("subtitle").textContent = preview ? `${row.name} · ${label[preview.sound.family]} · ${preview.state}`
    : row ? "Ficha de instrumento · sin sonido acreditado en esta revisión" : "Selecciona un resultado para ver la versión, la evidencia y sus derechos.";
  el("identity").replaceChildren();
  el("claims").replaceChildren();
  el("identity").hidden = el("evidence").hidden = !row;
  el("meta").hidden = !preview;
  if (!row) return;
  for (const [title,value] of [
    ["Identidad", `${row.namespace}/${row.upstreamId}`], ["Versión", row.version ?? "Pendiente"],
    ["Imagen", row.imageKind], ["Huella SHA-256", row.imageSha256 ?? "Pendiente · ficha documental"],
    ["Preset verificable", preview?.sound.presetId ?? "Pendiente"], ["Transfer", row.transferProfile ?? "Sin perfil documentado"],
    ...(preview ? [["Disponibilidad", "Sólo ficha documental"], ["Voz de pista (referencia)", preview.voice.firmware]] : []),
  ]) {
    add(el("identity"),"dt",title);
    add(el("identity"),"dd",value);
  }
  for (const item of [...row.evidence, ...(preview?.sound.evidence ?? [])]) {
    const source = catalog.sources.find(pin => pin.id === item.source);
    const line = add(el("claims"),"li",`${scopeLabel[item.scope]} · ${item.detail} `);
    add(line,"small",`${source.id} @ ${source.revision.slice(0,12)}`);
  }
  for (const [kind,value] of Object.entries(row.rights)) {
    add(el("claims"),"li",`${rightLabel[kind]} · ${rightState[value.state]}${value.license ? " · "+value.license : ""}`);
  }
  for (const blocker of preview?.blockers ?? ["Ejecución fuera de alcance · F04 bloqueada"]) add(el("claims"),"li",blocker);
  if (!preview) return;
  const entry = snapshot.entries.find(item => item.firmwareId === row.id && item.soundId === preview.sound.id);
  el("tags").value = entry?.tags.join(", ") ?? "";
  chosen(el("favorite"),"★ Favorito","☆ Favorito",entry?.favorite ?? false);
  el("refs").replaceChildren();
  if (entry?.references.length) {
    el("refs").textContent = entry.references.map(ref => `${ref.projectId} / ${ref.trackId} · r${ref.revision}`).join(" · ");
  } else el("refs").textContent = "Sin referencias de pista.";
  lock();
}
function render() { renderResults(); renderDetail(); lock(); }
function lock() {
  for (const name of ["project","track","load-catalog"]) el(name).disabled = working;
  for (const name of ["favorite","tags","save","reference"]) el(name).disabled = working || !storeReadable;
  el("restore").disabled = working || previousHead === undefined;
}
async function refreshStore() {
  previousHead = undefined;
  storeReadable = false;
  snapshot = { revision: 0, entries: [] };
  if (!adapter) return;
  try { previousHead = (await adapter.previous()).head; } catch { /* recovery optional */ }
  try {
    snapshot = await adapter.open();
    storeReadable = true;
    say(`Catálogo r${catalog.revision} · Metadatos r${snapshot.revision} · Sin conexión`);
  } catch (error) {
    say(`Metadatos ilegibles (${error.message}). ${previousHead ? "Disponible la revisión anterior." : "Se conserva la copia local."}`);
  }
}
async function useCatalog(next) {
  backend?.close();
  backend = adapter = null;
  catalog = next;
  el("firmware").replaceChildren();
  option(el("firmware"),"","Todos");
  catalog.records.forEach(row => option(el("firmware"),row.id,`${row.name} · ${row.version ?? "versión pendiente"}`));
  snapshot = { revision: 0, entries: [] };
  storeReadable = false;
  previousHead = undefined;
  bindTarget();
  try {
    backend = await openIndexedStore(catalog.sha256);
    adapter = new SoundStoreAdapter(catalog, backend);
    await refreshStore();
  } catch {
    storeReadable = false;
    previousHead = undefined;
    snapshot = { revision: 0, entries: [] };
    say("Catálogo verificado · persistencia local no disponible en este navegador.");
  }
  bindTarget();
}
function switchProject() {
  target = views.get(el("project").value);
  el("track").replaceChildren();
  target.tracks.forEach(lane => option(el("track"),lane.id,lane.name));
  trackId = el("track").value;
  el("revision").textContent = `Proyecto sintético · r${target.revision} · 960 PPQN`;
  if (catalog) bindTarget();
}
async function commit(addReference) {
  if (working || !storeReadable) return;
  working = true;
  lock();
  try {
    const pending = selection.current(target, catalog, trackId);
    check(pending, "STALE");
    const tags = el("tags").value.split(",").map(tag => tag.trim()).filter(Boolean);
    const entries = editMetadata(snapshot.entries, pending, {
      tags: [...new Set(tags)], favorite: el("favorite").getAttribute("aria-pressed") === "true", addReference,
    });
    await adapter.save(snapshot.revision, entries);
    await refreshStore();
    if (storeReadable) say(`Metadatos guardados · r${snapshot.revision}`);
    render();
  } catch (error) {
    if (error.message === "STALE_STORE") { await refreshStore(); render(); }
    say(`Cambio rechazado · ${error.message}`);
  } finally { working = false; lock(); }
}
el("restore").onclick = async () => {
  if (working || previousHead === undefined) return;
  working = true;
  lock();
  try {
    await adapter.rollback(previousHead);
    await refreshStore();
    if (storeReadable) say(`Revisión restaurada · r${snapshot.revision}`);
    render();
  } catch (error) {
    if (error.message === "STALE_STORE") { await refreshStore(); render(); }
    say(`Restauración rechazada · ${error.message}`);
  } finally { working = false; lock(); }
};
el("load-catalog").onclick = async () => {
  if (working) return;
  working = true;
  lock();
  try {
    const file = el("catalog-file").files[0];
    check(file && file.size <= LIMIT, "SIZE");
    const next = await CatalogProjection.load(new Uint8Array(await file.arrayBuffer()), el("catalog-pin").value.trim());
    await useCatalog(next);
    el("load-catalog").closest("details").open = false;
  } catch (error) { say(`Catálogo rechazado · ${error.message}`); }
  finally { working = false; lock(); }
};
el("favorites").onclick = () => {
  const on = el("favorites").getAttribute("aria-pressed") !== "true";
  chosen(el("favorites"),"★ Favoritos","☆ Favoritos",on);
  renderResults();
};
el("favorite").onclick = () => chosen(el("favorite"),"★ Favorito","☆ Favorito",el("favorite").getAttribute("aria-pressed") !== "true");
el("save").onclick = () => commit(false);
el("reference").onclick = () => commit(true);
el("project").onchange = switchProject;
el("track").onchange = () => { trackId = el("track").value; bindTarget(); };
for (const name of ["query","family","firmware","sort"]) el(name).oninput = () => { if (catalog) renderResults(); };
for (const family of FAMILIES) option(el("family"),family,label[family]);
for (const project of views.values()) option(el("project"),project.id, `Proyecto · ${project.tracks.length} pistas`);
switchProject();
working = true;
lock();
CatalogProjection.load(encode(catalogInput), defaultPin).then(useCatalog).catch(error => say(`Catálogo rechazado · ${error.message}`))
  .finally(() => { working = false; lock(); });
