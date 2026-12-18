# MA pilot continuity — R8
17 December 2026. Partial implementation on PR #60, based on accepted #59 V0.3. Source revision 0fb0d0588745ec6408fc11a41d5e129d135f6c7b. No acceptance or release.

## Changes
Single assembler, default TS02 preserved; optional sealed MA descriptor only after exact producer originals. Project-specific clock, initial cursor, dynamic overview labels and track rows, project identity in header (including narrow layout), missing stem/clip fallback with no fabricated signal, comparison trial 100 BPM for MA and 120 for TS02. Hash-based scenario selection triggers document reload to discard prior in-memory state; only two fixed scenarios; no file picker or network. Project MA is a valid empty synthetic 2-bar snapshot (channel 1 is structural only; FM1 UI does not claim it as a source channel).

## Evidence and limits
From GitHub readback of source revision, 2472 navigation logic checks and 16 scenario logic checks executed in V8; four additional negative digest/name checks with SHA-256 implemented independently and validated against abc/empty vectors. No real original bytes available, positive loadPilot path NOT_RUN. Node CLI and browser NOT_RUN. Build body exercised in V8 with in-memory FS, substituted module imports, environment and Buffer encoding, SHA-256/base64 independent; baseline #59 HTML reproduced byte-identically at SHA-256 0291e35f50285fb049636abacce6dbb4d35d15a0abae497f73549500844e75a9. New TS02-only HTML 382928 UTF-8 bytes, SHA-256 c6a0b473ac04c2b252740d736373af8dd80b6070eba14e19559bf861bff89a36; same TS02 snapshot hash fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521, script CSP digest and syntax checked. New artifact not published as release or evidence/ replacement. All inherited evidence/ files refer only to #59. No claim of browser regression, MA-G01–05 PASS, scientific validation, or independent audit.

## Reproduction on authorized host
From track-studio/:
- node tests/ma-navigation.test.mjs
- node tests/ma-scenario.test.mjs
- npm run build (without MA_PILOT_DIR: TS02 only; MA scenario BLOCKED_ACCESS_ORIGINALS)
- For optional MA build, place byte-for-byte copies of the three producer originals in a private local directory as batch.json, context.json and receipt.json (names are local mapping; no reserialization). The exact SHA-256 pins are in pilot-build.mjs; original source is SQ-TS-MA-PILOT-001 / 7787554260, package review 7788835030. Set MA_PILOT_DIR to this directory before npm run build. A missing/wrong file fails the build; do not substitute a reconstruction. Do not commit the originals, ZIP, WAV, MIDI or private media. Use synthetic data only in the authorized candidate.
- npm test using the pre-provisioned QA harness, then actual MA-G01–G05 browser delta and file:// checks per 7802565384 and 7802616838. New results separate from #59; independent review required.

Remaining: original access/custody, positive admission on exact bytes, scenario-switch tests during pending admission, graphical checks at both resolutions, all regressions and formal gate. No Android, CI, permissions, real music, audio/MIDI, emulators, hardware, releases or merge.
