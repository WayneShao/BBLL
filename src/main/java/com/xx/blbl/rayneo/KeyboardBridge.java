package com.xx.blbl.rayneo;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import io.github.wayneshao.rayneo.ime.EmbeddedInput;
import io.github.wayneshao.rayneo.ime.KeyboardSurface;
import io.github.wayneshao.rayneo.ime.NativeEditor;

/** BBLL-specific glue only. Existing app keyboard and search listeners remain owned by BBLL. */
public final class KeyboardBridge {
    private static final int APP_KEYBOARD = 0x7e00bb20;
    private static final EmbeddedInput.Host HOST = new EmbeddedInput.Host() {
        @Override public void attachInput(Dialog dialog, KeyboardSurface surface) { RayNeoRuntime.installInputDialog(dialog, surface); }
    };
    private KeyboardBridge() { }
    public static void bind(EditText editor) {
        if (RayNeoRuntime.enabled(editor.getContext())) editor.setShowSoftInputOnFocus(false);
    }
    public static boolean open(View view) {
        if (!(view instanceof EditText) || !RayNeoRuntime.enabled(view.getContext()) || Boolean.TRUE.equals(view.getTag(APP_KEYBOARD))) return false;
        return EmbeddedInput.show(new NativeEditor((EditText) view), HOST);
    }
    public static boolean key(EditText view, android.view.KeyEvent event) {
        if (event.getKeyCode() != android.view.KeyEvent.KEYCODE_DPAD_CENTER || !RayNeoRuntime.enabled(view.getContext())
                || Boolean.TRUE.equals(view.getTag(APP_KEYBOARD))) return false;
        if (event.getAction() == android.view.KeyEvent.ACTION_UP && !event.isCanceled()) open(view);
        return true;
    }
    public static boolean showSoftInput(InputMethodManager manager, View view, int flags) {
        if (view == null || !RayNeoRuntime.enabled(view.getContext())) return manager.showSoftInput(view, flags);
        if (Boolean.TRUE.equals(view.getTag(APP_KEYBOARD))) return true;
        // The original request can arrive during inflation/focus. Wait until the actual owner is attached.
        if (!view.isAttachedToWindow()) { view.post(() -> open(view)); return true; }
        return open(view);
    }
    public static void keepAppKeyboard(View root) {
        if (root instanceof EditText) root.setTag(APP_KEYBOARD, Boolean.TRUE);
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) keepAppKeyboard(((ViewGroup) root).getChildAt(i));
    }
    public static EmbeddedInput.Host host() { return HOST; }
}
