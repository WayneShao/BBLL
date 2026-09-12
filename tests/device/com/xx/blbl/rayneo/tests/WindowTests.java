package com.xx.blbl.rayneo.tests;

import android.app.Activity;
import android.app.Dialog;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;

/** Synthetic in-process device verification. This never claims physical temple operation. */
public final class WindowTests extends Instrumentation {
    private Bundle args;
    private volatile Activity activity;
    private Dialog dialog;
    private Button confirm;
    private int clicks, cancellations;
    private int templeId = -100;
    private boolean savedMode, hadMode;
    private final StringBuilder report = new StringBuilder();

    @Override public void onCreate(Bundle args) { this.args = args; start(); }
    @Override public void callApplicationOnCreate(android.app.Application application) {
        if (args != null && "backup".equals(args.getString("mode"))) return;
        super.callApplicationOnCreate(application);
    }
    private void note(String message) {
        report.append(message).append('\n');
        Bundle status = new Bundle(); status.putString("stream", message + "\n"); sendStatus(0, status);
    }
    private void check(boolean result, String message) { if (!result) throw new AssertionError(message); note("PASS " + message); }
    private void main(Runnable runnable) {
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        final Throwable[] failure = {null};
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            try { runnable.run(); } catch (Throwable error) { failure[0] = error; } finally { done.countDown(); }
        });
        try { if (!done.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("UI task timed out"); }
        catch (InterruptedException error) { throw new RuntimeException(error); }
        if (failure[0] != null) throw new AssertionError("UI assertion", failure[0]);
    }
    private void settle() { SystemClock.sleep(180); }
    @Override public void callActivityOnResume(Activity value) {
        super.callActivityOnResume(value);
        value.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        activity = value;
    }

    @Override public void onStart() {
        int code = Activity.RESULT_OK;
        try {
            if (args != null && "backup".equals(args.getString("mode"))) {
                backupData();
                return;
            }
            if (args != null && "cursor".equals(args.getString("mode"))) getTargetContext().getSharedPreferences("BLBL", 0).edit().putBoolean("userAgree", false).commit();
            Intent intent = new Intent().setClassName(getTargetContext().getPackageName(), "com.xx.blbl.ui.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getTargetContext().startActivity(intent);
            long deadline = SystemClock.uptimeMillis() + 15000;
            while (activity == null && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
            if (activity == null) throw new AssertionError("Target Activity did not resume within 15 seconds");
            main(() -> activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
            settle();
            try { Class.forName("com.xx.blbl.rayneo.WindowInput").getField("tracing").setBoolean(null, true); }
            catch (ClassNotFoundException baseline) { }
            for (int id : InputDevice.getDeviceIds()) {
                InputDevice device = InputDevice.getDevice(id);
                if (device != null && device.getName().contains("cyttsp5_mt")) templeId = id;
            }
            String mode = args == null ? "windows" : args.getString("mode", "windows");
            hadMode = activity.getSharedPreferences("rayneo_adaptation", 0).contains("television");
            savedMode = activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", true);
            note("Saved television mode=" + savedMode + " present=" + hadMode);
            if (mode.equals("windows") || mode.equals("cursor")) activity.getSharedPreferences("rayneo_adaptation", 0).edit().putBoolean("television", false).commit();
            if (!mode.equals("cursor") && !mode.equals("startup")) { awaitDialog(); main(() -> activeDialog().cancel()); settle(); }
            if (mode.equals("inventory")) inventory();
            else if (mode.equals("action")) action();
            else if (mode.equals("tv")) television();
            else if (mode.equals("settings")) settings();
            else if (mode.equals("recovery")) recovery();
            else if (mode.equals("startup")) startup();
            else if (mode.equals("cursor")) { firstConsent(); twoFinger(); }
            else windows();
        } catch (Throwable error) {
            code = Activity.RESULT_CANCELED;
            note("FAIL " + android.util.Log.getStackTraceString(error));
        } finally {
            if (activity != null) main(() -> {
                if (dialog != null && dialog.isShowing()) dialog.dismiss();
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                android.content.SharedPreferences.Editor edit = activity.getSharedPreferences("rayneo_adaptation", 0).edit();
                if (hadMode) edit.putBoolean("television", savedMode); else edit.remove("television");
                edit.commit();
            });
            Bundle result = new Bundle(); result.putString("stream", report.toString()); finish(code, result);
        }
    }

    private void backupData() throws Exception {
        android.content.Context context = getTargetContext();
        File archive = new File(context.getExternalCacheDir(), "bbll-data-before-clear.zip");
        int[] count = {0};
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(new FileOutputStream(archive))) {
            File data = new File(context.getApplicationInfo().dataDir);
            for (File child : data.listFiles()) {
                if (child.getName().equals("cache") || child.getName().equals("code_cache") || child.getName().equals("lib")) continue;
                backupFile(zip, data, child, "data/", count);
            }
            File external = context.getExternalFilesDir(null);
            if (external != null && external.exists()) for (File child : external.listFiles()) {
                if (!child.getName().equals("rayneo-validation")) backupFile(zip, external, child, "external-files/", count);
            }
        }
        note("BACKUP path=" + archive.getAbsolutePath() + " files=" + count[0] + " bytes=" + archive.length());
    }
    private void backupFile(java.util.zip.ZipOutputStream zip, File root, File file, String prefix, int[] count) throws Exception {
        String base = root.getCanonicalPath() + "/", path = file.getCanonicalPath();
        if (!path.startsWith(base)) throw new IllegalStateException("Backup path escaped app directory");
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IllegalStateException("App directory could not be listed");
            for (File child : children) backupFile(zip, root, child, prefix, count);
        } else if (file.isFile()) {
            zip.putNextEntry(new java.util.zip.ZipEntry(prefix + path.substring(base.length())));
            try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
                byte[] buffer = new byte[32768]; int read;
                while ((read = in.read(buffer)) != -1) zip.write(buffer, 0, read);
            }
            zip.closeEntry(); count[0]++;
        }
    }

    private void inventory() {
        main(() -> {
            ArrayList<View> views = new ArrayList<>(); collect(activity.getWindow().getDecorView(), views);
            for (View view : views) {
                if (!view.isShown()) continue;
                String id = "";
                try { id = view.getResources().getResourceEntryName(view.getId()); } catch (Exception ignored) { }
                if (view.isClickable() || view instanceof TextView) {
                    int[] xy = new int[2]; view.getLocationOnScreen(xy);
                    String text = view instanceof TextView ? ((TextView) view).getText().toString() : "";
                    note(view.getClass().getSimpleName() + " id=" + id + " xy=" + xy[0] + "," + xy[1]
                            + " size=" + view.getWidth() + "x" + view.getHeight() + " click=" + view.isClickable() + " text=" + text);
                }
            }
        });
        screenshot("inventory");
    }

    private void television() {
        SystemClock.sleep(4500);
        main(() -> {
            int id = activity.getResources().getIdentifier("button_home", "id", activity.getPackageName());
            View home = activity.findViewById(id);
            note("TV initial touchMode=" + home.isInTouchMode() + " focus=" + activity.getCurrentFocus());
            boolean focused = home.requestFocusFromTouch();
            note("TV requestFocusFromTouch=" + focused + " touchMode=" + home.isInTouchMode() + " focus=" + activity.getCurrentFocus());
            View before = activity.getCurrentFocus();
            long now = SystemClock.uptimeMillis();
            boolean down = activity.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0, android.view.KeyEvent.KEYCODE_DPAD_DOWN, 0));
            boolean up = activity.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 1, android.view.KeyEvent.KEYCODE_DPAD_DOWN, 0));
            note("TV direct callback DPAD handled=" + down + "/" + up + " focusMoved=" + (before != activity.getCurrentFocus()));
            View current = activity.getCurrentFocus();
            View next = current == null ? null : current.focusSearch(View.FOCUS_DOWN);
            note("TV public focusSearch candidate=" + next + " requestFocusFromTouch=" + (next != null && next.requestFocusFromTouch())
                    + " selected=" + (next != null && next.isSelected()));
            home.requestFocusFromTouch();
            View right = home.focusSearch(View.FOCUS_RIGHT);
            check(right != null && right.requestFocusFromTouch(), "TV focus enters original content to the right");
            note("TV content focus=" + right + " listener=" + right.getOnFocusChangeListener());
        });
        settle(); screenshot("tv-focus-probe");
        for (int i = 0; i < 7; i++) {
            main(() -> {
                View focused = activity.getCurrentFocus();
                View next = focused == null ? null : focused.focusSearch(View.FOCUS_DOWN);
                note("TV list move=" + (next != null && next.requestFocusFromTouch()) + " focus=" + next);
            }); SystemClock.sleep(100);
        }
        settle(); screenshot("tv-list-scroll");
        main(() -> {
            long now = SystemClock.uptimeMillis();
            boolean down = activity.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 0));
            boolean up = activity.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 1, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 0));
            note("TV original CENTER handled=" + down + "/" + up);
        });
        SystemClock.sleep(6000); screenshot("tv-original-confirm");
        inventory();
    }

    private void action() {
        final String idName = args.getString("id", "");
        final String text = args.getString("text", "");
        main(() -> {
            ArrayList<View> views = new ArrayList<>(); collect(activity.getWindow().getDecorView(), views);
            for (View view : views) {
                String id = "";
                try { id = view.getResources().getResourceEntryName(view.getId()); } catch (Exception ignored) { }
                if (view.isShown() && ((!idName.isEmpty() && idName.equals(id))
                        || (!text.isEmpty() && view instanceof TextView && ((TextView) view).getText().toString().equals(text)))) {
                    check(view.performClick(), "clicked actual app view " + id + " " + text); return;
                }
            }
            throw new AssertionError("No matching visible app view");
        });
        SystemClock.sleep(1500);
        screenshot("action-" + idName);
        inventory();
    }

    private void install(Dialog value) {
        try { Class.forName("com.xx.blbl.rayneo.RayNeoRuntime").getMethod("installDialog", Dialog.class).invoke(null, value); }
        catch (ClassNotFoundException baseline) { note("BASELINE: no independent-window adapter"); }
        catch (Exception error) { throw new RuntimeException(error); }
    }

    private void clickId(String name) {
        main(() -> {
            View view = activity.findViewById(activity.getResources().getIdentifier(name, "id", activity.getPackageName()));
            check(view != null && view.isShown() && view.performClick(), "actual settings action " + name);
        }); SystemClock.sleep(500);
    }
    private void clickText(String text) {
        main(() -> {
            ArrayList<View> views = new ArrayList<>(); collect(activity.getWindow().getDecorView(), views);
            for (View candidate : views) {
                if (!(candidate instanceof TextView) || !candidate.isShown() || !text.equals(((TextView) candidate).getText().toString())) continue;
                View click = candidate;
                while (!click.isClickable() && click.getParent() instanceof View) click = (View) click.getParent();
                click.requestFocusFromTouch();
                check(click.isClickable() && click.performClick(), "actual settings row " + text); return;
            }
            throw new AssertionError("Visible settings text missing: " + text);
        }); SystemClock.sleep(500);
    }
    private Dialog activeDialog() {
        // Test inspection is limited to our own helper objects, never private framework WindowManager fields.
        try {
            java.lang.reflect.Field activeField = Class.forName("com.xx.blbl.rayneo.RayNeoRuntime").getDeclaredField("active"); activeField.setAccessible(true);
            Object input = ((java.lang.ref.WeakReference<?>) activeField.get(null)).get();
            if (input == null) return null;
            java.lang.reflect.Field targetField = input.getClass().getDeclaredField("target"); targetField.setAccessible(true);
            Object target = targetField.get(input);
            java.lang.reflect.Field dialogField = target.getClass().getDeclaredField("dialog"); dialogField.setAccessible(true);
            return (Dialog) dialogField.get(target);
        } catch (Exception error) { throw new RuntimeException(error); }
    }
    private void settings() {
        clickId("button_setting");
        clickText("图片质量");
        main(() -> {
            dialog = activeDialog();
            check(dialog != null && dialog.isShowing(), "actual BBLL selection Dialog shown");
            check(dialog.getWindow().getDecorView().getWidth() == 1280 && countNamed(dialog.getWindow().getDecorView(), "StereoLayout") == 1,
                    "shared AppCompat show hook wraps actual settings Dialog once");
        }); screenshot("actual-picture-quality-dialog");
        main(() -> dialog.cancel()); settle();
        clickId("button_setting_about");
        clickText("右触控板：鼠标 / 光标导航");
        main(() -> {
            dialog = activeDialog();
            check(dialog instanceof android.app.AlertDialog && dialog.isShowing(), "input-mode chooser reachable in actual About page");
            check(dialog.getWindow().getDecorView().getWidth() == 1280, "input-mode chooser spans both eyes");
        }); screenshot("actual-input-mode-dialog");
        for (int index : new int[]{0, 1}) {
            if (index == 1) clickText("右触控板：鼠标 / 光标导航");
            main(() -> {
                dialog = activeDialog();
                View row = ((android.app.AlertDialog) dialog).getListView().getChildAt(index);
                int[] xy = new int[2]; row.getLocationInWindow(xy);
                tap(dialog.getWindow(), xy[0] + row.getWidth() / 2f + 640, xy[1] + row.getHeight() / 2f, -100);
            }); settle();
            main(() -> check(activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", false) == (index == 1),
                    "right-eye mode selection " + (index == 1 ? "TV" : "cursor")));
        }
        note("No media playback was started by this settings test.");
    }

    private android.widget.ListView dialogList() {
        ArrayList<View> views = new ArrayList<>(); collect(dialog.getWindow().getDecorView(), views);
        for (View view : views) if (view instanceof android.widget.ListView && view.isShown())
            return (android.widget.ListView) view;
        throw new AssertionError("Visible dialog ListView missing");
    }

    private void recoverySwipe(boolean down) {
        main(() -> {
            long now = SystemClock.uptimeMillis();
            dispatchTemple(dialog.getWindow(), 0, 1, 100, 100, now);
            dispatchTemple(dialog.getWindow(), 2, 1, 100, down ? 160 : 40, now);
            dispatchTemple(dialog.getWindow(), 1, 1, 100, down ? 160 : 40, now);
        });
        SystemClock.sleep(350);
    }

    private void loseListSelection() {
        // Android clears AbsListView's selected item when a physical touch enters touch mode.
        // Old direct-callback tests never exercised this framework transition.
        setInTouchMode(true);
        settle();
        main(() -> check(dialogList().isInTouchMode() && dialogList().getSelectedItemPosition() < 0,
                "framework touch mode cleared selected item while dialog is still open"));
    }

    private void recovery() {
        check(templeId != -100, "actual right-temple device discovered for synthetic events");
        main(() -> {
            activity.getSharedPreferences("rayneo_adaptation", 0).edit().putBoolean("television", true).commit();
            try { Class.forName("com.xx.blbl.rayneo.RayNeoSettings").getMethod("show", android.content.Context.class).invoke(null, activity); }
            catch (Exception error) { throw new RuntimeException(error); }
        });
        awaitDialog(); main(() -> dialog = activeDialog()); settle();
        main(() -> check(dialogList().getSelectedItemPosition() == 1, "mode chooser starts on saved navigation option"));
        loseListSelection();
        recoverySwipe(false);
        main(() -> check(dialogList().getSelectedItemPosition() == 0, "first swipe recovers saved item and moves to mouse option"));
        loseListSelection();
        main(() -> tap(dialog.getWindow(), 10, 10, templeId));
        SystemClock.sleep(550);
        main(() -> check(!dialog.isShowing() && !activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", true),
                "one tap after selection loss confirms newly selected mode"));

        android.content.SharedPreferences business = activity.getSharedPreferences("BLBL", 0);
        boolean hadQuality = business.contains("imageQualityLevel");
        int oldQuality = business.getInt("imageQualityLevel", 0);
        try {
            main(() -> activity.getSharedPreferences("rayneo_adaptation", 0).edit().putBoolean("television", true).commit());
            clickId("button_setting"); clickText("图片质量");
            awaitDialog(); main(() -> dialog = activeDialog());
            main(() -> { dialogList().requestFocusFromTouch(); dialogList().setSelection(1); }); settle();
            loseListSelection(); recoverySwipe(false);
            main(() -> check(dialogList().getSelectedItemPosition() == 0, "actual settings list recovers and moves upward"));
            loseListSelection(); recoverySwipe(true);
            main(() -> check(dialogList().getSelectedItemPosition() == 1, "next settings gesture keeps position and moves downward"));
            loseListSelection();
            main(() -> tap(dialog.getWindow(), 10, 10, templeId)); SystemClock.sleep(550);
            main(() -> check(!dialog.isShowing() && business.getInt("imageQualityLevel", -1) == 1,
                    "settings single tap reaches original choice callback"));
        } finally {
            android.content.SharedPreferences.Editor edit = business.edit();
            if (hadQuality) edit.putInt("imageQualityLevel", oldQuality); else edit.remove("imageQualityLevel");
            edit.commit();
        }
        note("No playback; forced framework touch-mode loss and synthetic gestures only, physical operation not claimed.");
    }
    private void show(boolean cancelable) {
        main(() -> {
            dialog = new Dialog(activity);
            LinearLayout content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL); content.setBackgroundColor(0xff303030);
            TextView title = new TextView(activity); title.setText("BBLL 窗口验证 / 左右同一内容"); title.setTextColor(-1); title.setTextSize(20);
            confirm = new Button(activity); confirm.setText("确认一次"); confirm.setOnClickListener(v -> clicks++);
            content.addView(title); content.addView(confirm);
            dialog.setContentView(content); dialog.setCancelable(cancelable); dialog.setCanceledOnTouchOutside(cancelable);
            dialog.setOnCancelListener(value -> cancellations++);
            dialog.show(); dialog.getWindow().setLayout(500, -2); install(dialog);
        }); settle();
        long deadline = SystemClock.uptimeMillis() + 4000;
        final boolean[] ready = {false};
        do {
            main(() -> ready[0] = dialog.getWindow().getDecorView().hasWindowFocus() && confirm.getWidth() > 0
                    && !confirm.isLayoutRequested());
            if (!ready[0]) SystemClock.sleep(50);
        } while (!ready[0] && SystemClock.uptimeMillis() < deadline);
        check(ready[0], "Dialog attached, laid out and focused");
    }
    private void windows() {
        show(true);
        main(() -> check(dialog.getWindow().getDecorView().getWidth() == 1280, "Dialog spans physical 1280 px"));
        int[] bounds = new int[2]; main(() -> confirm.getLocationInWindow(bounds));
        main(() -> tap(dialog.getWindow(), bounds[0] + confirm.getWidth() / 2f + 640, bounds[1] + confirm.getHeight() / 2f, -100));
        main(() -> check(clicks == 1, "right-eye confirmation calls business listener exactly once"));
        main(() -> { dialog.getWindow().setLayout(1152, -2); install(dialog); }); settle();
        main(() -> check(dialog.getWindow().getDecorView().getWidth() == 1280, "later setLayout keeps eye spacing"));
        screenshot("dialog-stereo");
        main(() -> dialog.dismiss());
        main(() -> { dialog.show(); install(dialog); }); settle();
        main(() -> check(countNamed(dialog.getWindow().getDecorView(), "StereoLayout") == 1, "repeat show installs one stereo content root"));
        main(() -> tap(dialog.getWindow(), 1, 10, -100)); settle();
        main(() -> check(!dialog.isShowing() && cancellations == 1, "outside tap preserves cancel callback"));
        show(false);
        main(() -> tap(dialog.getWindow(), 1, 10, -100)); settle();
        main(() -> check(dialog.isShowing(), "noncancelable Dialog ignores outside tap"));
        main(() -> dialog.dismiss());
        if (templeId != -100) gestureWindows();
        popup();
        note("Physical temple/controller input: NOT TESTED; supplied MotionEvents are synthetic.");
    }

    private void gestureWindows() {
        clicks = 0; show(true);
        // Move the window's cursor through its own event path; do not rely on a global active-window guess.
        main(() -> {
            int[] xy = new int[2]; confirm.getLocationInWindow(xy);
            float targetX = xy[0] + confirm.getWidth() / 2f, targetY = xy[1] + confirm.getHeight() / 2f;
            long time = SystemClock.uptimeMillis();
            MotionEvent down = event(MotionEvent.ACTION_DOWN, 400, 400, templeId, time);
            MotionEvent move = event(MotionEvent.ACTION_MOVE, 400 + (targetX - dialog.getWindow().getDecorView().getWidth() / 4f) / 0.7f,
                    400 + (targetY - dialog.getWindow().getDecorView().getHeight() / 2f) / 0.7f, templeId, time);
            MotionEvent up = event(MotionEvent.ACTION_UP, move.getX(), move.getY(), templeId, time);
            try { dialog.getWindow().getCallback().dispatchTouchEvent(down); dialog.getWindow().getCallback().dispatchTouchEvent(move);
                dialog.getWindow().getCallback().dispatchTouchEvent(up); }
            finally { down.recycle(); move.recycle(); up.recycle(); }
            note("Gesture target=" + targetX + "," + targetY);
        });
        main(() -> tap(dialog.getWindow(), 10, 10, templeId));
        long deadline = SystemClock.uptimeMillis() + 1500;
        while (clicks == 0 && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
        main(() -> check(clicks == 1, "synthetic temple single tap executes without another input"));
        main(() -> tap(dialog.getWindow(), 10, 10, templeId));
        SystemClock.sleep(250);
        main(() -> tap(dialog.getWindow(), 10, 10, templeId));
        SystemClock.sleep(450);
        main(() -> check(clicks == 1 && !dialog.isShowing(), "250ms double tap returns without single click"));
        show(true); int before = clicks;
        main(() -> { tap(dialog.getWindow(), 10, 10, templeId); dialog.dismiss(); });
        SystemClock.sleep(420);
        main(() -> check(clicks == before, "dismiss cancels pending click"));
    }

    private void popup() {
        final PopupWindow[] popup = new PopupWindow[1];
        final int[] popupClicks = {0};
        final float[] swipeY = {Float.NaN, Float.NaN};
        main(() -> {
            try {
                Button button = new Button(activity); button.setText("播放器菜单窗口验证"); button.setOnClickListener(v -> popupClicks[0]++);
                button.setOnTouchListener((v, event) -> {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) swipeY[0] = event.getY();
                    if (event.getActionMasked() == MotionEvent.ACTION_UP) swipeY[1] = event.getY();
                    return false;
                });
                popup[0] = (PopupWindow) Class.forName("com.xx.blbl.rayneo.StereoPopupWindow")
                        .getConstructor(View.class, int.class, int.class, boolean.class).newInstance(button, 240, 80, true);
                popup[0].dismiss();
                popup[0].showAsDropDown(activity.getWindow().getDecorView(), 0, -100);
            } catch (Exception error) { throw new RuntimeException(error); }
        }); settle();
        if (templeId != -100) {
            main(() -> {
                long time = SystemClock.uptimeMillis();
                MotionEvent down = event(0, 10, 10, templeId, time), up = event(1, 10, 10, templeId, time);
                try { popup[0].getContentView().dispatchGenericMotionEvent(down); popup[0].getContentView().dispatchGenericMotionEvent(up); }
                finally { down.recycle(); up.recycle(); }
            });
            SystemClock.sleep(600);
            main(() -> check(popupClicks[0] == 1, "short Popup first temple tap works through generic motion without moving cursor"));
        }
        int previousClicks = popupClicks[0];
        main(() -> {
            check(popup[0].isShowing() && popup[0].getWidth() == 1280, "Popup constructor/dismiss-before-show and full-width geometry");
            View content = popup[0].getContentView();
            MotionEvent down = event(MotionEvent.ACTION_DOWN, 960, 40, -100, SystemClock.uptimeMillis());
            MotionEvent up = event(MotionEvent.ACTION_UP, 960, 40, -100, down.getDownTime());
            try { note("Popup touch accepted=" + content.dispatchTouchEvent(down) + "/" + content.dispatchTouchEvent(up)
                    + " bounds=" + content.getWidth() + "x" + content.getHeight()); } finally { down.recycle(); up.recycle(); }
            popup[0].setWidth(280); popup[0].update(activity.getWindow().getDecorView(), -700, -120, -1, -1);
            check(popup[0].getWidth() == 1280, "Popup width/update preserves two eye regions");
        }); settle();
        main(() -> check(popupClicks[0] == previousClicks + 1, "Popup right-eye content invokes callback once"));
        main(() -> {
            long now = SystemClock.uptimeMillis();
            swipeY[0] = swipeY[1] = Float.NaN;
            check(popup[0].getContentView().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0,
                    android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0, 0, templeId, 0)), "Popup receives temple media key");
        });
        long swipeDeadline = SystemClock.uptimeMillis() + 2500;
        while (Float.isNaN(swipeY[1]) && SystemClock.uptimeMillis() < swipeDeadline) SystemClock.sleep(50);
        main(() -> check(swipeY[1] < swipeY[0], "MEDIA_PREVIOUS retains upward swipe direction"));
        screenshot("popup-stereo");
        main(() -> { popup[0].dismiss(); popup[0].showAsDropDown(activity.getWindow().getDecorView(), 0, -100); }); settle();
        main(() -> { check(popup[0].isShowing(), "Popup repeated show"); popup[0].dismiss(); });
    }

    private void startup() {
        awaitDialog();
        main(() -> {
            dialog = activeDialog();
            check(dialog instanceof android.app.AlertDialog, "startup mode chooser is actual AlertDialog");
            check(dialog.getWindow().getDecorView().getWidth() == 1280, "startup mode chooser is stereo");
            check(!activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", false), "startup defaults to cursor");
            View row = ((android.app.AlertDialog) dialog).getListView().getChildAt(1);
            cursorTo(row);
        }); SystemClock.sleep(150); screenshot("startup-mode-cursor");
        main(() -> tap(dialog.getWindow(), 10, 10, templeId));
        long deadline = SystemClock.uptimeMillis() + 3000;
        while (!activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", false) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
        main(() -> check(activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", false) && !dialog.isShowing(), "cursor selects navigation globally"));
        SystemClock.sleep(300);
        main(() -> {
            check(activeDialog() == null, "startup chooser does not reopen when main window regains focus");
            try { Class.forName("com.xx.blbl.rayneo.RayNeoSettings").getMethod("show", android.content.Context.class).invoke(null, activity); }
            catch (Exception error) { throw new RuntimeException(error); }
        }); awaitDialog(); SystemClock.sleep(200);
        main(() -> {
            dialog = activeDialog();
            android.widget.ListView list = ((android.app.AlertDialog) dialog).getListView();
            note("Navigation chooser initial selected=" + list.getSelectedItemPosition());
            long now = SystemClock.uptimeMillis();
            dispatchTemple(dialog.getWindow(), 0, 1, 100, 100, now);
            dispatchTemple(dialog.getWindow(), 2, 1, 100, 40, now);
            dispatchTemple(dialog.getWindow(), 1, 1, 100, 40, now);
        }); SystemClock.sleep(450);
        main(() -> {
            check(((android.app.AlertDialog) dialog).getListView().getSelectedItemPosition() == 0, "temple upward swipe sends original key to chooser list");
            tap(dialog.getWindow(), 10, 10, templeId);
        });
        deadline = SystemClock.uptimeMillis() + 3000;
        while (activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", false) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
        main(() -> check(!activity.getSharedPreferences("rayneo_adaptation", 0).getBoolean("television", true) && !dialog.isShowing(), "navigation single tap selects cursor globally"));
        note("Mode selection uses application-process key injection; physical gestures remain unverified.");
    }

    private void cursorTo(View view) {
        int[] xy = new int[2]; view.getLocationInWindow(xy);
        try {
            long now = SystemClock.uptimeMillis();
            dispatchTemple(dialog.getWindow(), 0, 1, 400, 400, now);
            java.lang.reflect.Field activeField = Class.forName("com.xx.blbl.rayneo.RayNeoRuntime").getDeclaredField("active"); activeField.setAccessible(true);
            Object input = ((java.lang.ref.WeakReference<?>) activeField.get(null)).get();
            java.lang.reflect.Field fx = input.getClass().getDeclaredField("x"), fy = input.getClass().getDeclaredField("y"); fx.setAccessible(true); fy.setAccessible(true);
            note("Cursor before=" + fx.getFloat(input) + "," + fy.getFloat(input) + " view=" + xy[0] + "," + xy[1] + " size=" + view.getWidth() + "x" + view.getHeight());
            float dx = xy[0] + view.getWidth() / 2f - fx.getFloat(input), dy = xy[1] + view.getHeight() / 2f - fy.getFloat(input);
            dispatchTemple(dialog.getWindow(), 2, 1, 400 + dx / 0.7f, 400 + dy / 0.7f, now);
            dispatchTemple(dialog.getWindow(), 1, 1, 400 + dx / 0.7f, 400 + dy / 0.7f, now);
            note("Cursor after=" + fx.getFloat(input) + "," + fy.getFloat(input));
        } catch (Exception error) { throw new RuntimeException(error); }
    }
    private void firstConsent() {
        awaitDialog();
        main(() -> {
            dialog = activeDialog();
            check(dialog != null && dialog.isShowing() && dialog.findViewById(android.R.id.button2) != null, "actual first-run consent visible");
            check(dialog.getWindow().getDecorView().getWidth() == 1280, "actual first-run consent is stereo");
            View reject = dialog.findViewById(android.R.id.button2);
            note("Reject focused=" + reject.isFocused() + " touchFocusable=" + reject.isFocusableInTouchMode() + " touchMode=" + reject.isInTouchMode() + " class=" + reject.getClass().getName() + " click=" + reject.isClickable() + " listener=" + reject.hasOnClickListeners() + " enabled=" + reject.isEnabled() + " attached=" + reject.isAttachedToWindow() + " handler=" + reject.getHandler());
            cursorTo(reject);
        });
        SystemClock.sleep(120);
        screenshot("first-consent-cursor-reject");
        main(() -> tap(dialog.getWindow(), 10, 10, templeId));
        long rejectStart = SystemClock.uptimeMillis(), rejectDeadline = rejectStart + 5000;
        while (!activity.isFinishing() && SystemClock.uptimeMillis() < rejectDeadline) SystemClock.sleep(100);
        note("Reject tap to Activity finish observed ms=" + (SystemClock.uptimeMillis() - rejectStart));
        main(() -> { note("After tap showing=" + dialog.isShowing() + " rejectFocus=" + dialog.findViewById(android.R.id.button2).isFocused());

            check(activity.isFinishing(), "temple cursor clicks original Reject callback"); });
        activity = null;
        getTargetContext().startActivity(new Intent().setClassName(getTargetContext().getPackageName(), "com.xx.blbl.ui.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        long deadline = SystemClock.uptimeMillis() + 10000;
        while (activity == null && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
        if (activity == null) throw new AssertionError("Consent Activity did not reopen");
        awaitDialog();
        main(() -> { dialog = activeDialog(); check(dialog != null && dialog.isShowing(), "Reject preserves consent for next launch"); cursorTo(dialog.findViewById(android.R.id.button1)); });
        screenshot("first-consent-cursor-accept");
        main(() -> tap(dialog.getWindow(), 10, 10, templeId)); SystemClock.sleep(600);
        main(() -> check(!dialog.isShowing() && !activity.isFinishing(), "temple cursor clicks original Accept callback once"));
        note("Consent callbacks tested with synthetic temple motion; no video selected.");
        awaitDialog(); main(() -> activeDialog().cancel()); settle();
    }
    private void awaitDialog() {
        long deadline = SystemClock.uptimeMillis() + 8000;
        final boolean[] ready = {false};
        do {
            main(() -> { Dialog d = activeDialog(); ready[0] = d != null && d.isShowing() && d.getWindow().getDecorView().hasWindowFocus(); });
            if (!ready[0]) SystemClock.sleep(100);
        } while (!ready[0] && SystemClock.uptimeMillis() < deadline);
        check(ready[0], "actual Dialog has window focus");
    }
    private void dispatchTemple(Window window, int action, int count, float x, float y, long down) {
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            properties[i] = new MotionEvent.PointerProperties(); properties[i].id = i; properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords(); coords[i].x = x + i * 10; coords[i].y = y; coords[i].pressure = 1;
        }
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, count, properties, coords, 0, 0, 1, 1, templeId, 0, 0x5002, 0);
        try { window.getCallback().dispatchGenericMotionEvent(event); } finally { event.recycle(); }
    }
    private void twoFinger() {
        final float[] wheel = {0}; final int[] touches = {0}; clicks = 0;
        main(() -> {
            dialog = new Dialog(activity) {
                @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
                    if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) { wheel[0] += event.getAxisValue(MotionEvent.AXIS_VSCROLL); return true; }
                    return super.dispatchGenericMotionEvent(event);
                }
            };
            confirm = new Button(activity); confirm.setText("双指滚动与鼠标验证"); confirm.setOnClickListener(v -> clicks++);
            confirm.setOnTouchListener((v, event) -> { touches[0]++; return false; });
            dialog.setContentView(confirm); dialog.show(); dialog.getWindow().setLayout(500, 120); install(dialog);
        }); SystemClock.sleep(350);
        main(() -> {
            long now = SystemClock.uptimeMillis();
            tap(dialog.getWindow(), 20, 20, templeId);
            dispatchTemple(dialog.getWindow(), 0, 1, 100, 100, now);
            dispatchTemple(dialog.getWindow(), 5 | 256, 2, 100, 100, now);
            dispatchTemple(dialog.getWindow(), 2, 2, 100, 52, now);
            dialog.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0, 0, templeId, 0));
            dispatchTemple(dialog.getWindow(), 6 | 256, 2, 100, 52, now);
            dispatchTemple(dialog.getWindow(), 2, 1, 500, 200, now);
            dispatchTemple(dialog.getWindow(), 1, 1, 500, 200, now);
        }); SystemClock.sleep(450);
        main(() -> check(wheel[0] == -2 && clicks == 0 && touches[0] == 0, "two-finger scroll reaches original Dialog callback once; no cursor click or media duplicate"));
        main(() -> {
            tap(dialog.getWindow(), 20, 20, templeId);
            long now = SystemClock.uptimeMillis();
            MotionEvent down = event(0, 320, 60, -100, now), up = event(1, 320, 60, -100, now);
            down.setSource(InputDevice.SOURCE_MOUSE); up.setSource(InputDevice.SOURCE_MOUSE);
            try { dialog.getWindow().getCallback().dispatchTouchEvent(down); dialog.getWindow().getCallback().dispatchTouchEvent(up); }
            finally { down.recycle(); up.recycle(); }
        }); SystemClock.sleep(450);
        main(() -> check(clicks == 1, "external mouse click stays immediate and cancels delayed temple click"));
        SystemClock.sleep(300);
        main(() -> {
            long now = SystemClock.uptimeMillis();
            dialog.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0, 0, templeId, 0));
            dispatchTemple(dialog.getWindow(), 3, 1, 100, 100, now);
        }); SystemClock.sleep(250);
        main(() -> check(touches[0] == 2, "temple CANCEL cancels delayed media swipe"));
        main(() -> tap(dialog.getWindow(), 20, 20, templeId)); SystemClock.sleep(280);
        main(() -> {
            long now = SystemClock.uptimeMillis();
            dialog.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0, 0, templeId, 0));
        }); SystemClock.sleep(45);
        main(() -> {
            check(clicks == 1, "media key cancels tap before the 320ms click deadline");
            dispatchTemple(dialog.getWindow(), 3, 1, 100, 100, SystemClock.uptimeMillis());
        }); SystemClock.sleep(200);
        main(() -> {
            long now = SystemClock.uptimeMillis();
            dialog.getWindow().getCallback().dispatchKeyEvent(new android.view.KeyEvent(now, now, 0, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0, 0, templeId, 0));
        }); SystemClock.sleep(90);
        final int[] afterCancel = {0};
        main(() -> { dispatchTemple(dialog.getWindow(), 3, 1, 100, 100, SystemClock.uptimeMillis()); afterCancel[0] = touches[0]; });
        SystemClock.sleep(180);
        main(() -> check(touches[0] == afterCancel[0] && clicks == 1, "CANCEL terminates active swipe without late MOVE or UP"));
        main(() -> dialog.dismiss());
        note("Physical temple and Bluetooth mouse hardware: NOT TESTED.");
    }

    private void screenshot(String name) {
        Bitmap screenshot = getUiAutomation().takeScreenshot();
        if (screenshot == null) throw new AssertionError("Screenshot missing");
        File directory = new File(activity.getExternalFilesDir(null), "rayneo-window-validation");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new AssertionError("Screenshot directory creation failed");
        try (FileOutputStream out = new FileOutputStream(new File(directory, name + ".png"))) {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (Exception error) { throw new RuntimeException(error); }
        finally { screenshot.recycle(); }
    }
    private static void collect(View view, ArrayList<View> out) {
        out.add(view); if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) collect(((ViewGroup) view).getChildAt(i), out);
    }
    private static int countNamed(View view, String name) {
        ArrayList<View> views = new ArrayList<>(); collect(view, views); int count = 0;
        for (View v : views) if (v.getClass().getSimpleName().equals(name)) count++; return count;
    }
    private static MotionEvent event(int action, float x, float y, int device, long downTime) {
        MotionEvent.PointerProperties properties = new MotionEvent.PointerProperties(); properties.id = 0; properties.toolType = MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords(); coords.x = x; coords.y = y; coords.pressure = 1; coords.size = 1;
        return MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, 1, new MotionEvent.PointerProperties[]{properties},
                new MotionEvent.PointerCoords[]{coords}, 0, 0, 1, 1, device, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    }
    private static void tap(Window window, float x, float y, int device) {
        long time = SystemClock.uptimeMillis();
        MotionEvent down = event(MotionEvent.ACTION_DOWN, x, y, device, time), up = event(MotionEvent.ACTION_UP, x, y, device, time);
        try { window.getCallback().dispatchTouchEvent(down); window.getCallback().dispatchTouchEvent(up); }
        finally { down.recycle(); up.recycle(); }
    }
}
