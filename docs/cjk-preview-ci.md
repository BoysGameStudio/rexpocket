# CJK preview builds on GitHub

The [CJK preview workflow](../.github/workflows/cjk-preview.yml) builds the Android APK in GitHub Actions from the exact commit that triggered the run. It does not upload an APK built on a developer's computer.

## Run and download

Push a commit to `fix/cjk-terminal-font`, or open **Actions → CJK preview → Run workflow** and select **fix/cjk-terminal-font**. The workflow rejects any other branch before building. This matters because the fork's default branch can contain the workflow without containing the CJK app changes.

If Actions is disabled in the fork, enable it on the fork's Actions page first. Adding the YAML file alone does not enable disabled Actions. Manual dispatch is discoverable only after the workflow exists on the default branch. See GitHub's [workflow event documentation](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows).

After the build succeeds:

- The run summary links to `cjk-preview-<run-id>-<attempt>`. This Actions artifact is retained for 30 days, requires GitHub sign-in, and contains the APK, SHA-256 checksum, certificate fingerprint, source commit, and test totals. Unzip the bundle to install the APK.
- By default, a separate job publishes a **prerelease** named `cjk-preview-<run-id>-<attempt>`. Its APK can be downloaded from the fork's Releases page. It is not marked as the latest stable release.
- Manual runs can disable `publish_release` and retain only the Actions artifact.
- If publication fails, the release job fails and its summary links to the already uploaded build artifact. A successful build is not reported as a successful release.

The application ID is `me.leaver.rexpocket.cjkpreview`, the launcher label is **RexPocket**, and the build disables the upstream updater. It installs alongside the official app. The workflow checks the packaged application ID before uploading it. It produces an arm64 debug preview. On 2026-11-30 the reporting user confirmed that the first CI build substantially improved Chinese spacing on their device; this is visual feedback for their use case, not a complete device regression test. Select **LXGW Bright Code GB** in font settings.

### Application display name

`app/src/main/AndroidManifest.xml` uses `android:label="${appLabel}"`. The Gradle default config maps `appLabel` to `@string/app_name`, whose English and Chinese resources both say `RexPocket`. Preview builds inherit this short name. To change the displayed name in future, edit the `app_name` string resources. The APK filename and GitHub release title are configured separately in the workflow; neither controls the Android launcher label.

## Build and validation

The runner uses Ubuntu 24.04, Temurin JDK 17, the repository's Gradle wrapper, Android API 36, Build Tools 36.1.0, and NDK `28.2.13676358` (r28c). `ANDROID_NDK_HOME` is explicitly set, overriding any different NDK preinstalled on the runner. Android command-line tools are pinned to build `13114758` (19.0).

It runs the existing Gradle tasks without excluding native builds:

```sh
./gradlew --no-daemon --console=plain --max-workers=2 \
  :core:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug \
  -PcjkPreview=true
```

The application and Ghostty JNI libraries are compiled in the runner. Ghostty and Zig come from `native/ghostty/source.json`, with its checksums verified. The workflow fetches the official Ghostty third-party dependency list and checks every Zig package's pinned content hash. It fetches unpacked package directories to avoid Zig 0.17's extra-directory cache problem and uses `curl` for the initial downloads. It does not change dependency versions or disable TLS validation.

As in the upstream build, `app/libs/tailnet.aar` is taken from the checked-in repository. Other dependencies are resolved from the configured Maven repositories. This workflow does not rebuild Tailscale/Go or every third-party dependency from source.

Before upload, it verifies the APK signature, checks 16 KB ZIP alignment, runs `tools/check-16kb.sh` on all packaged arm64 libraries, and records SHA-256. Test and lint reports are uploaded separately for 14 days, including when the build fails. Tests needing external integration endpoints can be skipped by the existing test suite; `build-info.json` reports passes/failures/skips through the actual JUnit totals.

`build-info.json` records both the checked-out source SHA and workflow event SHA. The release tag targets that same source SHA. New CI builds are independent artifacts; their APK hashes are not expected to equal a previously built local APK.

## Preview signing

No signing secret is required for the first build. Without one, the job creates a temporary Android Debug keystore in `$RUNNER_TEMP/cjk-preview-android/debug.keystore`, sets `ANDROID_USER_HOME` to that directory, and removes the key when the job finishes. The artifact's README explicitly identifies this signing mode. Each run can use a different certificate, so Android may reject an in-place update of an older preview. Uninstalling the older preview removes its app data; the official app uses a different package and is separate.

For a stable preview certificate across runs, optionally configure the repository Actions secret **CJK_PREVIEW_KEYSTORE_BASE64**. Its value must encode a dedicated Android debug-format keystore with:

| Setting | Required value |
|---|---|
| Key alias | `androiddebugkey` |
| Store password | `android` |
| Key password | `android` |

The standard passwords are not the protection for this key: keep the keystore itself private. Use a dedicated preview key, not the official release signing key. The secret is supplied only to the preparation step, decoded through the process environment into the runner's temporary Android user directory, and never printed. Invalid input fails the build rather than silently changing identity.

Only Gradle dependencies are cached. The temporary Android user directory and private keystore are neither cached nor uploaded. The published `signature.txt` contains the public signing certificate fingerprint, not the private key. Keeping or changing the optional secret determines whether future previews retain the same signing identity.

## Permissions and initial setup

The build job has `contents: read`. Only the publication job receives `contents: write`; it uses the run's automatic `GITHUB_TOKEN`. No personal access token, signing secret, or additional service account is required for a first build.

Keep this workflow and this document identical on the default branch and `fix/cjk-terminal-font`. For the initial setup, add only these two files to the fork's default branch, then add the same files to the fix branch. The default-branch push does not trigger this workflow; the fix-branch push does. Application code need not be merged into the default branch.

This ordering also avoids GitHub's restriction on creating a release whose target introduces workflow changes relative to the default branch. The automatic token cannot receive `Workflows: write`. If the workflow files diverge, publication can fail with 403/404 even though the build and artifact upload succeeded. See the official [Create a release API](https://docs.github.com/en/rest/releases/releases#create-a-release), [token permissions](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax#permissions), and [fork workflow behavior](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflows-in-forked-repositories).

Adding or updating workflow files through a repository connection still requires that connection's workflow-write permission. The YAML does not grant that permission or change the fork's Actions settings.

## Action pins

These full commit pins were resolved from the maintainers' release APIs and tag refs on 2026-11-30. Update a version comment and its SHA together after reviewing the corresponding release.

| Action | Release | Commit SHA |
|---|---|---|
| `actions/checkout` | [v7.0.1](https://github.com/actions/checkout/releases/tag/v7.0.1) | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| `actions/setup-java` | [v6.3.0](https://github.com/actions/setup-java/releases/tag/v6.3.0) | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
| `android-actions/setup-android` | [v4.0.4](https://github.com/android-actions/setup-android/releases/tag/v4.0.4) | `be39fa834029ff78f1a44aa3bb0819b8fc2bd8fd` |
| `actions/upload-artifact` | [v7.0.2](https://github.com/actions/upload-artifact/releases/tag/v7.0.2) | `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |
| `actions/download-artifact` | [v8.0.2](https://github.com/actions/download-artifact/releases/tag/v8.0.2) | `9000827ccba6bdab643e8b6fd33ac0654aef8333` |
