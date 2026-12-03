package com.xx.blbl.danmaku;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.SharedPreferences;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class DanmakuDisplayOptionsTest {

    /**
     * Robolectric 4.12.2 cannot instrument JDK 23+ class files, so skip the
     * runner there instead of failing for an environment reason.
     */
    @BeforeClass
    public static void requireInstrumentableJvm() {
        Assume.assumeTrue("Robolectric 4.12.2 needs a JDK it can instrument (<= 22); run on JDK 17/21",
                jvmMajor() <= 22);
    }

    private static int jvmMajor() {
        String spec = System.getProperty("java.specification.version", "21");
        try {
            return spec.startsWith("1.") ? Integer.parseInt(spec.substring(2))
                    : Integer.parseInt(spec.split("\\.")[0]);
        } catch (NumberFormatException e) {
            return 21;
        }
    }

    private Application application;
    private SharedPreferences preferences;

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        preferences = application.getSharedPreferences(DanmakuDisplayOptions.FILE, 0);
        preferences.edit().clear().commit();
    }

    @Test
    public void shippedDefaultsReproduceTheOldRendering() {
        DanmakuDisplayOptions options = DanmakuDisplayOptions.load(application);
        assertTrue(options.isAllowScroll());
        assertEquals(DanmakuDisplayOptions.DENSITY_UNLIMITED, options.getDensityLevel());
        assertEquals(options, DanmakuDisplayOptions.defaults());
    }

    @Test
    public void savesAndLoadsBothValues() {
        DanmakuDisplayOptions saved = new DanmakuDisplayOptions(false,
                DanmakuDisplayOptions.DENSITY_DENSE);
        DanmakuDisplayOptions.save(application, saved);

        DanmakuDisplayOptions loaded = DanmakuDisplayOptions.load(application);
        assertEquals(saved, loaded);
        assertFalse(loaded.isAllowScroll());
        assertEquals(DanmakuDisplayOptions.DENSITY_DENSE, loaded.getDensityLevel());
    }

    @Test
    public void unknownDensityFallsBackToUnlimited() {
        preferences.edit().putInt(DanmakuDisplayOptions.KEY_DENSITY_LEVEL, 99).commit();
        assertEquals(DanmakuDisplayOptions.DENSITY_UNLIMITED,
                DanmakuDisplayOptions.load(application).getDensityLevel());

        DanmakuDisplayOptions.save(application, new DanmakuDisplayOptions(true, -4));
        assertEquals(DanmakuDisplayOptions.DENSITY_UNLIMITED,
                DanmakuDisplayOptions.load(application).getDensityLevel());
    }

    @Test
    public void wrongStoredTypeFallsBackPerKey() {
        preferences.edit()
                .putString(DanmakuDisplayOptions.KEY_ALLOW_SCROLL, "no")
                .putString(DanmakuDisplayOptions.KEY_DENSITY_LEVEL, "dense")
                .commit();

        DanmakuDisplayOptions options = DanmakuDisplayOptions.load(application);
        assertEquals(DanmakuDisplayOptions.defaults(), options);
    }

    @Test
    public void optionOrderIsStableForTheDialog() {
        int[] levels = DanmakuDisplayOptions.densityLevels();
        assertEquals(4, levels.length);
        assertEquals(DanmakuDisplayOptions.DENSITY_UNLIMITED, levels[0]);
        assertEquals(DanmakuDisplayOptions.DENSITY_LOOSE, levels[1]);
        assertEquals(DanmakuDisplayOptions.DENSITY_STANDARD, levels[2]);
        assertEquals(DanmakuDisplayOptions.DENSITY_DENSE, levels[3]);
        // Callers get a copy, so a dialog cannot rewrite the shared table.
        levels[0] = 42;
        assertEquals(DanmakuDisplayOptions.DENSITY_UNLIMITED,
                DanmakuDisplayOptions.densityLevels()[0]);
    }
}
