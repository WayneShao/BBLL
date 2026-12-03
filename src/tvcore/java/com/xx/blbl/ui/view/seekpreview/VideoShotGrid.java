package com.xx.blbl.ui.view.seekpreview;

/**
 * Tile grid of one video-shot sprite page.
 *
 * <p>The API describes the grid with {@code img_x_len}/{@code img_y_len} while
 * the actual page bitmaps decide the pixel size of a tile, so this class only
 * maps a global thumbnail index to a page and slot. Pixel rectangles are
 * derived by the decoder from the decoded page dimensions.</p>
 */
public final class VideoShotGrid {

    private final int columns;
    private final int rows;
    private final int tileWidth;
    private final int tileHeight;

    public VideoShotGrid(int columns, int rows, int tileWidth, int tileHeight) {
        this.columns = columns;
        this.rows = rows;
        this.tileWidth = tileWidth;
        this.tileHeight = tileHeight;
    }

    public boolean isValid() {
        return this.columns > 0 && this.rows > 0
                && (long) this.columns * this.rows <= Integer.MAX_VALUE;
    }

    public int columns() {
        return this.columns;
    }

    public int rows() {
        return this.rows;
    }

    /** Declared tile size; informational, decoding prefers the real bitmap. */
    public int tileWidth() {
        return this.tileWidth;
    }

    /** Declared tile size; informational, decoding prefers the real bitmap. */
    public int tileHeight() {
        return this.tileHeight;
    }

    public int tilesPerPage() {
        return isValid() ? this.columns * this.rows : 0;
    }

    /** Page that holds the given global tile, or {@code -1} when invalid. */
    public int pageOf(int index) {
        int perPage = tilesPerPage();
        if (index < 0 || perPage == 0) {
            return -1;
        }
        return index / perPage;
    }

    /** Slot inside the page, or {@code -1} when invalid. */
    public int slotOf(int index) {
        int perPage = tilesPerPage();
        if (index < 0 || perPage == 0) {
            return -1;
        }
        return index % perPage;
    }

    public int columnOf(int slot) {
        if (!isValid() || slot < 0 || slot >= tilesPerPage()) {
            return -1;
        }
        return slot % this.columns;
    }

    public int rowOf(int slot) {
        if (!isValid() || slot < 0 || slot >= tilesPerPage()) {
            return -1;
        }
        return slot / this.columns;
    }
}
