# Repository Guidelines

## Active Stop: RenderNode Branch Archived (2026-09-13)

The user reports that tapping playback in the 994af62b trial immediately rebooted the glasses during their manual trial, with no assistant playback/test activity running. Archive this branch and existing evidence; do not continue experiments or recommend it to myDV. The exact native/system cause remains unknown.

ROLLBACK COMPLETED at 2026-09-13 00:27 +08:00, only after the user explicitly said the reboot was complete. The same RayNeo identity was verified, then `BBLL-RayNeo-com.wayneshao.bbll-1.5.2.apk` was installed once and the device APK SHA-256 verified as `954a355f31d0a9f4350845d860ab9670be29925902a3257b3c59956142e863bc`. No data clearing, launch, playback, tests, or reboot followed. Device work has ended. Do not reinstall or resume this archived experiment. This instruction supersedes the historical installation updates below. See `docs/rendernode-incident-2026-09-13.md`.

## Project Structure & Module Organization
`apktool_out/` is the main editable apktool tree: update `AndroidManifest.xml`, `res/`, and `smali*/` here when patching the app. `apktool_mod/` and `apktool_out_phone_base/` are comparison baselines for alternate device variants; sync between them deliberately, not by accident. `decompiled/sources/` and `extracted/` are reference outputs from decompilation and APK extraction, so treat them as read-only lookup material. Hand-written helper classes are staged in `build_tmp/com/xx/blbl/...`, with a few top-level Java copies kept for quick iteration.

## Build, Test, and Development Commands
Use the toolchain directly; no wrapper scripts are checked in.

- `jadx -d decompiled BBLL1.5.2.apk` refreshes Java reference sources.
- `apktool d -f BBLL1.5.2.apk -o apktool_out` regenerates the editable manifest, resources, and smali tree.
- `apktool b apktool_out -o BBLL_x3pro.apk` rebuilds the modified APK.
- `apksigner sign --ks debug.keystore --out BBLL_x3pro-signed.apk BBLL_x3pro.apk` signs a local test build.
- `adb install -r BBLL_x3pro-signed.apk` deploys the build to a connected device.

## Coding Style & Naming Conventions
Follow the existing Java style: 4-space indentation, same-line braces, PascalCase class names, camelCase methods and fields, and `UPPER_SNAKE_CASE` constants. Keep new classes in the `com.xx.blbl` namespace, usually under `com.xx.blbl.ui.view` for UI helpers. Prefer small focused utility classes over broad rewrites, and comment only where device-specific behavior is non-obvious, such as mirrored `640x480` eye layouts or gesture translation.

## Testing Guidelines
There is no checked-in unit or instrumentation suite. Validate changes by rebuilding, signing, installing, and smoke-testing on target hardware. For UI and input patches, verify mirrored rendering, focus navigation, swipe/click/back mapping, and overlay/toast cleanup. If a change touches networking or cookies, confirm login and request flow manually.

## Commit & Pull Request Guidelines
This workspace snapshot does not include a `.git` directory, so there is no local history to mine for conventions. Use short imperative commit titles with a scope prefix, for example `x3: fix mirrored overlay focus`. Pull requests should state the base APK used, the directories touched, the rebuild/sign commands run, and the device tested. Include screenshots for HUD, overlay, or layout changes.

## Security & Configuration Tips
Use `debug.keystore` for local signing only. Do not commit production keys, session cookies, or extra signed release APKs unless the change explicitly requires new test artifacts.


## Current Maintenance Project (2026-09-09)
The earlier snapshot notes describe the imported workspace. Git now exists on `rayneo/x3-pro`, with the private maintenance remote `WayneShao/BBLL-RayNeo`. This is an APK patch project, not an official source fork.

Use `python scripts/build.py` to reconstruct from the pinned `bbll_cursor_v4_signed.apk`; use `--noop` for reconstruction-only verification. Do not decode over a maintained tree. Versioned helper sources are under `src/main/java/com/xx/blbl/rayneo/`, and guarded Smali transformations are in `patches/apply.py`. The generated current patches are also synchronized to local `apktool_out/`; alternate baselines remain unchanged.

Only use an explicitly confirmed RayNeo transport for device commands. Device work was stopped at the user's request after the current installation; continue local work until further device testing is requested. No test dialogs or key-probe classes are included in the delivery APK. Mouse means the free pointer; cursor/navigation means the focused item. Physical navigation was reported basically usable; the last mouse-visibility guard remains unconfirmed on hardware.

See README.md and docs/validation-2026-09-09.md for current artifact identities and limitations. Keep APKs, extracted trees, signing material and raw device/user logs local and ignored.

## Hardware Mirror Maintenance (2026-09-13)

STOP UPDATE: The user reported a device reboot during confirmation testing and explicitly stopped further experimentation. The same device was reconnected, its uptime reset was confirmed, and the compatible pre-change 954a APK was reinstalled and hash-verified with no PID afterward. Do not resume device work without a new request. The RenderNode branch remains an unaccepted experiment; its short CPU improvement does not establish stability. See the latest validation document.

LATEST TRIAL UPDATE: After that rollback, the user explicitly requested a new trial build and one installation for their own use. Rebuilt from f7e4836, yielding the identical SHA-256 `994af62b4fd63d7dabbce18b8db6bdb5d95c883bc1e26f20a797781d61f010ad`; installed once over 954a and verified the device APK hash. No launch, playback, instrumentation, settings change or reboot was performed in this delivery. The device now has the trial, not 954a. Do not resume automated device testing. Local delivery is `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-RenderNode-trial.apk`; delivery receipt is `_local/build/20260913T001934339493-patched/trial-delivery.json`.

The current branch is `rayneo/hardware-mirror`, output package `com.wayneshao.bbll`; Java component names remain `com.xx.blbl`. The compatible pre-change rollback is `BBLL-RayNeo-com.wayneshao.bbll-1.5.2.apk` (SHA-256 `954a355f31d0a9f4350845d860ab9670be29925902a3257b3c59956142e863bc`). Do not install the old-package input as a data-preserving rollback.

The user subsequently authorized current rendering/device comparisons. SurfaceControl reflection was denied by the current ordinary-process hidden-API policy; native mirror permissions and hierarchy mirroring were not reached. Production uses public RenderNode single recording/replay of the existing MirrorLayout and window content. TextureView, original player, danmaku and input remain in their existing tree. Do not resume deferred OES work without new scope.

Read `docs/hardware-mirror.md` and `docs/validation-2026-09-13.md` for current evidence. `hardware_mirror` is captured for each root lifetime; change only before Activity creation, with process stop between A/B runs. Use `scripts/run_hardware_probe.py` for bounded same-device tests; every short playback test ends by force-stopping only the target package and checking PID absence. Diagnostic probes and fixture code belong only to optional diagnostic/test APKs. Real subtitles/network flows and physical temple behavior must retain their own validation status.
