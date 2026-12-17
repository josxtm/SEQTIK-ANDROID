# R10 — fail-closed acceptance execution
Date: 2026-12-17. Continuity of SQ-TS-MA-PILOT-001 on PR #60.
No new independent acceptance; no changes to historical evidence or original assets.

The seven-stage runner verify-ma.mjs stops after the first failed stage, and requires MA_PILOT_DIR before creating a private temporary workspace. It copies only the source/test files and pinned TS02 oracle; does not copy existing evidence, install dependencies, change CI or alter the checkout. The build --require-ma option rejects missing originals instead of producing a TS02-only fallback. Existing default build remains compatible. The legacy CJ/V03 screenshots are written to the isolated workspace, not the historical evidence directory. Keep that workspace private: its output may contain authorized originals. The command reports execution success only, not independent review or release acceptance.

On an authorized host with original batch.json, context.json and receipt.json (exact SHA-256 pins in pilot-build.mjs), Node, provisioned Playwright/Chromium:
- cd track-studio
- export MA_PILOT_DIR=/authorized/private/originals
- npm run verify:ma
- retain the printed private workspace and stage log; verify the new HTML and evidence manifest through the existing acceptance/custody process.
No producer-byte reconstruction, network bypass, deployment or CI change is authorized by this command.

Evidence: 8/8 actual Node 22.16.0 runner unit tests on local source, including failure stop and missing-original exit 2. CLI without MA_PILOT_DIR exited 2. Tested runner SHA-256 583cd2eddfb3119e432887b9b98ec6cc3ff8fe3b9a8462f8f55c5effaece7362; test SHA-256 d4466dabb347868c1eb65e3dcf5b08db7700820da0eaa342136a388348abac7f.
Additional regression on R9: exact existing ingress suite registered 42 cases in adapted V8, 40 PASS, 2 not fully executed due to harness exceptions (assertion adapter coercion on G03, SharedArrayBuffer unavailable on P03). No native Node claim for that suite, no accredited product failures from these two results. Prior R9 54/54 remains separate.
Storage: consulted the current FM1-CENTRAL-ARCHIVE v1.4 and STORAGE-NOTICE-002; private index page not found in authorized Pages search, original ZIP not available in local filesystem or file search; previous Drive/Dropbox results remain unresolved. Do not infer universal absence.
Executor: DNS lookup of GitHub from local sandbox failed; Node available, Chromium installed, Node Playwright not available; previous file navigation was blocked. No attempt to alter these restrictions.
Full seven-stage run: NOT_RUN (originals and approved browser host unavailable). MA-G01–G05 independent acceptance and central custody still pending. No new agents, no changes to other modules/Android, no real import, audio/MIDI, emulator or hardware, no fusion/release.
