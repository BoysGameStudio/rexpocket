# Multi-host review record — SOURCE GATE PASS FOR CI (2026-12-01)

## Scope and build gate

- Previously CI-tested feature baseline: `257f496eb98806c78b75ac08b1d853563930dd89`.
- Upstream inspected: `leizhiyuan/rexpocket@1e6fae17c35f32242ebf3151551372a89088a959` (0.1.13 baseline).
- Code candidate reviewed: `809d5e6510eb62575338a8256474d88af546410f` (all source and test files fixed at this commit).
- Source review was performed on `review/multi-host-monitoring`, with zero automatic CI runs on that branch.
- **The source gate now authorizes only CI on this exact code candidate.** No new tests or compilation were executed during review. The green CI result of the earlier feature baseline does not cover this candidate.

## Static/protocol review and corrections

| Area | Correction in candidate |
| --- | --- |
| Terminal transition | Explicit cancellation/join of producer, opening and action jobs before releasing claims; predecessor retirement barriers survive rapid replacement; collector disposal cannot retire its replacement. Cleanup has a scope independent of ViewModel cancellation. |
| Identity | Captured host/session/block/epoch for pane operations; atomic selected-terminal UI snapshot; stale connection object cannot publish host state. |
| Ownership | Track tentative explicit claims and possible implicit layout/key claims. Retry targeted and whole-session disown, verify absent blocks via session.list_blocks rather than a layout snapshot, and abandon uncertain clients without their resume token. |
| Input | Retire input generations, reject replay across control clients, bound acknowledgement wait, abort uncertain mutations including server-side key errors, reject input outside Live. |
| Upload | Attempt-specific identity/file cleanup; no retry of uncertain transfer; retain upload outcome through temporary control loss. |
| Connection management | Per-host registry and teardown chain, bounded simultaneous handshakes, jitter and staggered recovery. Wait for the runner to actually exit before transport disposal, including after aborting a stalled control link. |
| Structure | Per-host serialization of structural events and attach/view requests; subscription watermarks only for bootstrap/attach/attach_all; ordinary views use per-session revision. Refresh labels from the server, not queued event text. Failed structural reconciliation reconnects. |
| Monitoring | Explicit event overflow recovery; retry missing views; prune obsolete pane status; merge status deltas by record ID instead of discarding unaffected records. Failed bootstrap must discard its token. |
| Lifecycle | Return/visibility and live-view readiness govern the data stream; cancel ownership child jobs on stream disposal. On ordinary Activity finish/reopen, new connections and embedded tailnet startup wait for the prior owner's teardown. |
| Notification | Host-qualified notifications and navigation tokens; clear/revoke stale targets without affecting other hosts. |

Call-site checks included MainActivity, RexApp, HomeScreen, TermScreen, TerminalPane, input/IME, uploads, Alerts, and the new coordinator/registry tests. No build was used as a substitute for review.

## Regression cases added (source only, NOT executed)

Earlier cases:
- HostConnectionManager: reject stale publication; delete/re-add waits for teardown.
- TerminalCoordinator: independent retirement; rapid replacement preserves predecessor release; stale collector cannot remove replacement; opening/actions cancelled before release.
- PocketSession/FakeRex: queued retired input rejected without healthy control disconnect; unconfirmed disown does not reuse the old token; bootstrap ignores stale buffered events and applies newer ones.
- AttentionLedger: partial snapshot must not settle/re-raise existing requests; token revocation is host-qualified.

Additional cases in the continuation:
- Collector disposal waits for actions to finish before releasing claims.
- Attach ignores an old destroy event and refreshes the newer label.
- Delayed initial view does not resurrect an unopened destroyed session.
- Healthy retirement releases deliberately injected implicit layout ownership without closing control.
- Cancelled layout mutation never resumes the uncertain client.
- Failed bootstrap never resumes the partially initialized client.
- Initial status read retains unaffected Agent records when another record changes.

The fake server now updates its actual label and revision for snapshot ordering tests, supports whole-session disown, and can hold replies for deterministic races. The implicit ownership test is a conservative fault injection, not a claim that every Rex layout mutation grants ownership. The fake does not model remote owner transfer latency on disconnect.

## Final closure and cross-review

