package com.xx.blbl.rayneo.tests;

import android.app.Activity;
import android.app.Dialog;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** In-process tests of the real MyPlayerView / AkDanmaku tree and optional local video. */
public final class HardwareMirrorTests extends Instrumentation {
    private static final String TAG = "BBLLHardwareTest";
    private static final String MAIN = "com.xx.blbl.ui.MainActivity";
    private static final String PREFS = "rayneo_adaptation";
    private static final String KEY = "hardware_mirror";
    private static final String[] TEXTS = {"ROLL 001", "TOP 002", "BOTTOM 003"};
    private final StringBuilder report = new StringBuilder();
    private Bundle args;
    private volatile Activity activity;
    private boolean hardware, probing;
    private boolean video;
    private int seconds;
    private SharedPreferences preferences;
    private Object previousPreference;
    private boolean hadPreference, preferenceSaved;
    private ActivityMonitor monitor;
    private ViewGroup sourceRoot;
    private View previousFocus;
    private boolean keptScreenOn;
    private Scene scene;
    private View playerView, danmakuView;
    private Object dmPlayer, engine, renderSystem;
    private Semaphore schedulingSemaphore;
    private Thread actionThread;
    private Method recordingsMethod, softwareMethod;
    private Field renderResultField;
    private DrawStepProbe probe;
    private FrameSteps frameSteps;
    private File fixture;
    private Object videoPlayer, videoCounters;
    private long renderedStart;
    private long recordingStart, softwareStart, runStart, runEnd;
    private volatile String drawFailure;

    @Override public void onCreate(Bundle arguments) {
        args = arguments == null ? new Bundle() : arguments;
        start();
    }

    @Override public void callActivityOnResume(Activity value) {
        super.callActivityOnResume(value);
        if (MAIN.equals(value.getClass().getName())) activity = value;
    }

    @Override public void onStart() {
        int resultCode = Activity.RESULT_OK;
        try {
            String mode = args.getString("mode", "danmaku");
            require("danmaku".equals(mode) || "video".equals(mode), "mode must be danmaku or video");
            video = "video".equals(mode);
            hardware = Boolean.parseBoolean(args.getString("hardware", "true"));
            probing = Boolean.parseBoolean(args.getString("probe", "true"));
            seconds = Math.max(1, Math.min(20, Integer.parseInt(args.getString("seconds", "8"))));
            preparePreference();
            if (video) copyFixture();
            launch();
            await("test scene layout", 5000, () -> {
                if (scene == null) createScene();
                return scene.getWidth() > 0 && scene.getHeight() > 0
                        && playerView.getWidth() > 0 && playerView.getHeight() > 0;
            });
            main(this::initializeDanmaku);
            await("three actual render-result texts", 6000, this::hasTestTexts);
            note("PASS actual AkDanmaku RenderSystem contains all three fixture texts");
            verifyTimeline();
            if (video) {
                main(this::initializeVideo);
                await("video ready with decoded first frame", 15000, this::videoReady);
                verifyVideoTimeline();
                main(() -> {
                    invoke(videoPlayer, "m", new Class<?>[]{int.class, long.class}, 0, 0L);
                    invoke(playerView, "seekDmTo", new Class<?>[]{long.class}, 0L);
                    invoke(videoPlayer, "l");
                    invoke(playerView, "startDm");
                });
                await("video ready after test seek", 10000, this::videoReady);
                SystemClock.sleep(2000);
                main(() -> {
                    require(videoReady(), "video remains ready after two-second warmup");
                    require(videoDuration() - videoPosition() >= seconds * 1000L + 500L,
                            "local video has enough remaining duration for sample");
                    reportVideo("WARMUP");
                });
            }
            settleModeDialog();
            main(() -> {
                invoke(playerView, "seekDmTo", new Class<?>[]{long.class}, video ? videoPosition() : 0L);
                invoke(playerView, "startDm");
                scene.resetCounts();
                if (probe != null) probe.calls.set(0L);
                recordingStart = recordings();
                softwareStart = softwareRecordings();
                runStart = SystemClock.elapsedRealtime();
                if (probing) { frameSteps = new FrameSteps(); frameSteps.start(); }
                if (video) { renderedStart = decoderCount("e"); reportVideo("START"); }
                reportCopyState();
            });
            note("RUNNING pid=" + android.os.Process.myPid() + " elapsedRealtimeMs=" + runStart
                    + " wallTimeMs=" + System.currentTimeMillis() + " seconds=" + seconds
                    + " hardware=" + hardware + " probe=" + probing + " mode=" + mode);
            long deadline = SystemClock.elapsedRealtime() + seconds * 1000L;
            while (SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(Math.min(200L, Math.max(1L, deadline - SystemClock.elapsedRealtime())));
                require(drawFailure == null, drawFailure);
            }
            main(this::finishMeasurements);
        } catch (Throwable failure) {
            resultCode = Activity.RESULT_CANCELED;
            // Exception text may contain arbitrary application values; emit only technical types.
            note("FAIL type=" + rootCause(failure).getClass().getName());
            if (failure instanceof AssertionError) note("ASSERT " + failure.getMessage());
        } finally {
            try { main(this::cleanupScene); }
            catch (Throwable failure) { resultCode = Activity.RESULT_CANCELED; note("FAIL cleanup type=" + rootCause(failure).getClass().getName()); }
            try { restorePreference(); }
            catch (Throwable failure) { resultCode = Activity.RESULT_CANCELED; note("FAIL preference_restore type=" + rootCause(failure).getClass().getName()); }
            if (fixture != null && fixture.exists() && !fixture.delete()) {
                resultCode = Activity.RESULT_CANCELED; note("FAIL test cache file deletion");
            }
            if (monitor != null) removeMonitor(monitor);
            Bundle result = new Bundle();
            result.putString("stream", report.toString());
            result.putInt("result_code", resultCode);
            finish(resultCode, result);
        }
    }

