package com.xx.blbl.focus.tests;

import android.app.Activity;
import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import com.xx.blbl.rayneo.KeyboardBridge;
import com.xx.blbl.rayneo.RayNeoRuntime;
import io.github.wayneshao.rayneo.ime.EditorTarget;
import io.github.wayneshao.rayneo.ime.EmbeddedInput;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1280dp-h480dp-land-mdpi",
        instrumentedPackages={"com.xx.blbl.rayneo"},
        shadows={KeyboardEntryTest.RayNeoDevice.class, KeyboardEntryTest.KeyboardRequest.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class KeyboardEntryTest {
    static int opens;
    @Implements(value=RayNeoRuntime.class, isInAndroidSdk=false)
    public static class RayNeoDevice { @Implementation protected static boolean enabled(Context c) { return true; } }
    @Implements(value=EmbeddedInput.class, isInAndroidSdk=false)
    public static class KeyboardRequest {
        @Implementation protected static boolean show(EditorTarget target, EmbeddedInput.Host host) { opens++; return true; }
    }
    Activity activity; EditText field; LinearLayout originalPage;
    @Before public void setup() {
        opens = 0; activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        originalPage = new LinearLayout(activity); field = new EditText(activity); originalPage.addView(field); activity.setContentView(originalPage);
        KeyboardBridge.keepAppKeyboard(originalPage);
    }
    @Test public void t9PageDoesNotOpenReplacementAutomatically() {
        KeyboardBridge.showSoftInput((InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE), field, 0);
        assertEquals(0, opens); assertEquals(1, originalPage.getChildCount());
    }
    @Test public void explicitClickOnT9PageEditorCanOpenReplacement() {
        assertTrue(KeyboardBridge.open(field)); assertEquals(1, opens); assertSame(field, originalPage.getChildAt(0));
    }
    @Test public void explicitConfirmOnT9PageEditorOpensOnlyOnUp() {
        assertTrue(KeyboardBridge.key(field, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))); assertEquals(0, opens);
        assertTrue(KeyboardBridge.key(field, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))); assertEquals(1, opens);
    }
}
