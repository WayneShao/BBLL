# Window input helper regression

This is an isolated Java test project for the maintained helpers, not a reconstruction of BBLL's original source project. It exercises real Android 9 ListView focus/selection and touch-mode code through Robolectric 4.12.2. The device is Android 12; desktop tests do not establish physical temple behavior or ordinary-device Binder injection permissions.

`LocalKeys` replaces only the process/Binder key injection with dispatch to the real test content. One test attaches a synthetic right-temple device to a MotionEvent shadow. No test contacts an Android device or plays video. Production renderer/player code is outside this test project.

```powershell
# Gradle 8.14.1, JDK 24, Android SDK platform 35 were used locally.
gradle -p tests/focus focusCheck --no-daemon --console=plain
# On this machine, dependencies and SDK jars were already prepared locally:
gradle -p tests/focus focusCheck --offline --no-daemon --console=plain
```

Use `-PandroidJar=PATH_TO_ANDROID_JAR` if the platform jar is elsewhere. The default is the same D:/Android/Sdk location as the APK scripts. ASM is pinned to 9.8 to support the host JDK 24 class-file version. Dependencies use Maven Central/Google normally; an optional `_local/focus-maven` folder can supply previously cached artifacts. If `_local/robolectric-sdk` exists, it must contain Robolectric's Android 9 and Android 14 instrumented SDK jars; otherwise the normal Maven resolver applies.

Reports and build outputs stay under `_local/focus-tests`. `focusCheck` invokes JUnitCore directly, avoiding a Gradle 8.14.1 failure-mapper loop observed when an earlier test-environment setup exception had a circular cause chain.

`ModePersistenceTest` adds four cases for saved mouse/navigation modes, startup/resume/recreation without a chooser, fresh-install navigation default, and explicit settings selection/cancel. It replaces only the RayNeo device eligibility check; the real runtime window callbacks and settings dialog are exercised. Together with the eleven existing focus cases, the current suite contains fifteen tests. The test directly calls the settings dialog; the actual About-page button entry is also checked in generated Smali, not claimed as a physical UI test.

`TempleFocusContinuityTest` adds two protections for saved navigation focus versus transient touch focus and double-tap continuity. Default `focusCheck` now has 17 tests. See `docs/input-cause-2026-10-09.md` for the archived-candidate differential reproduction and its physical-device limits. Optional `-PfocusTest`, `-PhelperSources`, `-PhelperStubs` and `-PtestVariant` isolate comparisons; defaults still use the maintained production helpers.

The current input-repair suite runs 36 cases, including four TempleFocusContinuity scenarios and input ownership/menu/recovery checks. See docs/input-repair-2026-10-09.md; device behavior is accepted separately.