    private void copyFixture() throws Exception {
        String path = args.getString("media", "");
        require(path.matches("/[A-Za-z0-9_./-]+\\.mp4") && !path.contains("//")
                        && !path.contains("/../") && !path.contains("/./") && path.length() <= 512,
                "media must be a plain absolute mp4 path without shell syntax or dot segments");
        fixture = File.createTempFile("bbll-hardware-fixture-", ".mp4", getTargetContext().getCacheDir());
        final ParcelFileDescriptor input = getUiAutomation().executeShellCommand("cat -- " + path);
        ExecutorService copier = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "BBLLFixtureCopy"); thread.setDaemon(true); return thread;
        });
        Future<Long> copied = copier.submit(() -> {
            long bytes = 0, deadline = SystemClock.elapsedRealtime() + 20000;
            try (InputStream source = new ParcelFileDescriptor.AutoCloseInputStream(input);
                    FileOutputStream output = new FileOutputStream(fixture)) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = source.read(buffer)) != -1) {
                    bytes += count;
                    require(bytes <= 256L * 1024 * 1024, "fixture exceeds 256 MiB limit");
                    require(SystemClock.elapsedRealtime() <= deadline, "fixture copy deadline");
                    output.write(buffer, 0, count);
                }
            }
            return bytes;
        });
        try {
            long bytes = copied.get(21, TimeUnit.SECONDS);
            require(bytes >= 32, "fixture copy is empty or truncated");
            note("FIXTURE bytes=" + bytes + " transport=shell-fd destination=private-test-cache storage_acceptance=false");
        } finally {
            input.close();
            copied.cancel(true);
            copier.shutdownNow();
            require(copier.awaitTermination(2, TimeUnit.SECONDS), "fixture copy worker terminated");
        }
    }

    private void preparePreference() {
        preferences = getTargetContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        hadPreference = preferences.contains(KEY);
        previousPreference = preferences.getAll().get(KEY);
        preferenceSaved = true;
        require(preferences.edit().putBoolean(KEY, hardware).commit(), "hardware preference commit");
    }

    @SuppressWarnings("unchecked")
    private void restorePreference() {
        if (!preferenceSaved) return;
        SharedPreferences.Editor editor = preferences.edit();
        if (!hadPreference) editor.remove(KEY);
        else if (previousPreference instanceof Boolean) editor.putBoolean(KEY, (Boolean) previousPreference);
        else if (previousPreference instanceof Integer) editor.putInt(KEY, (Integer) previousPreference);
        else if (previousPreference instanceof Long) editor.putLong(KEY, (Long) previousPreference);
        else if (previousPreference instanceof Float) editor.putFloat(KEY, (Float) previousPreference);
        else if (previousPreference instanceof String) editor.putString(KEY, (String) previousPreference);
        else if (previousPreference instanceof Set) editor.putStringSet(KEY, new HashSet<>((Set<String>) previousPreference));
        else throw new AssertionError("unexpected original hardware preference type");
        require(editor.commit(), "hardware preference restore commit");
        require(preferences.contains(KEY) == hadPreference, "hardware preference presence restored");
        Object restored = preferences.getAll().get(KEY);
        require(previousPreference == null ? restored == null : previousPreference.equals(restored), "hardware preference value restored");
        note("PASS hardware preference restored; other preference keys untouched");
    }

    private void launch() {
        monitor = addMonitor(MAIN, null, false);
        getTargetContext().startActivity(new Intent().setClassName(getTargetContext().getPackageName(), MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        await("MainActivity resumed", 15000, () -> activity != null && !activity.isFinishing());
        // Only cancel the known operation-mode chooser. Never accept/cancel app agreement UI.
        await("MainActivity window focus", 6000, () -> {
            Dialog dialog = activeDialog();
            if (dialog != null && dialog.isShowing() && hasText(dialog.getWindow().getDecorView(), "右触控板操作模式")) {
                dialog.cancel();
                return false;
            }
            return activity.hasWindowFocus();
        });
    }

    private void settleModeDialog() {
        final long[] focusedSince = {0};
        await("mode chooser closed before sampling", 6000, () -> {
            Dialog dialog = activeDialog();
            if (dialog != null && dialog.isShowing() && hasText(dialog.getWindow().getDecorView(), "右触控板操作模式")) {
                dialog.cancel(); focusedSince[0] = 0; return false;
            }
            if (!activity.hasWindowFocus()) { focusedSince[0] = 0; return false; }
            long now = SystemClock.elapsedRealtime();
            if (focusedSince[0] == 0) focusedSince[0] = now;
            return now - focusedSince[0] >= 1000;
        });
    }

    private Dialog activeDialog() {
        try {
            Class<?> runtime = activity.getClassLoader().loadClass("com.xx.blbl.rayneo.RayNeoRuntime");
            Object input = ((WeakReference<?>) field(runtime, "active").get(null)).get();
            if (input == null) return null;
            Object target = field(input.getClass(), "target").get(input);
            if (target == null) return null;
            Object dialog = field(target.getClass(), "dialog").get(target);
            return dialog instanceof Dialog ? (Dialog) dialog : null;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }

    private static boolean hasText(View view, String value) {
        if (view instanceof TextView && value.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            if (hasText(((ViewGroup) view).getChildAt(i), value)) return true;
        }
        return false;
    }

    private void createScene() throws Exception {
        ViewGroup content = (ViewGroup) activity.findViewById(android.R.id.content);
        require(content != null && content.getChildCount() > 0, "Activity content exists");
        View root = content.getChildAt(0);
        require(root instanceof FrameLayout && "com.xx.blbl.ui.view.MirrorLayout".equals(root.getClass().getName()),
                "original MirrorLayout root retained");
        sourceRoot = (ViewGroup) root;
        previousFocus = activity.getCurrentFocus();
        keptScreenOn = (activity.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0;
        activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ClassLoader cl = activity.getClassLoader();
        Class<?> mirrorClass = cl.loadClass("com.xx.blbl.rayneo.HardwareMirror");
        recordingsMethod = mirrorClass.getMethod("getRecordings", View.class);
        softwareMethod = mirrorClass.getMethod("getSoftwareRecordings", View.class);
        Class<?> playerClass = cl.loadClass("com.xx.blbl.ui.view.exoplayer.MyPlayerView");
        playerView = (View) playerClass.getConstructor(Context.class).newInstance(activity);
        require(invoke(playerView, "getVideoSurfaceView") instanceof android.view.TextureView, "production TextureView preserved");
        scene = new Scene(activity);
        scene.setBackgroundColor(Color.rgb(14, 18, 24));
        scene.addView(playerView, new FrameLayout.LayoutParams(-1, -1));
        sourceRoot.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        scene.setFocusableInTouchMode(true);
        scene.requestFocus();
    }

    private void initializeDanmaku() throws Exception {
        ClassLoader cl = activity.getClassLoader();
        invoke(playerView, "initDmPlayer");
        Object config = cl.loadClass("l4.a").getConstructor().newInstance();
        // Defaults are enabled, opaque, full height, no filtering. Only this new instance changes.
        field(playerView.getClass(), "dmConfig").set(playerView, config);
        danmakuView = (View) field(playerView.getClass(), "dmkView").get(playerView);
        require(danmakuView != null && "com.kuaishou.akdanmaku.ui.DanmakuView".equals(danmakuView.getClass().getName()), "real DanmakuView exists");
        dmPlayer = invoke(danmakuView, "getDanmakuPlayer");
        engine = dmPlayer.getClass().getField("b").get(dmPlayer);
        require(engine != null, "real DanmakuEngine exists");
        schedulingSemaphore = (Semaphore) dmPlayer.getClass().getField("j").get(dmPlayer);
        actionThread = (Thread) dmPlayer.getClass().getField("c").get(dmPlayer);
        if (probing) {
            Field semaphoreField = field(dmPlayer.getClass(), "j");
            probe = new DrawStepProbe(schedulingSemaphore);
            semaphoreField.set(dmPlayer, probe);
            require(semaphoreField.get(dmPlayer) == probe, "delegating onDraw probe installed");
        }
        Class<?> dataClass = cl.loadClass("m4.b");
        Constructor<?> ctor = dataClass.getConstructor(long.class, long.class, String.class,
                int.class, int.class, int.class, int.class, int.class);
        ArrayList<Object> data = new ArrayList<>();
        int[] modes = {1, 5, 4};
        int[] colors = {0xFFFFFF, 0x66FF88, 0x66CCFF};
        for (int batch = 0; batch < 100; batch++) for (int type = 0; type < 3; type++) {
            data.add(ctor.newInstance((long) batch * 3 + type + 1, batch * 300L,
                    batch == 0 ? TEXTS[type] : TEXTS[type] + " " + batch,
                    modes[type], 25, colors[type], 0, 1984));
        }
        invoke(playerView, "updateDmData", new Class<?>[]{List.class}, data);
        Class<?> renderClass = cl.loadClass("com.kuaishou.akdanmaku.ecs.system.RenderSystem");
        renderSystem = invoke(engine, "getSystem", new Class<?>[]{Class.class}, renderClass);
        renderResultField = field(renderClass, "renderResult");
        invoke(playerView, "startDm");
        invoke(playerView, "seekDmTo", new Class<?>[]{long.class}, 1000L);
        invoke(playerView, "pauseDm");
        danmakuView.setVisibility(View.VISIBLE);
        danmakuView.invalidate();
    }

    private boolean hasTestTexts() throws Exception {
        Object result = renderResultField.get(renderSystem);
        if (result == null) return false;
        boolean[] seen = new boolean[3];
        for (Object renderObject : (List<?>) invoke(result, "getRenderObjects")) {
            Object item = renderObject.getClass().getField("a").get(renderObject);
            Object data = item.getClass().getField("a").get(item);
            Object text = data.getClass().getField("c").get(data);
            for (int i = 0; i < TEXTS.length; i++) if (TEXTS[i].equals(text)) seen[i] = true;
        }
        return seen[0] && seen[1] && seen[2];
    }

    private void verifyTimeline() throws Exception {
        final long[] times = new long[2];
        main(() -> { invoke(playerView, "pauseDm"); times[0] = dmTime(); });
        SystemClock.sleep(300);
        main(() -> { times[1] = dmTime(); require((Boolean) invoke(engine, "isPaused$AkDanmaku_release"), "engine paused flag"); });
        require(times[1] == times[0], "paused engine time stable");
        main(() -> {
            invoke(playerView, "seekDmTo", new Class<?>[]{long.class}, 1500L);
            invoke(playerView, "pauseDm");
            require(dmTime() == 1500L, "seek sets exact paused time");
            times[0] = dmTime();
            invoke(playerView, "startDm");
        });
        await("resume advances engine time", 3000, () -> dmTime() >= times[0] + 100L);
        note("PASS pause stable; seek=1500ms; resumed engine advanced");
    }

    private void initializeVideo() throws Exception {
        ClassLoader cl = activity.getClassLoader();
        Class<?> builderClass = cl.loadClass("androidx.media3.exoplayer.r");
        Object builder = builderClass.getConstructor(cl.loadClass("com.xx.blbl.AppController"))
                .newInstance(activity.getApplication());
        Object sourceFactory = invoke(builderClass.getField("d").get(builder), "get");
        builderClass.getField("s").setBoolean(builder, true);
        videoPlayer = cl.loadClass("androidx.media3.exoplayer.F").getConstructor(builderClass).newInstance(builder);
        Class<?> playerInterface = cl.loadClass("androidx.media3.common.G");
        invoke(playerView, "setPlayer", new Class<?>[]{playerInterface}, videoPlayer);
        Class<?> mediaClass = cl.loadClass("androidx.media3.common.w");
        Object media = mediaClass.getMethod("a", String.class).invoke(null, Uri.fromFile(fixture).toString());
        Object source = invoke(sourceFactory, "b", new Class<?>[]{mediaClass}, media);
        invoke(videoPlayer, "Y", new Class<?>[]{cl.loadClass("p0.a")}, source);
        invoke(videoPlayer, "T");
        invoke(videoPlayer, "l");
        field(playerView.getClass(), "controllerShowTimeoutMs").setInt(playerView, 0);
        invoke(playerView, "showController");
        TextView subtitle = new TextView(activity);
        subtitle.setText("测试字幕 / fixture subtitle");
        subtitle.setTextColor(Color.WHITE);
        subtitle.setBackgroundColor(0xA0000000);
        subtitle.setTextSize(18);
        subtitle.setPadding(8, 4, 8, 4);
        FrameLayout.LayoutParams subtitleParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        subtitleParams.bottomMargin = 150;
        scene.addView(subtitle, subtitleParams);
        note("VIDEO single original F player bound to original TextureView; subtitle=fixture-only");
    }

    private boolean videoReady() {
        invoke(videoPlayer, "g0");
        try {
            Object counters = videoPlayer.getClass().getField("q0").get(videoPlayer);
            if (counters != null) videoCounters = counters;
            return ((Number) invoke(videoPlayer, "N")).intValue() == 3 && decoderCount("e") > 0;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }

    private long videoPosition() { return ((Number) invoke(videoPlayer, "H")).longValue(); }

    private void reportCopyState() throws Exception {
        Class<?> helper = activity.getClassLoader().loadClass("com.xx.blbl.x3.RayneoMirrorHelper");
        Object controller = ((java.util.Map<?, ?>) field(helper, "CONTROLLERS").get(null)).get(activity);
        require(controller != null, "actual mirror controller exists");
        Class<?> type = controller.getClass();
        boolean running = field(type, "running").getBoolean(controller);
        boolean pixelCopy = field(type, "pixelCopyModeActive").getBoolean(controller);
        Object bitmap = field(type, "bitmap").get(controller);
        View mirror = (View) field(type, "mirrorView").get(controller);
        note("COPY_STATE hardware=" + hardware + " legacyRunning=" + running
                + " pixelCopyMode=" + pixelCopy + " bitmapAllocated=" + (bitmap != null)
                + " legacyMirrorVisibility=" + mirror.getVisibility());
        if (hardware) require(!running && bitmap == null && mirror.getVisibility() == View.GONE,
                "hardware mode disables original copy loop, allocation and output");
        else require(running && bitmap != null && mirror.getVisibility() == View.VISIBLE,
                "legacy control really runs original copy loop and output");
    }
    private long videoDuration() { return ((Number) invoke(videoPlayer, "L")).longValue(); }
    private long decoderCount(String name) {
        if (videoCounters == null) return 0;
        synchronized (videoCounters) {
            try { return ((Number) videoCounters.getClass().getField(name).get(videoCounters)).longValue(); }
            catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
        }
    }

    private void verifyVideoTimeline() {
        final long[] times = new long[2];
        main(() -> { invoke(videoPlayer, "k"); invoke(playerView, "pauseDm"); });
        SystemClock.sleep(100);
        main(() -> times[0] = videoPosition());
        SystemClock.sleep(250);
        main(() -> {
            require(!(Boolean) invoke(videoPlayer, "M"), "video playWhenReady false after pause");
            require(Math.abs(videoPosition() - times[0]) <= 80, "video paused position stable");
            require(videoDuration() >= seconds * 1000L + 5000L, "fixture duration sufficient");
            int index = ((Number) invoke(videoPlayer, "F")).intValue();
            invoke(videoPlayer, "m", new Class<?>[]{int.class, long.class}, index, 1000L);
            invoke(playerView, "seekDmTo", new Class<?>[]{long.class}, 1000L);
            invoke(playerView, "pauseDm");
        });
        await("video seek ready", 10000, () -> videoReady() && Math.abs(videoPosition() - 1000L) <= 300);
        main(() -> {
            require(dmTime() == 1000L, "fixture danmaku follows paused video seek");
            times[1] = videoPosition();
            invoke(videoPlayer, "l"); invoke(playerView, "startDm");
        });
        await("video resumes", 3000, () -> videoPosition() >= times[1] + 100L);
        note("PASS original F pause/resume/seek with explicit fixture danmaku synchronization");
    }

    private void reportVideo(String phase) throws Exception {
        invoke(videoPlayer, "g0");
        Object format = videoPlayer.getClass().getField("g0").get(videoPlayer);
        if (format != null) {
            Class<?> type = format.getClass();
            note("VIDEO_FORMAT phase=" + phase + " width=" + type.getField("u").getInt(format)
                    + " height=" + type.getField("v").getInt(format) + " fps=" + type.getField("w").getFloat(format)
                    + " mime=" + technical(type.getField("n").get(format))
                    + " codecs=" + technical(type.getField("k").get(format)));
        }
        note("VIDEO_COUNTERS phase=" + phase + " decoderInits=" + decoderCount("a")
                + " decoderReleases=" + decoderCount("b") + " rendered=" + decoderCount("e")
                + " dropped=" + decoderCount("g") + " skipped=" + decoderCount("f")
                + " maxConsecutiveDropped=" + decoderCount("i") + " positionMs=" + videoPosition());
    }

    private static String technical(Object value) {
        if (value == null) return "unknown";
        String clean = value.toString().replaceAll("[^A-Za-z0-9.,_/-]", "_");
        return clean.substring(0, Math.min(120, clean.length()));
    }

    private long dmTime() { return ((Number) invoke(playerView, "getCurrentDmTimeMs")).longValue(); }
    private long recordings() { return staticCount(recordingsMethod); }
    private long softwareRecordings() { return staticCount(softwareMethod); }
    private long staticCount(Method method) {
        try { return ((Number) method.invoke(null, sourceRoot)).longValue(); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }

    private void finishMeasurements() throws Exception {
        if (frameSteps != null) frameSteps.stop();
        runEnd = SystemClock.elapsedRealtime();
        long records = recordings() - recordingStart;
        long softwareRecords = softwareRecordings() - softwareStart;
        long steps = probe == null ? -1 : probe.calls.get();
        note("STOP pid=" + android.os.Process.myPid() + " elapsedRealtimeMs=" + runEnd
                + " wallTimeMs=" + System.currentTimeMillis());
        note("COUNTS durationMs=" + (runEnd-runStart) + " rootRecords=" + records
                + " rootRecordsTotal=" + recordings() + " softwareRecords=" + softwareRecords
                + " softwareRecordsTotal=" + softwareRecordings() + " subtreeDraws=" + scene.draws
                + " positiveStepDraws=" + scene.positiveDraws + " steps=" + steps
                + " maxStepsPerDraw=" + scene.maxStepsPerDraw
                + " activeFrames=" + (frameSteps == null ? -1 : frameSteps.activeFrames)
                + " frameBuckets=" + (frameSteps == null ? -1 : frameSteps.frames)
                + " maxStepsPerFrame=" + (frameSteps == null ? -1 : frameSteps.maxSteps)
                + " bucketedSteps=" + (frameSteps == null ? -1 : frameSteps.totalSteps)
                + " engineTimeMs=" + dmTime());
        require(drawFailure == null, drawFailure);
        if (hardware) {
            require(recordings() > 0, "real hardware content was recorded before cache reuse");
            require(softwareRecordings() == 0, "hardware content has no software recordings");
        }
        if (probing) {
            require(steps >= 8 && frameSteps.activeFrames >= 8, "real engine advanced in at least eight frame buckets");
            require(frameSteps.totalSteps == steps, "frame buckets cover every measured real engine step");
            require(frameSteps.maxSteps <= 1, "at most one real engine step per Choreographer frame");
            require(scene.maxStepsPerDraw <= 1, "at most one engine step per subtree draw");
        }
        require(dmTime() >= seconds * 500L, "real engine time progressed during sample");
        if (video) {
            require(videoReady(), "video ready at sample end");
            require(decoderCount("e") > renderedStart, "video renderer output increased during sample");
            reportVideo("STOP");
        }
        note("PASS actual component run completed; physical input and original Fragment network/subtitle flow not exercised");
    }

    private void cleanupScene() {
        if (frameSteps != null) frameSteps.stop();
        try {
            if (videoPlayer != null) invoke(videoPlayer, "k");
            if (playerView != null) {
                invoke(playerView, "pauseDm");
                invoke(playerView, "destroy");
                // The production destroy quits ActionThread while it may be waiting for a draw.
                // Wake that original synchronizer after destroy sets k=false, so no new act runs.
                if (schedulingSemaphore != null) schedulingSemaphore.release();
                if (actionThread != null) {
                    try { actionThread.join(1000L); }
                    catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new IllegalStateException(error); }
                    require(!actionThread.isAlive(), "test ActionThread terminated");
                }
                if (danmakuView != null) require(invoke(danmakuView, "getDanmakuPlayer") == null, "DanmakuView detached from engine");
                if (dmPlayer != null) {
                    try { require(dmPlayer.getClass().getField("b").get(dmPlayer) == null, "DanmakuEngine released"); }
                    catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
                }
            }
        } finally {
            try {
                if (videoPlayer != null) {
                    try {
                        // Production destroy clears tapOverlayView before its nullable setPlayer path.
                        if (playerView != null) invoke(playerView, "setPlayer",
                                new Class<?>[]{activity.getClassLoader().loadClass("androidx.media3.common.G")}, (Object) null);
                    } catch (ClassNotFoundException error) { throw new IllegalStateException(error); }
                    finally {
                        invoke(videoPlayer, "U");
                        note("VIDEO_RELEASE decoderInits=" + decoderCount("a") + " decoderReleases=" + decoderCount("b"));
                    }
                }
            } finally {
                if (scene != null && scene.getParent() instanceof ViewGroup) ((ViewGroup) scene.getParent()).removeView(scene);
                if (previousFocus != null && previousFocus.isAttachedToWindow()) previousFocus.requestFocus();
                if (activity != null && sourceRoot != null && !keptScreenOn) activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        }
        note("PASS test layer removed and its real engine released");
    }

    private final class Scene extends FrameLayout {
        long draws, positiveDraws, maxStepsPerDraw;
        Scene(Context context) { super(context); }
        void resetCounts() {
            draws = positiveDraws = maxStepsPerDraw = 0;
            drawFailure = null;
        }
        @Override protected void dispatchDraw(Canvas canvas) {
            long before = probe == null ? 0 : probe.calls.get();
            super.dispatchDraw(canvas);
            draws++;
            if (probe == null) return;
            long delta = probe.calls.get() - before;
            if (delta > 0) positiveDraws++;
            maxStepsPerDraw = Math.max(maxStepsPerDraw, delta);
            if (delta > 1) drawFailure = "multiple engine steps inside one content draw";
        }
    }

    /** Animation-phase boundaries include child RenderNode updates that skip parent dispatchDraw. */
    private final class FrameSteps implements Choreographer.FrameCallback {
        long previous, frames, activeFrames, maxSteps, totalSteps;
        boolean running;
        void start() { previous = probe.calls.get(); running = true; Choreographer.getInstance().postFrameCallback(this); }
        private void sample() {
            long now = probe.calls.get(), delta = now - previous;
            previous = now; frames++; totalSteps += delta;
            if (delta > 0) activeFrames++;
            maxSteps = Math.max(maxSteps, delta);
            if (delta > 1) drawFailure = "multiple real engine steps between Choreographer frame boundaries";
        }
        @Override public void doFrame(long frameTimeNanos) {
            if (!running) return;
            sample(); Choreographer.getInstance().postFrameCallback(this);
        }
        void stop() {
            if (!running) return;
            running = false; Choreographer.getInstance().removeFrameCallback(this); sample();
        }
    }

    /** All scheduling operations retain the original synchronizer, including existing waiters. */
    private static final class DrawStepProbe extends Semaphore {
        private final Semaphore delegate;
        final AtomicLong calls = new AtomicLong();
        DrawStepProbe(Semaphore delegate) { super(0); this.delegate = delegate; }
        @Override public boolean tryAcquire() { calls.incrementAndGet(); return delegate.tryAcquire(); }
        @Override public void acquire() throws InterruptedException { delegate.acquire(); }
        @Override public int availablePermits() { return delegate.availablePermits(); }
        @Override public void release() { delegate.release(); }
    }

    private interface CheckedTask { void run() throws Exception; }
    private interface Condition { boolean get() throws Exception; }
    private void main(CheckedTask task) {
        CountDownLatch done = new CountDownLatch(1);
        Throwable[] failure = {null};
        new Handler(Looper.getMainLooper()).post(() -> {
            try { task.run(); } catch (Throwable error) { failure[0] = error; }
            finally { done.countDown(); }
        });
        try { require(done.await(10, TimeUnit.SECONDS), "main-thread task timeout"); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new IllegalStateException(error); }
        if (failure[0] != null) {
            if (failure[0] instanceof AssertionError) throw (AssertionError) failure[0];
            throw new IllegalStateException(failure[0]);
        }
    }

    private void await(String description, long limitMs, Condition condition) {
        long deadline = SystemClock.elapsedRealtime() + limitMs;
        boolean[] ready = {false};
        do {
            main(() -> ready[0] = condition.get());
            if (ready[0]) return;
            require(drawFailure == null, drawFailure);
            SystemClock.sleep(50);
        } while (SystemClock.elapsedRealtime() < deadline);
        throw new AssertionError("timeout: " + description);
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field value = type.getDeclaredField(name); value.setAccessible(true); return value;
    }
    private static Object invoke(Object target, String name) { return invoke(target, name, new Class<?>[0]); }
    private static Object invoke(Object target, String name, Class<?>[] types, Object... values) {
        try { return target.getClass().getMethod(name, types).invoke(target, values); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }
    private static Throwable rootCause(Throwable error) {
        while ((error instanceof InvocationTargetException || error instanceof IllegalStateException)
                && error.getCause() != null) error = error.getCause();
        return error;
    }
    private static void require(boolean value, String reason) { if (!value) throw new AssertionError(reason); }
    private synchronized void note(String message) {
        report.append(message).append('\n');
        Log.i(TAG, message);
        Bundle status = new Bundle(); status.putString("stream", message + "\n"); sendStatus(0, status);
    }
}
