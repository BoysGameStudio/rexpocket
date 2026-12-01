# Multi-host review record — HOLD (2026-12-01)

## Scope and build gate

- Previously CI-tested feature baseline: `257f496eb98806c78b75ac08b1d853563930dd89`.
- Upstream inspected: `leizhiyuan/rexpocket@1e6fae17c35f32242ebf3151551372a89088a959` (0.1.13 baseline).
- Candidate code: `1a70c1ffd90c96d9febdf0ff8e2ae06892f07dd4`.
- Changes are isolated on `review/multi-host-monitoring`. No promotion or build of this candidate has been authorized by this review.
- The green CI result of the earlier feature baseline does **not** cover this candidate.

## Static review and corrections

| Area | Correction in candidate |
| --- | --- |
| Terminal transition | Explicit cancellation/join of terminal jobs independent of Compose disposal; predecessor retirement barriers survive rapid replacement. |
| Identity | Captured host/session/block/epoch for pane operations; atomic selected-terminal UI snapshot; stale connection object cannot publish host state. |
| Ownership | Tentative claims tracked before RPC; bounded disown retries; distinguish ambiguous bad_request from verified absent blocks; abandon uncertain control client and its resume token. |
| Input | Retire input generations, reject replay across control clients, bound acknowledgement wait, abort uncertain connections, reject input outside Live. |
| Upload | Attempt-specific identity/file cleanup; do not retry uncertain transfer; retain upload outcome through temporary control loss. |
| Connection management | Per-host registry, replacement teardown chain, bounded simultaneous handshakes, view concurrency cap, jitter and staggered recovery; serialize embedded Tailscale changes. |
| Monitoring | Explicit event overflow recovery; compare bootstrap response sequence with buffered event sequence; prune obsolete pane status, distinguish incomplete refresh. |
| Notification | Host-qualified notifications and navigation tokens; clear/revoke stale targets without affecting other hosts. |

## Regression cases added (source only, NOT executed)

- HostConnectionManager: old publication rejected after replacement; delete/re-add waits for teardown.
- TerminalCoordinator: independent retirement; rapid replacements preserve predecessor release; late collector cannot remove replacement; opening/actions cancelled before release.
- PocketSession/FakeRex: retired queued input rejected while healthy control stays connected; unconfirmed disown does not reuse the old resume token; bootstrap drops stale buffered events and applies newer events received before the reply.
- AttentionLedger: partial snapshot must not settle/re-raise existing requests; token revocation isolated by host.

## Remaining pre-build review blockers

1. The bootstrap sequence fix does not by itself establish full ordering for subsequent session.attach snapshots and concurrent session.view refreshes. Review snapshot/event interleavings, including a destroyed session and a late view reply. The official contract also requires applying only events with sequence greater than the attach response.
2. Verify all ownership-affecting operations, especially a cancelled or timed-out layout mutation and server-implicit ownership, cannot leave an untracked claim. Remote release after a transport loss depends on Rex detecting that loss; the client must not report unconfirmed release as acknowledged.
3. Re-check the Android Activity/ViewModel/foreground-service handoffs, foreground return while a control reconnect is in progress, and terminal stream restart with an initially absent view. A process that Android terminates is outside the supported monitoring lifetime.
4. Review full application call sites after the coordinator and UI snapshot API changes, including stale callbacks for file picker/keyboard, as well as status refresh behavior and disconnect/delete/credential edits.
5. Re-check upstream compatibility and the final diff before promotion. No Kotlin compilation or new test execution has occurred in this review; written test cases are not passing results.

References: https://www.superlogical.com/rex/docs/reference/api (session.bootstrap, session.attach, session.list_blocks, session.detach, session.view).

## Acceptance policy

Resolve the pre-build blockers and repeat the static/protocol review on the exact candidate SHA. Only then authorize the first build/test run, using the isolated preview variant. Any subsequent code change invalidates the review of the changed paths and requires another review. The review is distinct from compiled/unit-test/device acceptance: a successful source review is not evidence that the app compiles or works on a phone. Do not open an upstream PR until the feature is verified.
