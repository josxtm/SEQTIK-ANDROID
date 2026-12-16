# TS-05 provenance preflight — synthetic only

Pure in-memory state-transition reference based on #48 contract, #51 V01/V02/V03/V04/V06 vectors and #50 alignment (base d922911898798114e53c2a99df28d0e7be39b821; blob 0238e73c0426afbe285ce672c2f446dfb799628a). No real ingestion enabled.

- A batch is identified by the independently authenticated principal plus batchId in the intended system. Here the principal and raw SHA-256 are **synthetic mock inputs**; the code checks shape/equality but does not calculate hashes, authenticate, read bytes or verify WAV headers. No claim that a real asset is verified.
- Match synthetic receipt asset IDs, hashes, sample rates, channels and frame counts; require one explicit anchor per asset. Validate observation identity, track membership, frame range, pitch, velocity/confidence, and count limits. Reuse #50 projectObservation for sample alignment. Preserve source observation and projected samples in separate fields; no auto-selection, export or generated note-on. No source mutation. Return previous state on rejection, duplicate or conflict.
- Atomicity here means a pure state transition: no partial record if later validation fails. Persistent transactions, concurrent writers, receipt binding to exact raw batch, real producer schema, full closed-object validation and asset format verification are NOT implemented. This model assumes schema-validated inputs from a future admission layer; do not expose it directly to untrusted input.
- Same principal/batch and same digest returns DUPLICATE; changed digest returns CONFLICT. Base revision mismatch is checked before duplicate lookup; reconcile whether historical retries should take precedence in real contract. Tempo invalidation drops tick-view cache while preserving original frames and projected samples; only for tempo changes with unchanged sample clock/anchors. Editing overlays, tick projection/residue and authenticated receipt checks remain separate.
- **Contract clarification required:** #48 evidenceSha256 must specify exactly which bytes are hashed. If the digest is embedded in the same manifest it cannot be the hash of the complete manifest including itself. Prefer detached trusted admission receipt carrying raw manifest digest, or explicitly define a separate producer evidence object. Do not silently normalize/rehash or claim producer approval.
- 24 assertions executed in isolated JS using exact #50 alignment function, with its console footer removed: sample alignment, unknown values, no promotion, repeat/conflict, principal namespace, invalid asset and anchor, later invalid observation atomic rejection, and tempo revision. No Node CLI/browser, persistence, real media or performance tests.

## Reproduce from repository root
```bash
node --input-type=module -e 'import {readFileSync} from "node:fs"; import {runTests} from "./docs/track-studio/ts05-provenance/reference.mjs"; const s=readFileSync("./docs/track-studio/ts05-preflight/alignment-vectors.mjs","utf8"); const api=new Function(s.split("\nconsole.log(")[0]+"\nreturn {projectObservation};")(); console.log("Provenance checks:",runTests(api.projectObservation))'
```
Only execute the pinned local reference, not externally supplied scripts.

## Gates
TS-03 patch incorporation/acceptance still pending. Review #54 and #55 independently before synthetic integration. Producer/resolver confirmation, real manifest and detached receipt contract, overlay and tick view remain open. No Android, emulator, corpus, audio/MIDI, permissions, CI or merges.
