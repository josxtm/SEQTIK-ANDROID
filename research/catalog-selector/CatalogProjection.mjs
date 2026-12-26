export const LIMIT = 262144;
export const FAMILIES = Object.freeze(["drum", "bass", "lead", "pad", "pluck", "keys", "strings", "wind", "texture", "fx", "unknown"]);
export function check(ok, code) {
  if (!ok) throw new Error(code);
}
export function fields(value, ...names) {
  check(value !== null && typeof value === "object" && !Array.isArray(value) &&
    Object.keys(value).length === names.length && names.every(name => Object.hasOwn(value, name)), "FIELDS");
}
export function token(value) {
  check(typeof value === "string" && /^[a-z0-9][a-z0-9._-]{0,95}$/.test(value), "ID");
}
export function text(value) {
  check(typeof value === "string" && value.length > 0 && value.length <= 160 && !/[\x00-\x1f\x7f]/.test(value), "TEXT");
}
export function revision(value) {
  check(Number.isSafeInteger(value) && value >= 0, "REVISION");
}
export function hash(value) {
  check(typeof value === "string" && /^[a-f0-9]{64}$/.test(value) && !/^0+$/.test(value), "HASH");
}
export function choice(value, options, code) {
  check(options.includes(value), code);
}
export function list(value, limit, code) {
  check(Array.isArray(value) && value.length <= limit, code);
}
export function immutable(value) {
  if (value !== null && typeof value === "object") {
    Object.values(value).forEach(immutable);
    Object.freeze(value);
  }
  return value;
}
export async function digest(bytes) {
  check(globalThis.crypto?.subtle, "WEB_CRYPTO_UNAVAILABLE");
  const sha = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(sha), byte => byte.toString(16).padStart(2, "0")).join("");
}
export const encode = value => new TextEncoder().encode(value);

// Scan the JSON grammar before native decoding so duplicate escaped keys cannot be lost.
export function parseJson(bytes) {
  check(bytes instanceof Uint8Array && bytes.length <= LIMIT, "SIZE");
  let source;
  try { source = new TextDecoder("utf-8", { fatal: true, ignoreBOM: true }).decode(bytes); }
  catch { throw new Error("JSON"); }
  let at = 0;
  const atom = /"(?:[^"\\\u0000-\u001f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*"|-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?|true|false|null/y;
  const ws = /[ \r\n\t]*/y;
  function skip() {
    ws.lastIndex = at;
    ws.exec(source);
    at = ws.lastIndex;
  }
  function take() {
    atom.lastIndex = at;
    const match = atom.exec(source);
    check(match, "JSON");
    at = atom.lastIndex;
    const value = JSON.parse(match[0]);
    check(typeof value !== "number" || Number.isFinite(value), "NONFINITE");
    return value;
  }
  function value(depth) {
    check(depth <= 32, "DEPTH");
    skip();
    const open = source[at];
    if (open !== "{" && open !== "[") { take(); return; }
    const object = open === "{";
    const end = object ? "}" : "]";
    const seen = new Set();
    at++;
    skip();
    if (source[at] === end) { at++; return; }
    while (true) {
      if (object) {
        skip();
        check(source[at] === '"', "JSON");
        const key = take();
        check(!seen.has(key), "DUPLICATE_KEY");
        seen.add(key);
        skip();
        check(source[at++] === ":", "JSON");
      }
      value(depth + 1);
      skip();
      if (source[at] === end) { at++; return; }
      check(source[at++] === ",", "JSON");
    }
  }
  value(0);
  skip();
  check(at === source.length, "JSON");
  return JSON.parse(source);
}

const scopes = ["SOURCE", "LCD", "HISTORICAL_VIRTUAL_AUDIO", "PHYSICAL", "SYNTHETIC"];
const states = ["DOCUMENTED", "SOURCE_ONLY", "VIRTUAL_OBSERVED", "SYNTHETIC", "BLOCKED"];
const rightStates = ["REVIEW_REQUIRED", "RESTRICTED", "DOCUMENTED"];
const capabilityNames = ["PRESET", "SNAPSHOT", "FRAME_OFFSET", "STEM"];

