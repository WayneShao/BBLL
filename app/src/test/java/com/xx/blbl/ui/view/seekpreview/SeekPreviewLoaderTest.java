package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pins the sampling rule that bounds one decoded sprite tile.
 *
 * <p>Sprite pages come from the network, so an ultra-wide or ultra-tall page
 * must not be decoded at full size: both axes are capped, otherwise one tile
 * could allocate tens of megabytes on a TV box. This is pure arithmetic, so it
 * runs without Android (the real decode path is exercised on device).</p>
 */
public class SeekPreviewLoaderTest {

    private static final int MAX_SIDE = 640;

    @Test
    public void previewSizedTileIsDecodedAsIs() {
        assertEquals(1, SeekPreviewLoader.sampleFor(160, 90));
        assertEquals(1, SeekPreviewLoader.sampleFor(320, 180));
    }

    @Test
    public void oversizedTileIsHalvedTowardsPreviewSize() {
        assertEquals(2, SeekPreviewLoader.sampleFor(640, 360));
        assertEquals(4, SeekPreviewLoader.sampleFor(1280, 720));
    }

    @Test
    public void ultraWidePageBoundsTheLongAxis() {
        int sample = SeekPreviewLoader.sampleFor(4096, 90);
        assertEquals(8, sample);
        assertTrue("both decoded sides must stay bounded",
                Math.max(4096 / sample, 90 / sample) <= MAX_SIDE);
        assertTrue("the short side must stay usable", 90 / sample >= 8);
    }

    @Test
    public void ultraTallPageBoundsTheLongAxis() {
        int sample = SeekPreviewLoader.sampleFor(90, 4096);
        assertEquals(8, sample);
        assertTrue("both decoded sides must stay bounded",
                Math.max(90 / sample, 4096 / sample) <= MAX_SIDE);
        assertTrue("the short side must stay usable", 90 / sample >= 8);
    }

    @Test
    public void squarePageStaysUnderTheTwoAxisCap() {
        int sample = SeekPreviewLoader.sampleFor(20000, 20000);
        assertTrue("decoded side above the cap: " + 20000 / sample,
                20000 / sample <= MAX_SIDE);
        // RGB_565 worst case must stay around 800 KB per tile.
        long bytes = (long) (20000 / sample) * (20000 / sample) * 2L;
        assertTrue("decoded tile too large: " + bytes, bytes <= 900_000L);
    }

    @Test
    public void degenerateSizesNeverDivideByZero() {
        assertEquals(1, SeekPreviewLoader.sampleFor(0, 0));
        assertEquals(1, SeekPreviewLoader.sampleFor(-1, 90));
    }
}
