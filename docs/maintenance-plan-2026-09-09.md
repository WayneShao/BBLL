# BBLL X3 Pro maintenance plan

Goal: preserve the installed cursor-v4 application and restore reproducible APK maintenance, independent-window stereo output, and input/lifecycle correctness.

This is an APK patch project, not a recovered official source project. The user's detailed task supplies design approval and authorizes local builds, compatible target installation, and maintenance-repository creation/push. Routine checkpoints do not require another approval round.

## Verified starting point

- Installed `com.xx.blbl`, 1.5.2 / 126, equals `bbll_cursor_v4_signed.apk` byte for byte: `dcbd88426a675fbf6a4d40dfdfc40422c3a90c8a4bb453a696f3496da9910635`.
- Android API 32, ARGF20 / MercuryLiteXR, 1280 x 480 at density 160. User 0. LAN transport and USB identify the same serial.
- No Git repository or existing BBLL repository found under the current gh account.
- MainActivity is in classes.dex. Handwritten MirrorLayout/InAppToast are in classes2.dex. Imported RayneoMirrorHelper and bridge classes are in classes3.dex.
- Root XML uses MirrorLayout. MyPlayerView explicitly creates TextureView. The legacy helper also captures the left view tree/TextureView and displays a bitmap on the right. Preserve this working media path in this maintenance round.
- Existing MainActivity retains the original userAgree prompt branch. Old auto-agree documentation does not describe the current file.
- Current cursor click deadline is 220 ms but double-click recognition is 320 ms. Cancellation and window ownership need correction.
- AppCompat dialogs derive from androidx.appcompat.app.B. Player settings use a distinct PopupWindow. Neither is covered by the Activity layout.

## Work and verification

- [x] Inventory and archive existing APKs, three editable/comparison trees, Java helpers and scripts. Save individual hashes, archive hash, and a separate private signing backup under `_local/rollback/20260909T151542`.
- [x] Rebuild the untouched current tree with apktool 2.10.0. Confirm every common APK entry, including all three DEX, binary Manifest and resources.arsc, equals the installed input.
- [ ] Build a script with input/tool hashes, guarded method edits, duplicate-class rejection, deterministic regeneration, ZIP-entry comparison, zipalign and existing-certificate checks. Default delivery replaces only changed DEX in the saved APK.
- [ ] Align/sign/install a no-op build and recheck the core home/settings/video flow.
- [ ] Add independent Java window/input helpers with no business dependencies. Keep real DecorView attached to WindowManager; move its public content into one stereo container. Retain original callbacks, back/cancel and selected state.
- [ ] Hook the exact shared Dialog show boundary and the player's PopupWindow creation/update boundary. Verify window sizing, right-eye input, repeated show/dismiss and cancellation.
- [ ] Use a per-window gesture state machine with one timer, consistent double-click deadline, cancellation on movement/cancel/focus loss/detach, cloned mapped events, and original unhandled-event fallback. Preserve cursor navigation and the existing main renderer.
- [ ] Audit storage call sites and current permission state. Only add recovery behavior for file flows actually present in BBLL; do not add an unrelated file browser or blanket storage grant.
- [ ] Test helpers at the appropriate boundary (pure Java gesture tests, patch/build guards, and an optional same-signature device instrumentation harness). Record device UI and actual playback separately from physical temple/controller operation.
- [ ] Preserve approved inputs locally; initialize a maintenance branch/repository with helper source, patch/build/validation scripts and sanitized evidence. Commit/push, verify remote commit, deliver APK identity/hash and rollback instructions.

## Deliberate boundaries

No new business features, app migration, network changes, automatic consent changes, global display configuration, private WindowManager reflection, second business tree/player, uninstall/clear-data, reboot, or system replacement. The original APK and historical mod remain identification/reference material. Physical temple and controller operation must be reported as unverified without a person operating them. System IME/settings and protected/independent Surface content have separate boundaries.
