package com.xx.blbl.ui.view.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.xx.blbl.R;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Guards the search keyboard controls: the T9 keypad and its letter chooser,
 * the QWERTY/T9 switch together with its persisted preference, the physical
 * delete key and the back key that closes an open chooser.
 *
 * <p>The keyboard is driven directly instead of through a window, so the test
 * does not depend on a layout pass.  The page that owns the search input is
 * replaced by a recording {@code s5.a}, so every button is observed through the
 * interface the keyboard actually uses.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class KeyboardViewTest {

    private static final String PREFERENCES = "BLBL";
    private static final String PREFERENCE_T9 = "isT9Keyboard";

    private Activity activity;
    private KeyboardView keyboard;
    private RecordingListener listener;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        listener = new RecordingListener();
    }

    @Test
    public void t9KeypadShowsThreeRowsAndTheChooserTypesALetter() {
        createKeyboard();

        ViewGroup keypad = keypad();
        assertEquals("T9 keypad has three rows", 3, keypad.getChildCount());
        assertEquals("each T9 row has three keys", 3,
                ((ViewGroup) keypad.getChildAt(0)).getChildCount());

        View container = t9Key(1);
        TextView key = container.findViewById(R.id.button_key);
        View select = container.findViewById(R.id.view_select);
        assertEquals("2\nABC", key.getText().toString());
        assertEquals("the chooser starts hidden", View.GONE, select.getVisibility());

        key.performClick();
        assertEquals("the chooser opens over the key", View.VISIBLE, select.getVisibility());
        assertEquals("the plain key hides while choosing", View.GONE, key.getVisibility());

        TextView left = select.findViewById(R.id.button_left);
        assertEquals("A", left.getText().toString());
        assertTrue("a chooser letter can take focus", left.requestFocus());

        assertEquals("the focused letter is typed once", 1, listener.typed.size());
        assertEquals("A", listener.typed.get(0));
        assertEquals("the chooser closes after typing", View.GONE, select.getVisibility());
        assertEquals("the plain key comes back", View.VISIBLE, key.getVisibility());
    }

    @Test
    public void backKeyClosesTheOpenChooser() {
        createKeyboard();

        View container = t9Key(0);
        TextView key = container.findViewById(R.id.button_key);
        View select = container.findViewById(R.id.view_select);

        key.performClick();
        assertEquals(View.VISIBLE, select.getVisibility());

        assertTrue("back is consumed while the chooser is open",
                keyboard.dispatchKeyEvent(
                        new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)));
        assertEquals(View.GONE, select.getVisibility());
        assertEquals(View.VISIBLE, key.getVisibility());

        keyboard.dispatchKeyEvent(
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK));
        assertEquals("a closed chooser stays closed", View.GONE, select.getVisibility());
    }

    @Test
    public void deleteKeyReachesThePageOnlyWhileDispatchIsEnabled() {
        createKeyboard();

        keyboard.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
        assertEquals("delete key down deletes once", 1, listener.deletes);

        keyboard.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
        assertEquals("key up does not delete again", 1, listener.deletes);

        keyboard.setDispatchKeyDel(false);
        keyboard.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
        assertEquals("a disabled keyboard ignores delete", 1, listener.deletes);
    }

    @Test
    public void qwertySwitchRebuildsTheGridAndIsRemembered() {
        createKeyboard();

        keyboard.findViewById(R.id.button_qwe).performClick();

        ViewGroup keypad = keypad();
        assertEquals("QWERTY keypad has six rows", 6, keypad.getChildCount());
        ViewGroup firstRow = (ViewGroup) keypad.getChildAt(0);
        assertEquals("each QWERTY row has six keys", 6, firstRow.getChildCount());

        TextView a = (TextView) firstRow.getChildAt(0);
        assertEquals("A", a.getText().toString());
        a.performClick();
        assertEquals(1, listener.typed.size());
        assertEquals("A", listener.typed.get(0));
        assertTrue("a typed QWERTY key keeps focus", a.isFocused());

        assertFalse("the QWERTY choice is persisted",
                preferences().getBoolean(PREFERENCE_T9, true));

        keyboard.findViewById(R.id.button_t9).performClick();
        assertEquals("the T9 keypad comes back", 3, keypad().getChildCount());
        assertTrue("the T9 choice is persisted",
                preferences().getBoolean(PREFERENCE_T9, false));
    }

    @Test
    public void clearAndSearchButtonsReachThePageOnceEach() {
        createKeyboard();

        keyboard.findViewById(R.id.button_clear).performClick();
        assertEquals("clear reaches the page once", 1, listener.clears);
        assertEquals("clear does not submit", 0, listener.submits);
        assertEquals("clear uses the typed call only", 0, listener.legacyClears);

        keyboard.findViewById(R.id.button_search).performClick();
        assertEquals("search reaches the page once", 1, listener.submits);
        assertEquals("search does not clear again", 1, listener.clears);
        assertEquals("search uses the typed call only", 0, listener.legacySubmits);
    }

    @Test
    public void savedQwertyPreferenceRestoresTheQwertyKeypad() {
        preferences().edit().putBoolean(PREFERENCE_T9, false).commit();

        createKeyboard();

        assertEquals("a saved QWERTY choice is restored", 6, keypad().getChildCount());
    }

    @Test
    public void squareModeUsesTheHeightLeftByTheHeaderAndFooter() {
        keyboard = new KeyboardView(activity, null);
        keyboard.setSquareKey(true);
        keyboard.layout(0, 0, 300, 600);
        keyboard.onGlobalLayout();

        View header = keyboard.getChildAt(0);
        View footer = keyboard.getChildAt(2);
        assertNotNull(header);
        assertNotNull(footer);
        header.layout(0, 0, 300, 40);
        footer.layout(0, 0, 300, 60);
        header.getViewTreeObserver().dispatchOnGlobalLayout();

        assertEquals("the square is the height left after header and footer",
                500, keyboard.getLayoutParams().width);
    }

    private void createKeyboard() {
        keyboard = new KeyboardView(activity, null);
        keyboard.setKeySelectListener(listener);
        keyboard.layout(0, 0, 300, 600);
        keyboard.onGlobalLayout();
        activity.setContentView(keyboard);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private ViewGroup keypad() {
        assertEquals("header, keypad and footer are attached", 3, keyboard.getChildCount());
        return (ViewGroup) keyboard.getChildAt(1);
    }

    private View t9Key(int index) {
        ViewGroup row = (ViewGroup) keypad().getChildAt(index / 3);
        return row.getChildAt(index % 3);
    }

    private SharedPreferences preferences() {
        return activity.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    /** Records what the keyboard asks the search page to do. */
    private static final class RecordingListener implements com.xx.blbl.ui.view.keyboard.SearchKeyboardListener {

        private final List<String> typed = new ArrayList<>();
        private int deletes;
        private int clears;
        private int submits;
        private int legacyClears;
        private int legacySubmits;

        @Override
        public void onClearInput() {
            legacyClears++;
        }

        @Override
        public void onBackspace() {
            deletes++;
        }

        @Override
        public void onAppendText(String str) {
            typed.add(str);
        }

        @Override
        public void onSubmitSearch() {
            legacySubmits++;
        }

        @Override
        public void clearSearchInput() {
            clears++;
        }

        @Override
        public void submitSearchInput() {
            submits++;
        }
    }
}
