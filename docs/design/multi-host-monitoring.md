# Persistent multi-host monitoring

This branch changes the client connection lifetime, not the Rex server protocol.
All saved hosts start independent PocketSession control connections, including hosts
that were never selected. Disconnecting a host persists an opt-out until it is
connected again. A host failure does not intentionally stop another host.

## Invariants

- Each host owns its PocketSession, SSH tunnel, ready signal, control/reconnect jobs,
  state collector, tailnet path and attention ledger.
- The shared built-in Tailscale node is not duplicated. Changing the tailnet mode
  restarts the affected tailnet hosts, not unrelated direct hosts.
- Home reads state from the host's ID; the eye and search see all live hosts.
  Disconnected hosts show cached session lists, not cached live Agent status.
- Terminal selection is separate from monitoring. Navigation epochs guard callbacks
  and the terminal coordinator explicitly retires streams and actions, waits for
  predecessor cleanup, and then permits the next terminal. A transient release
  failure is retried; if release cannot be confirmed, the affected control client
  is abandoned without reusing its reconnect token. This is a fail-closed client
  policy, not a guarantee about when the remote server detects transport loss.
  After forwarded keys that may execute Lua, a bounded server-wide session cleanup
  retires this client's extra attachments and claims; an unsupported or failed
  sweep falls back to a fresh control client. Independently running server scripts
  are outside this client's ownership guarantee.
- A process-local Activity admission gate and a prior-owner teardown barrier
  prevent a second Activity from starting a second set of host connections.
- Background alerts retain all monitored control connections with the existing
  foreground service while the Android process remains alive. Android may still
  terminate the process, and force-stop is not supported as a monitoring state.

## Pre-build review gate

The `review/multi-host-monitoring` branch is intentionally excluded from automatic
preview builds. Do not promote it to the CI-enabled feature branch until the
static/protocol review is accepted for the exact candidate code. See [the review record](multi-host-review.md).

## Test commands (after the review gate is accepted)

```sh
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
```

The core regression test starts two independent mock Rex servers using the same
session and block IDs, checks that non-interactive status updates stay isolated,
switches terminal ownership, retries a transient disown failure, checks control
connection counts, and stops one server's client without stopping the other.

## Device acceptance checks (not yet verified)

1. Configure at least three hosts and confirm all reachable hosts become Online.
2. Open a pane on A, return to Home, then open B and C. Confirm the other
   hosts remain Online and their Session/Tab/Agent updates remain visible.
3. Rapidly switch hosts and send input, including a pending keyboard batch, resize,
   Take over, an open session request, and a file picker. No action may target an
   unrelated host. Old panes must not remain held at the phone's size.
4. Shut down a server; its reconnect state must not disturb other hosts. Verify
   per-host retry, disconnect, deletion, edit, and persisted monitoring opt-out.
5. Repeat on direct LAN, external Tailscale, embedded Tailscale and SSH.
   Confirm and reject SSH host keys independently.
6. Enable Background alerts, leave the app, trigger blocked/error states on
   different hosts, and verify independent notifications and navigation.
7. Measure the battery, reconnect traffic and memory cost on a real Android
   device with several connected hosts. No device performance claim is made here.

The existing foreground-service lifetime, notification permission and server
event contract still apply. This is not a promise of monitoring after Android
kills the process. The normal debug APK uses a debug signing key and may not
install over an official signed APK.

## Install the isolated Android preview

CI builds with `-PmultiHostPreview=true` and verifies the application ID is
`me.leaver.rexpocket.multihostpreview`. Install `RexPocket-MultiHost-Preview.apk`
with `adb install -r RexPocket-MultiHost-Preview.apk`. The app is labeled
RexPocket Multi-host. It is separate from the official package, and has its own
host settings, SSH credentials and Tailscale registration. The upstream updater
is disabled for this preview. The source baseline is upstream 0.1.13 (version code 38). The independent
application ID is intentional for side-by-side testing, not a workaround for an
outdated source baseline. Do not uninstall the official app to install the preview. CI uses a debug
signing key, which may change between runners; updating an already installed
preview requires the same certificate (or reinstalling only that preview after
saving its configuration). This does not alter official release versioning.
