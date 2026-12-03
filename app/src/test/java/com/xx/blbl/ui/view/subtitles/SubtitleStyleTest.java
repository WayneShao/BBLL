package com.xx.blbl.ui.view.subtitles;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

/** Value rules for the options the dialog offers and for stored data. */
public class SubtitleStyleTest {

    @Test
    public void defaultsKeepTheShippedBackgroundAndPosition() {
        SubtitleStyle defaults = SubtitleStyle.defaults();
        assertEquals(0x77, defaults.getBackgroundAlpha());
        assertEquals(0, defaults.getBottomOffsetDp());
        assertNotEquals(0, defaults.getBackgroundAlpha());
    }

    @Test
    public void outOfRangeValuesAreClamped() {
        SubtitleStyle low = new SubtitleStyle(-40, -3);
        assertEquals(0, low.getBackgroundAlpha());
        assertEquals(0, low.getBottomOffsetDp());

        SubtitleStyle high = new SubtitleStyle(999, 999);
        assertEquals(255, high.getBackgroundAlpha());
        assertEquals(SubtitleStyle.MAX_BOTTOM_OFFSET_DP, high.getBottomOffsetDp());
    }

    @Test
    public void presetsContainTheDefaultAndStayModerate() {
        int[] alphas = SubtitleStyle.backgroundAlphaOptions();
        int[] bottoms = SubtitleStyle.bottomOffsetOptionsDp();

        assertArrayEquals(new int[]{0, 64, 119, 153, 191, 230}, alphas);
        assertArrayEquals(new int[]{0, 8, 16, 24, 32, 48}, bottoms);

        boolean defaultAlpha = false;
        for (int alpha : alphas) {
            assertEquals(SubtitleStyle.clampBackgroundAlpha(alpha), alpha);
            if (alpha == SubtitleStyle.DEFAULT_BACKGROUND_ALPHA) {
                defaultAlpha = true;
            }
        }
        boolean defaultBottom = false;
        for (int bottom : bottoms) {
            assertEquals(SubtitleStyle.clampBottomOffsetDp(bottom), bottom);
            if (bottom == SubtitleStyle.DEFAULT_BOTTOM_OFFSET_DP) {
                defaultBottom = true;
            }
        }
        assertEquals("the default opacity is a selectable option", true, defaultAlpha);
        assertEquals("the shipped bottom position is a selectable option", true, defaultBottom);
    }

    @Test
    public void optionArraysAreDefensiveCopies() {
        int[] first = SubtitleStyle.backgroundAlphaOptions();
        first[0] = 255;
        assertEquals(0, SubtitleStyle.backgroundAlphaOptions()[0]);
    }

    @Test
    public void percentMatchesTheLabels() {
        assertEquals(0, SubtitleStyle.percent(0));
        assertEquals(25, SubtitleStyle.percent(64));
        assertEquals(47, SubtitleStyle.percent(119));
        assertEquals(60, SubtitleStyle.percent(153));
        assertEquals(75, SubtitleStyle.percent(191));
        assertEquals(90, SubtitleStyle.percent(230));
        assertEquals(100, SubtitleStyle.percent(255));
        assertEquals(100, SubtitleStyle.percent(999));
    }
}
