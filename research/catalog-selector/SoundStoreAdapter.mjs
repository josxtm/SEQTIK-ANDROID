import { CatalogProjection, check, digest, encode, fields, hash, immutable, LIMIT, parseJson, revision } from "./CatalogProjection.mjs";
import { validateMetadata } from "./SoundMetadata.mjs";

/** Same current/previous/expected revision protocol as #65 Store, on a metadata-only sidecar. */
export class SoundStoreAdapter {
  constructor(catalog, backend) {
    check(catalog instanceof CatalogProjection, "CATALOG");
    this.catalog = catalog;
    this.backend = backend;
  }
  async #seal(rev, entries) {
    revision(rev);
    validateMetadata(entries, this.catalog);
    const body = JSON.stringify({ schema: "sqst.sound-metadata/v1", catalogSha256: this.catalog.sha256, revision: rev, entries });
    const bytes = encode(body);
    check(bytes.length <= LIMIT, "SIZE");
    return { body, sha256: await digest(bytes) };
  }
  async #read(item) {
    fields(item, "body", "sha256");
    hash(item.sha256);
    check(typeof item.body === "string" && item.body.length <= LIMIT, "SIZE");
    const bytes = encode(item.body);
    check(bytes.length <= LIMIT && await digest(bytes) === item.sha256, "STORE_DIGEST");
    const model = parseJson(bytes);
    fields(model, "schema", "catalogSha256", "revision", "entries");
    check(model.schema === "sqst.sound-metadata/v1" && model.catalogSha256 === this.catalog.sha256, "STALE_CATALOG");
    revision(model.revision);
    validateMetadata(model.entries, this.catalog);
    return immutable(model);
  }
  async #snapshot() {
    const pair = await this.backend.read();
    if (pair !== null) {
      fields(pair, "head", "current", "previous");
      revision(pair.head);
      check(pair.head > 0, "STORE_REVISION");
    }
    return pair;
  }
  async open() {
    const pair = await this.#snapshot();
    if (!pair) return immutable({ revision: 0, entries: [] });
    const current = await this.#read(pair.current);
    check(current.revision === pair.head, "STORE_REVISION");
    return current;
  }
  async previous() {
    const pair = await this.#snapshot();
    check(pair?.previous, "NO_PREVIOUS");
    const previous = await this.#read(pair.previous);
    check(previous.revision < pair.head, "STORE_REVISION");
    return immutable({ ...previous, head: pair.head });
  }
  async save(expected, entries) {
    const pair = await this.#snapshot();
    check(expected === (pair?.head ?? 0), "STALE_STORE");
    if (pair) check((await this.#read(pair.current)).revision === pair.head, "STORE_REVISION");
    const current = await this.#seal(expected + 1, entries);
    await this.backend.replace(pair, { head: expected + 1, current, previous: pair?.current ?? null });
    return this.#read(current);
  }
  async rollback(expected) {
    const pair = await this.#snapshot();
    check(pair && expected === pair.head, "STALE_STORE");
    check(pair.previous, "NO_PREVIOUS");
    const previous = await this.#read(pair.previous);
    check(previous.revision < pair.head, "STORE_REVISION");
    const current = await this.#seal(expected + 1, previous.entries);
    // Keep the last known good backup even when the active payload is corrupt.
    await this.backend.replace(pair, { head: expected + 1, current, previous: pair.previous });
    return this.#read(current);
  }
}

export function openIndexedStore(catalogSha, factory = globalThis.indexedDB) {
  return new Promise((resolve, reject) => {
    check(factory, "STORAGE_UNAVAILABLE");
    const request = factory.open("sqst-sound-metadata-v1", 1);
    request.onupgradeneeded = () => request.result.createObjectStore("revisions");
    request.onblocked = () => reject(new Error("STORAGE_BLOCKED"));
    request.onerror = () => reject(request.error);
    request.onsuccess = () => {
      const db = request.result;
      db.onversionchange = () => db.close();
      resolve({
        read: () => transact("readonly"),
        replace: (expected, next) => transact("readwrite", expected, next),
        close: () => db.close(),
      });
      function transact(mode, expected, next) {
        return new Promise((done, fail) => {
          const transaction = db.transaction("revisions", mode);
          const store = transaction.objectStore("revisions");
          const read = store.get(catalogSha);
          let value, conflict = false;
          read.onsuccess = () => {
            value = read.result ?? null;
            if (mode === "readonly") return;
            conflict = JSON.stringify(value) !== JSON.stringify(expected);
            if (conflict) transaction.abort();
            else store.put(next, catalogSha);
          };
          transaction.oncomplete = () => done(value);
          transaction.onabort = () => fail(conflict ? new Error("STALE_STORE") : transaction.error ?? new Error("STORAGE_ABORT"));
        });
      }
    };
  });
}
