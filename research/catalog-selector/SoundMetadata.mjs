import { check, fields, firmwareKey, list, revision, text, token } from "./CatalogProjection.mjs";

import { isSelectionPreview } from "./SelectionPreview.mjs";

export function validateMetadata(entries, catalog) {
  list(entries, 512, "METADATA_LIMIT");
  const seen = new Set();
  for (const entry of entries) {
    fields(entry, "firmwareId", "firmwareKey", "soundId", "favorite", "tags", "references");
    const row = catalog.firmware(entry.firmwareId);
    check(row && firmwareKey(row) === entry.firmwareKey &&
      catalog.sound(entry.firmwareId, entry.soundId), "SOUND_REFERENCE");
    const key = JSON.stringify([entry.firmwareId, entry.soundId]);
    check(!seen.has(key), "DUPLICATE_METADATA");
    seen.add(key);
    check(typeof entry.favorite === "boolean", "FAVORITE");
    list(entry.tags, 12, "TAG_LIMIT");
    for (const tag of entry.tags) {
      text(tag);
      check(tag === tag.trim() && tag.length <= 32, "TAG");
    }
    check(new Set(entry.tags).size === entry.tags.length, "DUPLICATE_TAG");
    list(entry.references, 32, "REFERENCE_LIMIT");
    const references = new Set();
    for (const ref of entry.references) {
      fields(ref, "projectId", "revision", "trackId");
      token(ref.projectId);
      token(ref.trackId);
      revision(ref.revision);
      const identity = JSON.stringify([ref.projectId, ref.revision, ref.trackId]);
      check(!references.has(identity), "DUPLICATE_REFERENCE");
      references.add(identity);
    }
  }
  return entries;
}
export function editMetadata(entries, preview, { favorite, tags, addReference = false }) {
  check(isSelectionPreview(preview), "PREVIEW_REQUIRED");
  const { firmware, sound, firmwareKey: key, projectId, trackId, revision: projectRevision } = preview;
  const previous = entries.find(entry => entry.firmwareId === firmware.id && entry.soundId === sound.id);
  const references = [...(previous?.references ?? [])];
  if (addReference && !references.some(ref => ref.projectId === projectId && ref.trackId === trackId && ref.revision === projectRevision)) {
    references.push({ projectId, revision: projectRevision, trackId });
  }
  return [...entries.filter(entry => entry !== previous),
    { firmwareId: firmware.id, soundId: sound.id, firmwareKey: key, favorite, tags: [...tags], references }];
}
