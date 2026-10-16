package io.github.wayneshao.rayneo.ime;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1280dp-h480dp-land-mdpi",
        instrumentedPackages={"io.github.wayneshao.rayneo.ime"}, shadows=KeyboardWindowTest.NoNativeEngine.class)
@LooperMode(LooperMode.Mode.PAUSED)
@org.robolectric.annotation.internal.DoNotInstrument
public class KeyboardWindowTest {
    @Implements(value=PinyinSession.class, isInAndroidSdk=false)
    @org.robolectric.annotation.internal.DoNotInstrument
    public static class NoNativeEngine {
        @Implementation public void __constructor__(Context context, PinyinSession.Listener listener) { }
        @Implementation public void close() { }
        @Implementation public boolean pending() { return false; }
    }
    private EditText editor() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().visible().get();
        EditText field = new EditText(a); field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS); a.setContentView(field);
        return field;
    }
    private Button find(View view, String text) {
        if (view instanceof Button && ((Button) view).getText().toString().equals(text)) return (Button) view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) { Button b = find(((ViewGroup) view).getChildAt(i), text); if (b != null) return b; }
        return null;
    }
    @Test public void actualKeyboardButtonAcceptsFirstMouseClickWithoutFocusOnlyTap() {
        EditText field = editor(); EmbeddedInput.show(new NativeEditor(field), null); ShadowLooper.idleMainLooper();
        Dialog dialog = ShadowDialog.getLatestDialog();
        try {
            Button button = find(dialog.getWindow().getDecorView(), "w"); assertNotNull(button); assertFalse(button.isFocusableInTouchMode());
            MotionEvent down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 15, 15, 0), up = MotionEvent.obtain(0, 40, MotionEvent.ACTION_UP, 15, 15, 0);
            button.dispatchTouchEvent(down); button.dispatchTouchEvent(up); ShadowLooper.idleMainLooper();
            assertEquals("w", field.getText().toString()); down.recycle(); up.recycle();
        } finally { dialog.dismiss(); }
    }
    @Test public void staleLogicalEditorCannotReuseOrCloseNewSessionOnSameView() {
        EditText field = editor(); EditorTarget first = session(field), second = session(field);
        EmbeddedInput.show(first, null); Dialog old = ShadowDialog.getLatestDialog();
        EmbeddedInput.show(second, null); Dialog current = ShadowDialog.getLatestDialog();
        try {
            assertNotSame(old, current); assertFalse(old.isShowing()); assertTrue(current.isShowing());
            EmbeddedInput.close(first); assertTrue(current.isShowing());
            EmbeddedInput.close(second); assertFalse(current.isShowing());
        } finally { current.dismiss(); old.dismiss(); }
    }
    private EditorTarget session(EditText field) {
        return new EditorTarget() {
            public View owner() { return field; }
            public Object identity() { return this; }
            public boolean valid() { return field.isAttachedToWindow(); }
            public boolean password() { return false; }
            public boolean preferAscii() { return true; }
            public String preview() { return ""; }
            public void commit(String text) { }
            public void delete() { }
            public void move(int direction) { }
            public void submit() { }
        };
    }
}
