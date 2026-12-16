# TS-05 synthetic ingress preflight

Reference only, no real import enabled. Base #47 c3a5a05b45b61b552c0b15e5ba41511702701cb4. Reuses parser-stage specification from #51 (P01–P12); no claim to implement producer, provenance or asset verification. No external dependencies.

- Input bytes (Uint8Array), max 16 MiB before decoding; strict scalar UTF-8, no BOM acceptance, no malformed surrogate strings. JSON nesting max 16 containers, max 2,000,000 value nodes. Duplicate decoded keys rejected in each object (including escaped aliases); distinct scopes allowed. Null-prototype objects prevent prototype setter behavior. Syntax checked; lexical integers for known fields, integer-token safe bounds and finite numeric values. Generic parse is not schema validation.
- syntheticIngress calls the existing TS-02 validator, additionally requires analysis.origin=synthetic. No filesystem, URL resolution, network, DOM, persistence, audio or MIDI. No promotion of untrusted project names to HTML: the existing shell uses string templates; future integration must use safe DOM construction/escaping for every displayed input, with XSS regressions. Null-prototype objects alone do not ensure safe rendering.
- Real producer schema not yet confirmed; do not generalize field-level integer rules or allow real origin. Exact source bytes, SHA-256, authenticated producer/lote, provenance sidecar, asset/header/anchor verification, atomic commit/idempotency and canonical projection remain separate deliverables. Review validator completeness before production; limits are candidate budgets, not measured memory guarantees.
- 69 assertions executed in isolated JS using exact #47 validator with ESM footer adapted. Includes actual 16 MiB boundary, depth 16/17, duplicate keys, unsafe integer, exponent notation, malformed UTF-8, surrogate pairs, strict syntax, unknown URL field rejected by validator, original synthetic fixture round trip, duplicate note ID and explicit real-origin rejection. Not a performance benchmark or full fuzz campaign. No Node CLI/browser/tablet execution in this delivery.

## Reproduce from repository root
```bash
node --input-type=module -e 'import {fixture,validate} from "./docs/track-studio/ts02/reference.mjs"; import {runTests} from "./docs/track-studio/ts05-ingress/reference.mjs"; console.log("Ingress checks:",runTests(fixture,validate))'
```

## Next gate
TS-03 patch incorporation and formal acceptance pending. After separate synthetic GO: independent audit including adversarial fuzzing, schema limits, HTML escaping and producer contract reconciliation; pair with #54 viewport and #50 alignment only on explicit authorization. Real songs, FM1/TD-3, Android, network, external files, workflows, permissions and merges remain out of scope.
