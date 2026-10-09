# Repository Guidelines

## Latest Skill Delivery (2026-10-09)

Continue on `rayneo/input-dialog-fix`, integrated into `rayneo/x3-pro`. Latest skill maintenance adds per-window two-finger MENU, delayed tap/item ownership (including a guarded RecyclerView bind epoch), bounded post-navigation recovery, SDK dialog coverage, and active-window messages. Startup still silently restores the saved mouse/navigation choice; only Settings opens the chooser. Existing player/renderer remains intact; RenderNode stays archived.

Delivered `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-skill-20261009.apk`, SHA-256 `39c75c905fbe21dd5dd937c1be38b136686f66eec67b86f87327e7d76ec11a07`. One compatible preserve-data installation on the verified same RayNeo; device APK hash matched and boot ID unchanged. No launch, playback or instrumentation. Stop device work until new direction. User objected to scope expansion: do not add more SDK/framework work or broaden another input fix without first identifying that extra scope.

41 desktop Android widget tests, four pure-Java gesture groups and 9 Python guards passed. Relative to remembered-mode ffe7 only classes.dex/classes3.dex change; 1045 other payload entries retained. Desktop Binder injection is shadowed, so physical gestures, optical output and actual per-page MENU handling remain pending. See docs/validation-2026-10-09.md and docs/build-report-current.json. Rollback remains remembered-mode ffe7 and commit878abb5; not the archived renderer APK.


## Current Mode Memory Delivery (2026-09-17)

Continue on `rayneo/input-dialog-fix`, integrated into `rayneo/x3-pro`. The user requested re-reading the updated RayNeo skill, removing only the startup mode chooser, persisting the last choice, and keeping the settings entry; then explicitly requested installation. RayNeoRuntime no longer calls offerMode from focus/layout; the method and field are removed. Saved `rayneo_adaptation/television` false/true remain mouse/navigation; absent preference defaults to navigation without writing a value. Settings choice/cancel remains intact.

Delivered `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-remembered-mode.apk`, SHA-256 `ffe7eda310f04e3fff13bf543957382d5802d7d9c2b44fb15bb66c6a28217fc6`. One compatible installation on the verified same RayNeo at 2026-09-17 01:09 +08:00; installed hash verified. No app launch, playback or instrumentation. Stop device work until new direction. Relative to b5e2 input recovery only classes3.dex changed. Fifteen desktop widget tests and eight APK guards passed.

Read `docs/validation-2026-09-17-mode-memory.md` for the honest existing-adaptation audit: no complete post-navigation recovery loop, limited ListView reorder recovery, unbound tap-confirm delay, empty-target BACK issue, and AppCenter platform-dialog coverage gap remain. Do not describe all input/windows as fully accepted. RenderNode stays archived; this change does not alter WindowInput, NavigationFocus, player or renderer. Prior delivery records below are historical.

## Current Input Recovery Maintenance (2026-09-13)

Work from `rayneo/input-dialog-fix`, based on the pre-RenderNode backup; an unchanged rebuild reproduced the installed stable APK hash `954a355f31d0a9f4350845d860ab9670be29925902a3257b3c59956142e863bc`. Output package is `com.wayneshao.bbll`; class namespace remains `com.xx.blbl`. The RenderNode branch is archived under `archive/rayneo-rendernode-20260913` after the user reported whole-device reboot on manual playback. Do not reintroduce it.

The current request is intermittent lost navigation selection in startup/settings dialogs. Maintain per-window `NavigationFocus` plus pending key target ownership. Preserve valid selection and original single/double-tap behavior. Do not replace original app listeners, renderer, player, mouse mode or external device handling.

User requires minimal device operations. A baseline UI-only instrumentation attempt stopped before focus tests because its dialog never acquired usable window focus; a later window query timed out. The app was force-stopped and this did not establish the cause. Continue desktop helper regression and guarded APK checks; avoid repeated device experiments and all automatic playback. Distinguish desktop Android widget tests from physical glasses acceptance. See `docs/validation-2026-09-13-input.md`.

Delivery completed 2026-09-13 01:27 +08:00: installed the input-only fix once, verified device APK SHA-256 `b5e2d324dceaa6ba50179f8dad5c7fdeb6815ef6e677b5ec1e27aa15b489d44d`, did not launch or test afterward. Eleven desktop Android-widget regressions and eight Python APK guards passed. Relative to stable954a only classes3.dex changes. Stop device work until new user direction; do not mistake this package for the archived renderer trial.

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