1. Cross-session Lua ownership: mark every forwarded key as potentially scripting, independently of its handled flag. During retirement, use a fresh server session list; detach other sessions and disown all claims in the retained session. Preserve the global subscription. The sweep has a 5-second total budget and a 128-session cap. Missing methods, malformed IDs, timeouts or failed acknowledgement cause only that host to abandon its old control client and token. Scope is the claims of this RexPocket control client from completed calls. Independently running user Lua scripts, other clients, and remote network-partition detection are not controllable by this application.
2. Process owner: MainActivity uses singleTask plus a process-local identity gate before lazy ViewModel access. Rejected instances do not render a second UI or start connections. Release is identity-checked; the prior owner teardown barrier also covers normal finish/reopen. Removing the implicit composable ViewModel default prevents an accidental second owner from the root UI. Separate installed packages (official and preview) are independent apps.
3. Compatibility: preserve upstream control revision request 7 / minimum 0 and upload revision 11. The existing session.list, attach, bootstrap, view, own and disown methods remain the primary path. Missing optional detach/list_blocks support falls back to a fresh control client when release is uncertain; failed structural event reconciliation obtains a new bootstrap. Sequence comparison is restricted to documented subscription snapshots; absent sequence fields do not trigger a fabricated watermark. program_status_removed is additive. This is source-level compatibility review, not a tested guarantee for every Rex server release.
4. Additional concrete issue found during final review: a desktop takeover leaves the phone in Rex's claim queue. The client now explicitly disowns that claim, checks the control client and claim epoch before acting on a delayed owner probe, and revalidates the target after cleanup. The fake server models queued claims separately from the current owner.
5. Locks and lifecycle: structural reconciliation may acquire ownership; ownership paths do not acquire structure while holding ownership. Input dispatch may acquire ownership; terminal retirement drains input before acquiring ownership. The terminal coordinator cancels/joins producer and actions before release, and guards late collector disposal. Reviewed host-key, upload, notification and selected-terminal callback identity paths again. No merge conflict markers found in inspected changed files. The master/upstream baseline remains 0.1.13 (versionCode 38); the preview application ID and updater isolation remain unchanged.

Additional regression cases in this final continuation (not executed):
- Cross-session Lua claim release with healthy control and subsequent Agent event.
- Missing detach method abandons the old resume token.
- Removed program record cannot reappear from a pending status snapshot.
- Desktop takeover and later desktop release cannot restore the retired phone claim.
- Activity gate refuses a concurrent owner; stale owner destruction cannot release a replacement.

The regression suite now has 24 additional @Test methods relative to the previously CI-tested feature baseline, across five test files. This count is source inspection, not a test execution count or coverage percentage.

**Source review disposition: PASS FOR CI.** The previously documented source blockers have been addressed within the above scope. Allow the isolated preview workflow on the reviewed SHA (or a documentation-only descendant). Do not treat this as compiled or real-device acceptance. The ordinary task and process lifetime limitations remain unchanged.

## Verification still required after source review approval

Run core and Android unit tests and the isolated preview build; test multi-host direct, external/embedded Tailscale and SSH on devices, including notifications, Activity recreation, disconnect during ownership, and navigation while reconnecting. Verify remote release rather than assume the server has already detected a network partition. Android process death is not a supported monitoring lifetime.

References:
- https://www.superlogical.com/rex/docs/reference/api (session.bootstrap, session.attach, session.attach_all, session.view, session.list_blocks, session.disown_block, session.detach, client.key).
- https://www.superlogical.com/rex/docs/automate/server-api (the connected server can describe its own API and version-specific schemas).

## Acceptance policy

Only promote the exact reviewed code or a documentation-only descendant to the CI-enabled feature branch. A subsequent code change invalidates the source review of the changed paths. Compile/test/lint/package results and real-device acceptance remain independent gates. Do not submit an upstream PR or publish a release until verification is complete.

## CI failure follow-up (2026-12-01)

Run [46664004657](https://github.com/BoysGameStudio/rexpocket/actions/runs/46664004657) failed at :core:test on the first CI candidate. The actual JUnit XML report states:

> Method scriptedKeyRetirementReleasesClaimsInOtherSessionsWithoutClosingControl() should be void

The entire CloseOwnedPaneTest class failed initialization; its 24 regression methods did not execute. The earlier source review failed to catch Kotlin's inferred return type from the final StateFlow.first() expression. This supersedes any claim that those tests had been validated.

The fix in 27ae5305e765f72daecd7da0065f6413f5e41429 explicitly specifies Unit for all 31 coroutine tests in CloseOwnedPaneTest, TerminalCoordinatorTest and HostConnectionManagerTest. A fetched before/after comparison confirms only their return type annotations changed, with no production Kotlin changes, removed tests, or relaxed assertions. A local reduced Kotlin reproduction compiled to JVM 17 bytecode confirms the inferred method returns a State object and the explicitly typed method returns JVM void. This is a signature reproduction, not execution of the application's test suite.

The CI gate now checks the JUnit reports for six multi-host-related classes and rejects missing, skipped, initialization-error or failed cases; a local copy of the report checker was exercised with the actual failure XML and synthetic passing/skipped reports. The workflow prints detailed JUnit failures on errors and separates APK assembly from unit-test/lint verification. The production code review remains scoped to the unchanged source. A new CI run is necessary to validate actual compilation and execution; real-server and device acceptance still remain pending.
