# TS-05 preflight — pitch viewport (synthetic only)

Reference candidate; not an implementation in the TS-03 shell, not a real importer. Base #47 `c3a5a05b45b61b552c0b15e5ba41511702701cb4`; validator blob `641b41c805763ffa13cceebce06a3775e45b5501`. Ref. SQ-TS03-CONTRACT-COVERAGE-002 and SQ-TS03-NOTE-ID-RECONCILE-003.

## Reference behavior
- Navigate all 128 MIDI pitches with 8–24 visible rows; clamp vertical viewport to 0..127. Pitch navigation must not alter tick, note identity or horizontal window. The initial reference viewport starts at the track's highest pitch; empty track defaults to top 71. Explicit reveal moves the minimum distance needed. Application may use different sensible default, but no silent loss.
- Each projected note carries trackId + noteId, original timing and clipped visible timing. Intersection is half-open. Count notes above and below visible pitch rows; use indicators/navigation, not fabricated or dropped notes. Arrange coordinates stay within lane using normalized pitch range; single pitch centered. Renderer must preserve original note timing/pitch.
- Empty MIDI track is a valid state; render empty grid (not a stem), no notes invented. Canonical display sort uses tick, pitch and ASCII ID, never mutates source. The projection is not a MIDI event scheduler.
- The reference uses simple linear filtering and sorting; optimization/indexing and DOM integration are not yet measured. Use independent vertical/horizontal scroll with shared cursor and readable row sizes; test keyboard, touch and focus, including boundaries 0/127, empty track and spanning notes. Verify layout at 1440×900 and 1024×768.

## Reproduction
From repository root, Node ESM:
```bash
node --input-type=module -e 'import {fixture,validate} from "./docs/track-studio/ts02/reference.mjs"; import {runTests} from "./docs/track-studio/ts05-viewport/reference.mjs"; console.log("Viewport checks:",runTests(fixture,validate))'
```
Coordination ran 2,338 assertions in isolated JS (exact TS-02 source and reference, with ESM export/footer adapted for execution). Includes 2,176 pitch/row combinations, 17 pan-boundary checks, valid synthetic project copies with extreme pitch/long note and empty track, clipping, interval boundaries, visibility counts, lane coordinates and source immutability. Node CLI, browser, physical tablet and performance NOT_RUN in this delivery.

## Gates
TS-03 patch incorporation and formal acceptance still pending. No changes to #52/#53 or other agents' branches. Next: review reference against corrected candidate; strict ingress parser and provenance remain separate (see #51 ingress-spec-vectors.json); all actual import, audio/MIDI, emulator, Android, remote CI, permissions and merge remain NO-GO. No third-party dependencies.
