package com.xx.blbl.ui.view.keyboard;

import android.content.Context;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.view.ViewTreeObserver;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.ContextCompat;
import com.xx.blbl.R;
import java.util.ArrayList;
import java.util.List;

/**
 * Search keyboard used by the search page.
 *
 * <p>Two layouts share the same header and footer: the T9 keypad
 * ({@code layout_key}, nine keys with a letter chooser) and the QWERTY keypad
 * ({@code layout_key_qwe}, thirty-six keys).  The active layout is restored
 * from the {@code isT9Keyboard} preference and persisted whenever the user
 * switches.</p>
 */
public final class KeyboardView extends LinearLayout
        implements View.OnClickListener, ViewTreeObserver.OnGlobalLayoutListener {

    private static final String PREFERENCES = "BLBL";
    private static final String PREFERENCE_T9 = "isT9Keyboard";

    private static final long FOCUS_ANIMATION_DURATION_MS = 600L;
    private static final float FOCUS_SCALE = 1.1f;
    private static final float NORMAL_SCALE = 1.0f;

    private static final String[] QWERTY_KEYS = {
            "A", "B", "C", "D", "E", "F",
            "G", "H", "I", "J", "K", "L",
            "M", "N", "O", "P", "Q", "R",
            "S", "T", "U", "V", "W", "X",
            "Y", "Z", "1", "2", "3", "4",
            "5", "6", "7", "8", "9", "0"
    };

    private static final String[] T9_KEYS = {
            "\n0/1", "2\nABC", "3\nDEF",
            "4\nGHI", "5\nJKL", "6\nMNO",
            "7\nPQRS", "8\nTUV", "9\nWXYZ"
    };

    private final OvershootInterpolator focusInterpolator = new OvershootInterpolator();

    private final LinearLayout.LayoutParams keypadParams =
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
    private final LinearLayout.LayoutParams rowParams =
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
    private final LinearLayout.LayoutParams keyParams =
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);

    private final List<View> t9KeyContainers = new ArrayList<>();

    private int keyboardHeight;
    private LinearLayout keypad;
    private boolean t9Mode = true;
    private boolean dispatchKeyDel = true;
    private boolean squareKey;
    private boolean squareApplied;
    private View selectedKeyContainer;
    private View header;
    private View footer;
    private AppCompatTextView clearButton;
    private AppCompatTextView backButton;
    private AppCompatTextView qweButton;
    private AppCompatTextView t9Button;
    private com.xx.blbl.ui.view.keyboard.SearchKeyboardListener keySelectListener;

    public KeyboardView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);

        setOrientation(VERTICAL);
        rowParams.weight = 1.0f;
        keyParams.weight = 1.0f;
        getViewTreeObserver().addOnGlobalLayoutListener(this);
        setClipChildren(false);

        try {
            t9Mode = getContext()
                    .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                    .getBoolean(PREFERENCE_T9, true);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    /**
     * Builds the QWERTY keypad.  Kept under its shipped name because the
     * original class exposes it publicly.
     */
    public final void showQwertyKeypad() {
        if (keypad != null) {
            keypad.removeAllViews();
        }
        rowParams.setMargins(0, 10, 0, 0);
        keyParams.setMargins(5, 0, 5, 0);

        for (int row = 0; row < 6; row++) {
            LinearLayout rowLayout = new LinearLayout(getContext());
            rowLayout.setOrientation(HORIZONTAL);
            for (int column = 0; column < 6; column++) {
                TextView key = (TextView) LayoutInflater.from(getContext())
                        .inflate(R.layout.layout_key_qwe, null)
                        .findViewById(R.id.button_key_qwe);
                key.setText(QWERTY_KEYS[(row * 6) + column]);
                rowLayout.addView(key, keyParams);
                key.setOnClickListener(this);
                key.setOnFocusChangeListener(new FocusScaleListener(key));
            }
            if (keypad != null) {
                keypad.addView(rowLayout, rowParams);
            }
        }
        t9Mode = false;
    }

    /**
     * Builds the T9 keypad.  Kept under its shipped name because the original
     * class exposes it publicly.
     */
    public final void showT9Keypad() {
        if (keypad != null) {
            keypad.removeAllViews();
        }
        rowParams.setMargins(0, 15, 0, 0);
        keyParams.setMargins(10, 0, 10, 0);
        t9KeyContainers.clear();

        for (int row = 0; row < 3; row++) {
            LinearLayout rowLayout = new LinearLayout(getContext());
            rowLayout.setOrientation(HORIZONTAL);
            rowLayout.setClipChildren(false);
            for (int column = 0; column < 3; column++) {
                View container = LayoutInflater.from(getContext())
                        .inflate(R.layout.layout_key, null);
                TextView key = (TextView) container.findViewById(R.id.button_key);
                int index = (row * 3) + column;
                key.setText(T9_KEYS[index]);

                View select = container.findViewById(R.id.view_select);
                select.setVisibility(GONE);
                key.setOnClickListener(new T9KeyController(select, index));

                rowLayout.addView(container, keyParams);
                key.setOnFocusChangeListener(new FocusScaleListener(key));
                t9KeyContainers.add(container);
            }
            if (keypad != null) {
                keypad.addView(rowLayout, rowParams);
            }
        }
        t9Mode = true;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (dispatchKeyDel
                && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_DEL
                && keySelectListener != null) {
            keySelectListener.onBackspace();
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_BACK
                && t9Mode
                && selectedKeyContainer != null) {
            View select = selectedKeyContainer.findViewById(R.id.view_select);
            TextView key = (TextView) selectedKeyContainer.findViewById(R.id.button_key);
            if (select != null && key != null && select.getVisibility() == VISIBLE) {
                key.setVisibility(VISIBLE);
                select.setVisibility(GONE);
                key.requestFocus();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onClick(View view) {
        int id = view.getId();

        if (id == R.id.button_back) {
            if (keySelectListener != null) {
                keySelectListener.onBackspace();
            }
        } else if (id == R.id.button_clear) {
            if (keySelectListener != null) {
                keySelectListener.clearSearchInput();
            }
        } else if (id == R.id.button_key_qwe) {
            if (keySelectListener != null) {
                keySelectListener.onAppendText(((TextView) view).getText().toString().trim());
            }
            view.requestFocus();
        } else if (id == R.id.button_qwe) {
            if (t9Mode) {
                if (qweButton != null) {
                    qweButton.setTextColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
                }
                if (t9Button != null) {
                    t9Button.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
                }
                showQwertyKeypad();
                getContext()
                        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(PREFERENCE_T9, false)
                        .apply();
            }
        } else if (id == R.id.button_search) {
            if (keySelectListener != null) {
                keySelectListener.submitSearchInput();
            }
        } else if (id == R.id.button_t9) {
            if (!t9Mode) {
                if (t9Button != null) {
                    t9Button.setTextColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
                }
                if (qweButton != null) {
                    qweButton.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
                }
                showT9Keypad();
                getContext()
                        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(PREFERENCE_T9, true)
                        .apply();
            }
        }
    }

    @Override
    public void onGlobalLayout() {
        if (squareApplied) {
            return;
        }
        getViewTreeObserver().removeOnGlobalLayoutListener(this);
        keyboardHeight = getHeight();

        header = LayoutInflater.from(getContext()).inflate(R.layout.layout_keybord_header, null);
        addView(header);
        if (squareKey) {
            ViewTreeObserver observer = header.getViewTreeObserver();
            if (observer != null) {
                observer.addOnGlobalLayoutListener(new SquareKeyLayoutListener(header));
            }
        }

        footer = LayoutInflater.from(getContext()).inflate(R.layout.layout_keybord_footer, null);
        addView(footer);
        if (squareKey) {
            ViewTreeObserver observer = footer.getViewTreeObserver();
            if (observer != null) {
                observer.addOnGlobalLayoutListener(new SquareKeyLayoutListener(footer));
            }
        }

        setClipChildren(false);

        keypad = new LinearLayout(getContext());
        keypad.setOrientation(VERTICAL);
        keypad.setClipChildren(false);
        keypad.setElevation(20.0f);
        keypadParams.height = 0;
        keypadParams.weight = 1.0f;
        addView(keypad, 1, keypadParams);

        if (t9Mode) {
            showT9Keypad();
        } else {
            showQwertyKeypad();
        }

        clearButton = (AppCompatTextView) findViewById(R.id.button_clear);
        backButton = (AppCompatTextView) findViewById(R.id.button_back);
        qweButton = (AppCompatTextView) findViewById(R.id.button_qwe);
        t9Button = (AppCompatTextView) findViewById(R.id.button_t9);
        AppCompatTextView searchButton =
                (AppCompatTextView) findViewById(R.id.button_search);

        if (searchButton != null) {
            searchButton.setOnClickListener(this);
        }
        if (clearButton != null) {
            clearButton.setOnClickListener(this);
        }
        if (t9Button != null) {
            t9Button.setOnClickListener(this);
        }
        if (qweButton != null) {
            qweButton.setOnClickListener(this);
        }
        if (backButton != null) {
            backButton.setOnClickListener(this);
        }

        if (t9Mode) {
            if (t9Button != null) {
                t9Button.setTextColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
            }
        } else if (qweButton != null) {
            qweButton.setTextColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
        }
    }

    public final void setDispatchKeyDel(boolean dispatchKeyDel) {
        this.dispatchKeyDel = dispatchKeyDel;
    }

    public final void setKeySelectListener(com.xx.blbl.ui.view.keyboard.SearchKeyboardListener listener) {
        this.keySelectListener = listener;
    }

    public final void setSquareKey(boolean squareKey) {
        this.squareKey = squareKey;
    }

    /** Scales a key up while it has focus and back to normal when it leaves. */
    private final class FocusScaleListener implements View.OnFocusChangeListener {

        private final TextView target;

        FocusScaleListener(TextView target) {
            this.target = target;
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            float scale = hasFocus ? FOCUS_SCALE : NORMAL_SCALE;
            ViewPropertyAnimator animator = target.animate()
                    .scaleX(scale)
                    .scaleY(scale)
                    .setDuration(FOCUS_ANIMATION_DURATION_MS);
            if (hasFocus) {
                animator.setInterpolator(focusInterpolator);
            }
            animator.start();
        }
    }

    /**
     * Handles one T9 key: opens the letter chooser above it, types the chosen
     * letter and restores the key.
     */
    private final class T9KeyController
            implements View.OnClickListener, View.OnFocusChangeListener {

        private final View selectView;
        private final int index;
        private View selectedKey;
        private TextView center;
        private TextView top;
        private TextView left;
        private TextView right;
        private TextView bottom;

        T9KeyController(View selectView, int index) {
            this.selectView = selectView;
            this.index = index;
        }

        @Override
        public void onClick(View view) {
            if (index < 0 || index >= t9KeyContainers.size()) {
                return;
            }
            selectedKey = view;
            selectedKeyContainer = t9KeyContainers.get(index);

            view.setVisibility(GONE);
            selectView.setVisibility(VISIBLE);

            center = (TextView) selectView.findViewById(R.id.button_center);
            top = (TextView) selectView.findViewById(R.id.button_top);
            left = (TextView) selectView.findViewById(R.id.button_left);
            right = (TextView) selectView.findViewById(R.id.button_right);
            bottom = (TextView) selectView.findViewById(R.id.button_bottom);

            bindLetters();

            if (center != null) {
                center.requestFocus();
                center.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View letter) {
                        typeLetter((TextView) letter);
                        closeSelector();
                    }
                });
            }
            if (top != null) {
                top.setOnFocusChangeListener(this);
            }
            if (left != null) {
                left.setOnFocusChangeListener(this);
            }
            if (right != null) {
                right.setOnFocusChangeListener(this);
            }
            if (bottom != null) {
                bottom.setOnFocusChangeListener(this);
            }
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            if (!hasFocus) {
                return;
            }
            typeLetter((TextView) view);
            closeSelector();
        }

        private void bindLetters() {
            switch (index) {
                case 0:
                    setLetter(center, "0");
                    setLetter(top, "1");
                    hideLetter(left);
                    hideLetter(right);
                    hideLetter(bottom);
                    break;
                case 1:
                    setLetter(center, "2");
                    setLetter(top, "B");
                    setLetter(left, "A");
                    setLetter(right, "C");
                    hideLetter(bottom);
                    break;
                case 2:
                    setLetter(center, "3");
                    setLetter(top, "E");
                    setLetter(left, "D");
                    setLetter(right, "F");
                    hideLetter(bottom);
                    break;
                case 3:
                    setLetter(center, "4");
                    setLetter(top, "H");
                    setLetter(left, "G");
                    setLetter(right, "I");
                    hideLetter(bottom);
                    break;
                case 4:
                    setLetter(center, "5");
                    setLetter(top, "K");
                    setLetter(left, "J");
                    setLetter(right, "L");
                    hideLetter(bottom);
                    break;
                case 5:
                    setLetter(center, "6");
                    setLetter(top, "N");
                    setLetter(left, "M");
                    setLetter(right, "O");
                    hideLetter(bottom);
                    break;
                case 6:
                    setLetter(center, "7");
                    setLetter(top, "Q");
                    setLetter(left, "P");
                    setLetter(right, "R");
                    setLetter(bottom, "S");
                    break;
                case 7:
                    setLetter(center, "8");
                    setLetter(top, "U");
                    setLetter(left, "T");
                    setLetter(right, "V");
                    hideLetter(bottom);
                    break;
                case 8:
                    setLetter(center, "9");
                    setLetter(top, "X");
                    setLetter(left, "W");
                    setLetter(right, "Y");
                    setLetter(bottom, "Z");
                    break;
                default:
                    break;
            }
        }

        private void setLetter(TextView view, String text) {
            if (view != null) {
                view.setText(text);
                view.setVisibility(VISIBLE);
            }
        }

        private void hideLetter(TextView view) {
            if (view != null) {
                view.setVisibility(INVISIBLE);
            }
        }

        private void typeLetter(TextView view) {
            if (keySelectListener != null) {
                keySelectListener.onAppendText(view.getText().toString().trim());
            }
        }

        private void closeSelector() {
            selectView.setVisibility(GONE);
            if (selectedKey != null) {
                selectedKey.setVisibility(VISIBLE);
                selectedKey.requestFocus();
            }
        }
    }

    /**
     * Shrinks the keyboard to a square once the header and footer have been
     * measured.  Only used when {@link #setSquareKey(boolean)} is enabled.
     */
    private final class SquareKeyLayoutListener
            implements ViewTreeObserver.OnGlobalLayoutListener {

        private final View anchor;

        SquareKeyLayoutListener(View anchor) {
            this.anchor = anchor;
        }

        @Override
        public void onGlobalLayout() {
            if (anchor != null) {
                ViewTreeObserver observer = anchor.getViewTreeObserver();
                if (observer != null) {
                    observer.removeOnGlobalLayoutListener(this);
                }
            }

            if (footer == null || header == null) {
                return;
            }
            if (footer.getHeight() == 0) {
                return;
            }
            if (header.getHeight() == 0) {
                return;
            }
            if (squareApplied) {
                return;
            }

            keyboardHeight = keyboardHeight - header.getHeight() - footer.getHeight();
            rowParams.width = keyboardHeight;
            rowParams.height = ViewGroup.LayoutParams.MATCH_PARENT;
            setLayoutParams(rowParams);
            squareApplied = true;
        }
    }
}
