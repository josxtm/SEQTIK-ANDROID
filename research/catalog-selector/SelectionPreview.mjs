import { CatalogProjection, check, fields, firmwareKey, immutable, list, revision, text, token } from "./CatalogProjection.mjs";

const issuedPreviews = new WeakSet();
export const isSelectionPreview = value => issuedPreviews.has(value);

/** Read only the identity view of an already authorized #65 Score/Lane/Voice. */
export function projectView(score) {
  check(score?.version === 2 && score.ppqn === 960, "SCORE_VERSION");
  token(score.id);
  revision(score.revision);
  list(score.tracks, 128, "TRACKS");
  const seen = new Set();
  const tracks = score.tracks.map(lane => {
    token(lane.id);
    text(lane.name);
    check(!seen.has(lane.id), "DUPLICATE_TRACK");
    seen.add(lane.id);
    const voice = lane.voice;
    fields(voice, "instance", "firmware", "sha256", "preset", "snapshotSha");
    check(Object.values(voice).every(value => typeof value === "string" && value.length <= 160), "VOICE");
    return { id: lane.id, name: lane.name, voice: { ...voice } };
  });
  return immutable({ id: score.id, revision: score.revision, tracks });
}
export function inspectSelection(catalog, project, req) {
  check(catalog instanceof CatalogProjection, "CATALOG");
  fields(req, "schema", "projectId", "revision", "trackId", "catalogSha256", "firmwareId", "soundId");
  check(req.schema === "sqst.selection-preview/v1", "SCOPE");
  check(req.projectId === project.id && req.revision === project.revision, "STALE_PROJECT");
  const lane = project.tracks.find(track => track.id === req.trackId);
  check(lane, "UNKNOWN_TRACK");
  check(req.catalogSha256 === catalog.sha256, "STALE_CATALOG");
  token(req.firmwareId); token(req.soundId);
  const firmware = catalog.firmware(req.firmwareId);
  check(firmware, "UNKNOWN_FIRMWARE");
  const sound = catalog.sound(req.firmwareId, req.soundId);
  check(sound, "UNKNOWN_SOUND");
  const blockers = ["Ejecución fuera de alcance · F04 bloqueada"];
  if (!firmware.imageSha256 || !firmware.version || firmware.imageKind === "UNKNOWN")
    blockers.push("Identidad de imagen incompleta");
  if (Object.values(firmware.rights).some(right => right.state !== "DOCUMENTED"))
    blockers.push("Derechos pendientes o restringidos por artefacto");
  if (catalog.conflicts.some(group => group.includes(firmware.id))) blockers.push("Conflicto de huellas");
  const issued = immutable({ state: "PREVIEW_ONLY", selection: "BLOCKED_FOR_SELECTION", confidence: null,
    playable: false, exportable: false, projectId: project.id, revision: project.revision, trackId: lane.id,
    catalogSha256: catalog.sha256, firmwareKey: firmwareKey(firmware), firmware, sound, voice: { ...lane.voice }, blockers });
  issuedPreviews.add(issued);
  return issued;
}

const normalized = value => value.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
export function searchCatalog(catalog, { query = "", family = "", favorites = false, firmwareId = "" } = {}, metadata = []) {
  const match = normalized(query.trim());
  const byKey = new Map(metadata.map(entry => [JSON.stringify([entry.firmwareId, entry.soundId]), entry]));
  return catalog.records.flatMap(firmware => {
    if (firmwareId && firmware.id !== firmwareId) return [];
    const result = [];
    for (const sound of firmware.sounds) {
      const entry = byKey.get(JSON.stringify([firmware.id, sound.id]));
      if (family && sound.family !== family || favorites && !entry?.favorite) continue;
      const searchable = normalized([firmware.name, firmware.version, firmware.namespace, firmware.id, sound.label,
        sound.id, sound.family, ...(entry?.tags ?? [])].join(" "));
      if (!match || searchable.includes(match)) result.push({ firmware, sound, favorite: entry?.favorite ?? false });
    }
    if (!firmware.sounds.length && !family && !favorites &&
      normalized([firmware.name, firmware.version, firmware.namespace, firmware.id].join(" ")).includes(match)) {
      result.push({ firmware, sound: null, favorite: false });
    }
    return result;
  });
}

/** A target change or revision change invalidates the pending selection for this session. */
export class SelectionPreview {
  #catalog;
  #project;
  #track;
  #pending;
  bind(catalog, project, trackId) {
    check(catalog instanceof CatalogProjection, "CATALOG");
    check(project.tracks.some(track => track.id === trackId), "UNKNOWN_TRACK");
    this.clear();
    this.#catalog = catalog;
    this.#project = project;
    this.#track = trackId;
  }
  clear() { this.#pending = null; }
  choose(firmwareId, soundId) {
    check(this.#project, "NO_TARGET");
    this.#pending = inspectSelection(this.#catalog, this.#project, {
      schema: "sqst.selection-preview/v1", projectId: this.#project.id, revision: this.#project.revision,
      trackId: this.#track, catalogSha256: this.#catalog.sha256, firmwareId, soundId,
    });
    return this.#pending;
  }
  current(project, catalog, trackId) {
    if (!this.#pending) return null;
    const pending = this.#pending;
    if (project.id !== pending.projectId || project.revision !== pending.revision ||
      catalog.sha256 !== pending.catalogSha256 || trackId !== pending.trackId) {
      this.clear();
      throw new Error("STALE");
    }
    return pending;
  }
}
