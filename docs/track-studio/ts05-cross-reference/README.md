# TS-05 cross-reference — synthetic integration probe

Five pinned reference modules from #47/#50/#54/#55/#56, with a read-only sample-to-tick preview adapter. Executed 22 assertions in isolated JS from the exact pinned blobs, and four deliberate negative coverage probes. No source modifications, shell integration or real importer. Mock receipts and digests only.

## Observed results
- Original synthetic Project Core parsed and validated; admitted three synthetic observations in a separate in-memory record. 44.1 kHz stem with anchor maps frames 882–1764 to project samples 1480–2440, then to ticks 70–115 (sample residuals −9, −7).
- Known note crosses tempo boundary at tick 245760; starts 245640, duration 240 ticks, zero residual at both ends. Pitch viewport clips only visible geometry, not source timing.
- One-sample observation collapses to zero ticks: retain source, do not invent duration. Unknown confidence/velocity remain null; preview geometry is not a Project Core note and cannot be exported or auto-selected.
- Duplicate/conflict, late invalid observation atomic rejection, missing anchor, and tempo invalidation tested; original fixture and batch untouched.

## Gaps (not passed tests)
| ID | Observed | Required |
| --- | --- | --- |
| G01 | Parser accepts exponent notation for startFrame/endFrame/anchorSourceFrame/anchorProjectSample | Schema-specific lexical integer checks, including escaped key cases |
| G02 | Provenance admits observation unknown field | Closed producer schema before admission, independently audited |
| G03 | Record lacks asset/anchor metadata | Immutable sidecar binding source, asset, anchor and sample clock |
| G04 | Mock receipt reused with altered bytes yields duplicate | Verify digest of exact bytes and authenticate receipt before any replay decision |

These are expected gaps in references with incomplete trust boundaries, not demonstrated exploitation of the closed GUI. G04 is not a real authentication test. Do not treat 22 assertions as a completed importer or the four gaps as accepted. Additional open requirements: actual producer agreement, WAV header/bytes verification, persistent transaction, safe DOM integration, overlay revision history, performance and independent QA.

## Replay
From a repository clone with all pinned Git objects present:
```bash
node docs/track-studio/ts05-cross-reference/replay.mjs
```
The runner checks blob IDs and reads only fixed Git objects, then adapts export/console footers as in the isolated execution. Node CLI runner itself NOT_RUN in this delivery. No new dependencies. Do not run external producer code.

## Decision
TS-03 #52 still at 00d076dfa2a9acb6d23bab35940f3afed63c6229; #53 correction already independently tested but not incorporated. First resolve incorporation and formal acceptance; then independently audit references and seek separate GO for synthetic application integration. Real import, audio/MIDI, emulator, Android, CI, permissions and merges remain out of scope. Avoid new disconnected preflights until these gates are reconciled.
