# TS-05 preflight — synthetic audio/MIDI alignment
2026-12-15 · preparation only; TS-03 Direction gate and TS-05 import gate remain pending.
Base #48 at 7c656df60079dea042fcb19f0faffb2250d2a48b. Independent acceptance vectors complement DOTJAV's contract, not implementation of its parser or CODEXJAV's GUI. No modifications to earlier branches or contracts.

## Evidence
33 assertions executed in isolated JS on original function bodies published in alignment-vectors.mjs (commit a85b4c00f85bc157f7d4b8a9c259b265c39b8c87). For local reproduction: `node docs/track-studio/ts05-preflight/alignment-vectors.mjs` (Node CLI not executed here). Signed half-up rounding, two-rate source/project alignment, endpoint projection, null confidence/velocity, missing anchors, rejection of out-of-range frames and overflow, collapsed intervals, original observation immutable. Status PROJECTED_REFERENCE denotes geometric projection only; it is not musical selection or permission to play. No actual media, resampling, analysis, MIDI or hardware tested.

44.1 kHz source →48 kHz project, anchor frame 441→sample 1000: frame 0→520, 882→1480, 1764→2440. Negative ties round toward positive infinity. Map endpoints separately, never add rounded length. Outside project or collapsed interval: NO_PROJECTION, no clipping. No anchor: BLOCKED_ALIGNMENT. Unknown velocity/confidence preserved and no automatic selection. Fixture is synthetic and local.

## Memory budget check
For eight 10-minute stereo Float32 stems at 48 kHz, raw PCM requires 1,843,200,000 B (~1.72 GiB), excluding copies. Min/max Int16 peaks per channel, buckets 256/1024/4096 frames: 1,181,256 B (~1.13 MiB) per asset, including partial last buckets; 9,450,048 B (~9.01 MiB) for eight assets, excluding metadata. Candidate viewport cache 32 MiB is a budget, not measured performance. Use peaks for display only, not scientific signal analysis.

## Limitations and gates
Reference is not a production validator: no UTF-8/JSON parser, raw data validation, external asset resolution, identity authentication, hash verification, import atomicity, real corpus, time drift correction, GUI, Node CLI, CI, or integration tests. No TS-05 or TS-06 activation. Before actual data admission require strict parser, producer contract confirmation, trusted asset resolution and alignment evidence, and Direction approval. TS-03 may proceed separately after its existing approval gate. Main, #44/#45, workflows and permissions untouched.
