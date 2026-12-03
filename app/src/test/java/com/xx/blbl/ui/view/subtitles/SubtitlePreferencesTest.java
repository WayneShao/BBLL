package com.xx.blbl.ui.view.subtitles;

import static org.junit.Assert.assertEquals;

import android.app.Application;
import android.content.SharedPreferences;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SubtitlePreferencesTest {

    private Application application;
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        prefs = application.getSharedPreferences(SubtitlePreferences.FILE, 0);
        prefs.edit().clear().commit();
    }

    @Test
    public void unsetValuesUseTheShippedDefaults() {
        SubtitleStyle style = SubtitlePreferences.load(application);
        assertEquals(SubtitleStyle.DEFAULT_BACKGROUND_ALPHA, style.getBackgroundAlpha());
        assertEquals(SubtitleStyle.DEFAULT_BOTTOM_OFFSET_DP, style.getBottomOffsetDp());
    }

    @Test
    public void savedValuesAreLoadedBack() {
        SubtitlePreferences.save(application, new SubtitleStyle(191, 24));
        SubtitleStyle style = SubtitlePreferences.load(application);
        assertEquals(191, style.getBackgroundAlpha());
        assertEquals(24, style.getBottomOffsetDp());
    }

    @Test
    public void storedOutOfRangeValuesAreClamped() {
        prefs.edit()
                .putInt(SubtitlePreferences.KEY_BACKGROUND_ALPHA, 999)
                .putInt(SubtitlePreferences.KEY_BOTTOM_OFFSET_DP, -12)
                .commit();

        SubtitleStyle style = SubtitlePreferences.load(application);
        assertEquals(255, style.getBackgroundAlpha());
        assertEquals(0, style.getBottomOffsetDp());
    }

    @Test
    public void aWronglyTypedValueFallsBackInsteadOfCrashing() {
        prefs.edit()
                .putString(SubtitlePreferences.KEY_BACKGROUND_ALPHA, "not an integer")
                .putString(SubtitlePreferences.KEY_BOTTOM_OFFSET_DP, "16")
                .commit();

        SubtitleStyle style = SubtitlePreferences.load(application);
        assertEquals(SubtitleStyle.DEFAULT_BACKGROUND_ALPHA, style.getBackgroundAlpha());
        assertEquals(SubtitleStyle.DEFAULT_BOTTOM_OFFSET_DP, style.getBottomOffsetDp());
    }

    @Test
    public void savingNullIsIgnored() {
        SubtitlePreferences.save(application, null);
        assertEquals(SubtitleStyle.DEFAULT_BACKGROUND_ALPHA,
                SubtitlePreferences.load(application).getBackgroundAlpha());
    }
}
