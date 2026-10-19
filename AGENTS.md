# Repository Guidelines

## Keyboard Gesture Candidate (2026-10-19)

User specified keyboard-window-only two-finger gestures: hold then release records
and submits dictation; direct up-swipe clears the whole editor/preedit; hold then
up-swipe cancels only that dictation, preserving existing text. All other windows
retain the host's two-finger MENU behavior. WindowInput/NavigationFocus/player are unchanged.

Installed once with data preserved: `BBLL-RayNeo-com.wayneshao.bbll-1.5.2-embedded-input-gestures-20261019.apk`,
SHA-256 `ba624c5c875d6c9a32b2dc21347980e75b76cafe3d1307d3dfab1b12f6941200`.
Installed bytes matched and boot ID was unchanged. No automatic launch/playback after this install.
68 desktop widget checks and 13 Python guards passed. Physical gestures, native
dictation and optical output remain unverified. Earlier real search-field invocation
was not successfully demonstrated; do not mark the keyboard fully usable.
Reference source remains isolated on `rayneo/in-app-keyboard`; aa132 is the accepted rollback.

## Embedded Input Preview (2026-10-16, this branch only)

User narrowed the feature to replacing original system-IME interactions only;
keep the original T9/simple keyboard and search suggestions. The independent
`src/embedded-input/` module owns its dual-eye window/rendering and input engines;
BBLL provides guarded request hooks and existing physical-input routing only.
Do not change WindowInput/NavigationFocus/player/renderer for this feature.

Candidate SHA-256 `fafc14c2014ca0489e4a4376b90fdf5580eef87d47954b56686b705eb3aa3d14`,
`BBLL-RayNeo-com.wayneshao.bbll-1.5.2-embedded-input-preview-20261016.apk`:
46 desktop widget checks, 13 Python guards, build/sign/alignment passed.
User powered off the glasses and requested only the compiled APK path. Stop
device work; no installation/runtime/physical acceptance occurred. Native Rime,
offline speech, real login HTML and temple operation remain pending. Keep this
on `rayneo/in-app-keyboard`; aa132 below stays the accepted baseline/rollback.
Never register/switch a system IME or resume the archived reboot experiments.

## Current Input Repair Delivery (2026-10-09)

User explicitly required fixing code, rebuilding and installing after the local diagnosis. Current repaired input package is aa132e5c327b7058ea18e52826abb378254b8ed19f14e4d56d656d36be5cce31, BBLL-RayNeo-com.wayneshao.bbll-1.5.2-input-repair-20261009.apk. It was rebuilt as an input-only repair: touch-mode saved focus first, content validation separate from transient focus validation, compare focus after restoration, preserve double-tap continuity, and accept UP for a new sequence after cancelling stale state. Input menu/recovery protections remain; SDK/messages/runtime/dialog/player/renderer changes from39c are excluded.

36 desktop widget checks and8 APK guards passed. One preserve-data installation succeeded with matching device APK hash and unchanged boot ID. User physically confirmed selecting/opening a video and double-tap back both work in this artifact. Short cyttsp5_mt/key/focus trace supports that session; other windows/mouse/two-finger MENU remain separately unverified. See docs/input-repair-2026-10-09.md. No automatic playback. Trace capture ended and original log property restored; target app was closed after the test. Stop device work pending new direction. Source/table comparison alone is not hardware acceptance. The archived39c package is still rejected; this user-authorized corrected implementation is a distinct artifact. Stop scope expansion and keep any subsequent work focused on observed input failures.


## Rejected Latest-Skill Candidate / Restored Baseline (2026-10-09)

Current device and maintained implementation are restored to remembered-mode ffe7eda310f04e3fff13bf543957382d5802d7d9c2b44fb15bb66c6a28217fc6 (source baseline878abb5). User reported the 39c75c candidate made physical navigation completely wrong. One preserve-data rollback install succeeded; installed SHA matched and boot ID remained unchanged. No launch after rollback. Stop device operations pending new direction.

The entire change60cad9d was reverted, not partly retained. Its 41 desktop tests and build/install success do not establish physical acceptance. Candidate APK/source are quarantined under _local/archive/skill-20261009-input-regression and tag archive/rayneo-skill-20261009-input-regression. Do not reinstall it or merge its input logic back. The old RenderNode quarantine remains separate.

User objected to scope expansion and delay. Keep subsequent fixes narrowly scoped; do not combine input maintenance with SDK dialogs/message-system rewrites. Global-layout focus recovery and strict mid-gesture owner checks are code-level suspects only; captured log had no useful input trace, so root cause is not established. See docs/incident-2026-10-09-input-regression.md.


## Narrow Regression Investigation (2026-10-09, after rollback)

User asked to continue. Local differential tests now reproduce wrong tab confirmation and missing double-tap BACK on60cad9d while restored baseline passes. Restoring only touch-mode saved-focus priority fixes confirmation; diagnostic omission of pre-restoration owner cancellation additionally fixes BACK. This is a conditional local reproduction, not proof of the exact physical BBLL focus transition. See docs/input-cause-2026-10-09.md and TempleFocusContinuityTest.

Production src/patches/scripts/config still equal878abb5. Only regression tests and diagnosis were added; no APK rebuilt/installed and no device commands in this follow-up. Keep old input semantics. Diagnostic ablation is not a proposed production fix; do not merge quarantined logic. Next behavioral change must preserve these two regressions and remain narrowly scoped.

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
