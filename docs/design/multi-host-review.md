# Multi-host review record — HOLD (2026-12-01)

## Scope and build gate

- Previously CI-tested feature baseline: `257f496eb98806c78b75ac08b1d853563930dd89`.
- Upstream inspected: `leizhiyuan/rexpocket@1e6fae17c35f32242ebf3151551372a89088a959` (0.1.13 baseline).
- Code candidate reviewed: `de09b66c8e450a289466fd85bedf52690843de27`.
- Changes remain on `review/multi-host-monitoring`, which does not trigger the feature branch's CI.
- **No promotion, compilation, test execution, or APK build of this candidate has been authorized.** The green CI result of the earlier feature baseline does not cover it.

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

## Residual pre-build review blockers (narrowed)

1. **Cross-session server scripting:** the current key path marks the target session dirty. Rex Lua bindings can execute layout operations outside that session, including changing attachment state. Establish a bounded way to account for all claims of this client in such cases, or explicitly restrict and justify the supported scripting scope. Do not claim a global server-side single-owner invariant for arbitrary Lua until this is addressed.
2. **Process-wide owner lifetime:** the teardown barrier covers reopening after the previous ViewModel's onCleared, not two simultaneously alive Activity owners. Verify/enforce a single owner before starting control connections and the embedded tailnet; do not assume singleTop alone excludes another Activity instance.
3. **Final review of those changes and supported server versions:** the current public Rex docs establish snapshot, disown and failed-bootstrap semantics, but the application's supported API revision and real-server method behavior still need compatibility review. No Kotlin compile or test run has occurred in this review.

## Verification still required after source review approval

Run core and Android unit tests and the isolated preview build; test multi-host direct, external/embedded Tailscale and SSH on devices, including notifications, Activity recreation, disconnect during ownership, and navigation while reconnecting. Verify remote release rather than assume the server has already detected a network partition. Android process death is not a supported monitoring lifetime.

References:
- https://www.superlogical.com/rex/docs/reference/api (session.bootstrap, session.attach, session.attach_all, session.view, session.list_blocks, session.disown_block, session.detach, client.key).
- https://www.superlogical.com/rex/docs/automate/server-api (the connected server can describe its own API and version-specific schemas).

## Acceptance policy

Close the residual source-review blockers, then repeat the review of the exact candidate SHA before the first build/test run. Any subsequent code change invalidates the review of the changed paths. Static review, compiled tests, and real-device acceptance are separate gates. Do not submit an upstream PR until the feature is verified.