function evidence(items, sources) {
  list(items, 16, "EVIDENCE");
  check(items.length > 0, "EVIDENCE");
  for (const item of items) {
    fields(item, "source", "scope", "feature", "detail");
    check(sources.has(item.source), "SOURCE");
    choice(item.scope, scopes, "SCOPE");
    token(item.feature);
    text(item.detail);
  }
}
function rights(artifacts) {
  fields(artifacts, "code", "firmware", "banks", "patch");
  for (const entry of Object.values(artifacts)) {
    fields(entry, "state", "license");
    choice(entry.state, rightStates, "RIGHTS");
    if (entry.license !== null) text(entry.license);
    check(entry.state !== "DOCUMENTED" || entry.license !== null, "LICENSE");
  }
}
function soundRecord(sound, sources) {
  fields(sound, "id", "label", "family", "state", "presetId", "parameters", "patchRef", "snapshotRef", "evidence");
  token(sound.id);
  text(sound.label);
  choice(sound.family, FAMILIES, "FAMILY");
  choice(sound.state, states, "STATE");
  evidence(sound.evidence, sources);
  check(sound.patchRef === null && sound.snapshotRef === null, "UNVERIFIED_REFERENCE");
  const documented = feature => sound.evidence.some(item => item.scope === "SOURCE" && item.feature === feature);
  if (sound.presetId !== null) {
    token(sound.presetId);
    check(documented("preset-id"), "UNVERIFIED_PRESET");
  }
  list(sound.parameters, 32, "PARAMETERS");
  check(sound.parameters.length === 0 || documented("parameters"), "UNVERIFIED_PARAMETERS");
  const ids = new Set();
  for (const item of sound.parameters) {
    fields(item, "id", "type", "min", "max", "unit");
    token(item.id);
    check(!ids.has(item.id), "DUPLICATE_PARAMETER");
    ids.add(item.id);
    choice(item.type, ["integer", "number"], "PARAMETER_TYPE");
    const numeric = item.type === "integer" ? Number.isSafeInteger : Number.isFinite;
    check(numeric(item.min) && numeric(item.max) && item.min <= item.max, "PARAMETER_RANGE");
    text(item.unit);
  }
}
export function firmwareKey(row) {
  return JSON.stringify([row.namespace, row.upstreamId, row.version, row.imageKind, row.imageSha256,
    // Partial identity must remain scoped to its exact source row.
    row.version && row.imageSha256 && row.imageKind !== "UNKNOWN" ? null : row.id]);
}

export class CatalogProjection {
  #rows;
  constructor(guard, doc, sha256, rows, conflicts) {
    check(guard === construction, "USE_VERIFIED_LOAD");
    this.sha256 = sha256;
    this.revision = doc.revision;
    this.sources = immutable(doc.sources);
    this.records = immutable(doc.records);
    this.conflicts = immutable(conflicts);
    this.#rows = rows;
    Object.freeze(this);
  }
  static async load(input, trustedSha256) {
    hash(trustedSha256);
    check(input instanceof Uint8Array && input.length <= LIMIT, "SIZE");
    const bytes = new Uint8Array(input);
    check(await digest(bytes) === trustedSha256, "CATALOG_HASH");
    const doc = parseJson(bytes);
    fields(doc, "schema", "scope", "revision", "sources", "records");
    check(doc.schema === "sqst.catalog-projection/v1" && doc.scope === "DOCUMENTARY_ONLY", "SCOPE");
    revision(doc.revision);
    list(doc.sources, 32, "SOURCES");
    const sources = new Set();
    for (const source of doc.sources) {
      fields(source, "id", "revision", "sha256");
      token(source.id);
      text(source.revision);
      hash(source.sha256);
      check(!sources.has(source.id), "DUPLICATE_SOURCE");
      sources.add(source.id);
    }
    const rows = new Map(), identities = new Set(), groups = new Map();
    list(doc.records, 512, "COUNT");
    check(doc.records.length > 0, "COUNT");
    for (const row of doc.records) {
      fields(row, "id", "namespace", "upstreamId", "name", "version", "imageKind", "imageSha256", "rights",
        "evidence", "capabilities", "format", "effectiveRate", "transferProfile", "sounds");
      token(row.id); token(row.namespace); token(row.upstreamId); text(row.name);
      if (row.version !== null) text(row.version);
      if (row.imageSha256 !== null) hash(row.imageSha256);
      choice(row.imageKind, ["FWSC", "APP_WASM", "UNKNOWN"], "IMAGE_KIND");
      rights(row.rights);
      evidence(row.evidence, sources);
      fields(row.capabilities, ...capabilityNames);
      check(Object.values(row.capabilities).every(value => value === "UNVERIFIED"), "CAPABILITY");
      check(row.format === null && row.effectiveRate === null, "UNVERIFIED_FORMAT");
      if (row.transferProfile !== null) token(row.transferProfile);
      list(row.sounds, 128, "SOUND_COUNT");
      const ids = new Set();
      for (const sound of row.sounds) {
        soundRecord(sound, sources);
        check(!ids.has(sound.id), "DUPLICATE_SOUND");
        ids.add(sound.id);
      }
      check(!rows.has(row.id), "DUPLICATE_FIRMWARE");
      const identity = firmwareKey(row);
      check(!identities.has(identity), "IDENTITY_COLLISION");
      identities.add(identity);
      rows.set(row.id, row);
      const group = JSON.stringify([row.namespace, row.upstreamId, row.version, row.imageKind]);
      if (row.version && row.imageSha256 && row.imageKind !== "UNKNOWN") {
        if (!groups.has(group)) groups.set(group, []);
        groups.get(group).push(row.id);
      }
    }
    return new CatalogProjection(construction, doc, trustedSha256, rows,
      [...groups.values()].filter(group => group.length > 1));
  }
  firmware(id) { return this.#rows.get(id); }
  sound(firmwareId, soundId) { return this.firmware(firmwareId)?.sounds.find(sound => sound.id === soundId); }
}
const construction = Symbol("verified");
