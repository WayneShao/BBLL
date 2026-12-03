package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VideoShotGridTest {

    private static VideoShotGrid grid() {
        return new VideoShotGrid(10, 5, 160, 90);
    }

    @Test
    public void mapsGlobalTilesToPagesAndSlots() {
        VideoShotGrid grid = grid();
        assertTrue(grid.isValid());
        assertEquals(50, grid.tilesPerPage());
        assertEquals(0, grid.pageOf(0));
        assertEquals(0, grid.slotOf(0));
        assertEquals(0, grid.pageOf(49));
        assertEquals(49, grid.slotOf(49));
        assertEquals(1, grid.pageOf(50));
        assertEquals(0, grid.slotOf(50));
        assertEquals(2, grid.pageOf(123));
        assertEquals(23, grid.slotOf(123));
    }

    @Test
    public void mapsSlotsToColumnsAndRows() {
        VideoShotGrid grid = grid();
        assertEquals(0, grid.columnOf(0));
        assertEquals(0, grid.rowOf(0));
        assertEquals(9, grid.columnOf(9));
        assertEquals(0, grid.rowOf(9));
        assertEquals(0, grid.columnOf(10));
        assertEquals(1, grid.rowOf(10));
        assertEquals(4, grid.rowOf(49));
        assertEquals(-1, grid.columnOf(50));
        assertEquals(-1, grid.rowOf(-1));
    }

    @Test
    public void invalidGridRejectsEveryLookup() {
        VideoShotGrid grid = new VideoShotGrid(0, 10, 160, 90);
        assertFalse(grid.isValid());
        assertEquals(0, grid.tilesPerPage());
        assertEquals(-1, grid.pageOf(0));
        assertEquals(-1, grid.slotOf(0));
        assertEquals(-1, grid.columnOf(0));
        assertEquals(-1, grid.rowOf(0));
    }

    @Test
    public void negativeIndicesAreRejected() {
        VideoShotGrid grid = grid();
        assertEquals(-1, grid.pageOf(-1));
        assertEquals(-1, grid.slotOf(-1));
    }
}
