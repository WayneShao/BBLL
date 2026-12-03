package com.xx.blbl.ui.view.subtitles;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists {@link SubtitleStyle} in the app's existing {@code BLBL}
 * preferences file.
 *
 * <p>Reads are defensive: values stored by an older build (or by hand) may be
 * out of range or of the wrong type.  An unusable value falls back to the
 * shipped default instead of failing playback setup.</p>
 */
public final class SubtitlePreferences {

    static final String FILE = "BLBL";
    static final String KEY_BACKGROUND_ALPHA = "subtitleStyleBackgroundAlpha";
    static final String KEY_BOTTOM_OFFSET_DP = "subtitleStyleBottomOffsetDp";

    private SubtitlePreferences() {
    }

    public static SubtitleStyle load(Context context) {
        SharedPreferences prefs = preferences(context);
        int alpha = SubtitleStyle.DEFAULT_BACKGROUND_ALPHA;
        int bottom = SubtitleStyle.DEFAULT_BOTTOM_OFFSET_DP;
        try {
            alpha = prefs.getInt(KEY_BACKGROUND_ALPHA, alpha);
        } catch (ClassCastException ignored) {
            // Stored under this key with another type; keep the default.
        }
        try {
            bottom = prefs.getInt(KEY_BOTTOM_OFFSET_DP, bottom);
        } catch (ClassCastException ignored) {
            // Stored under this key with another type; keep the default.
        }
        return new SubtitleStyle(alpha, bottom);
    }

    public static void save(Context context, SubtitleStyle style) {
        if (style == null) {
            return;
        }
        preferences(context).edit()
                .putInt(KEY_BACKGROUND_ALPHA, style.getBackgroundAlpha())
                .putInt(KEY_BOTTOM_OFFSET_DP, style.getBottomOffsetDp())
                .apply();
    }

    private static SharedPreferences preferences(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
