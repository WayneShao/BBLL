package com.xx.blbl.ui.view.seekpreview;

import com.xx.blbl.network.response.VideoShotResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Validated, immutable description of one video's seek preview: the sprite
 * timeline, its grid and the HTTPS page URLs.
 *
 * <p>Everything the loader needs is derived once from the parsed response so a
 * partially broken payload fails here, before any page is downloaded.</p>
 */
public final class VideoShotInfo {

    private final VideoShotTimeline timeline;
    private final VideoShotGrid grid;
    private final List<String> pageUrls;

    private VideoShotInfo(VideoShotTimeline timeline, VideoShotGrid grid, List<String> pageUrls) {
        this.timeline = timeline;
        this.grid = grid;
        this.pageUrls = pageUrls;
    }

    /**
     * Builds the preview description, or returns {@code null} when the payload
     * cannot produce a usable preview (no timeline, no grid, no usable page).
     *
     * <p>A page the API cannot be turned into HTTPS keeps its slot as
     * {@code null}: dropping it would shift every later page down and show the
     * wrong sprite range for the whole rest of the video. Only when no slot is
     * usable at all is the payload rejected.</p>
     */
    public static VideoShotInfo from(VideoShotResponse response, byte[] pvdataBytes) {
        if (response == null) {
            return null;
        }
        VideoShotGrid grid = new VideoShotGrid(
                response.getImg_x_len(),
                response.getImg_y_len(),
                response.getImg_x_size(),
                response.getImg_y_size());
        if (!grid.isValid()) {
            return null;
        }
        List<String> urls = new ArrayList<>();
        boolean anyUsable = false;
        List<String> rawUrls = response.getImage();
        if (rawUrls != null) {
            for (String raw : rawUrls) {
                String normalized = httpsUrl(raw);
                urls.add(normalized);
                if (normalized != null) {
                    anyUsable = true;
                }
            }
        }
        if (!anyUsable) {
            return null;
        }
        VideoShotTimeline timeline = VideoShotTimeline.parse(pvdataBytes);
        if (timeline.isEmpty()) {
            return null;
        }
        return new VideoShotInfo(timeline, grid, Collections.unmodifiableList(urls));
    }

    /**
     * Normalizes the protocol-relative URLs the API returns to plain HTTPS.
     * Returns {@code null} for anything that is not an HTTPS resource, so a
     * broken payload can never downgrade the sprite download.
     */
    public static String httpsUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("//")) {
            value = "https:" + value;
        } else if (value.startsWith("http://")) {
            value = "https://" + value.substring("http://".length());
        }
        if (!value.startsWith("https://")) {
            return null;
        }
        return value.length() > "https://".length() ? value : null;
    }

    public VideoShotTimeline timeline() {
        return this.timeline;
    }

    public VideoShotGrid grid() {
        return this.grid;
    }

    public int pageCount() {
        return this.pageUrls.size();
    }

    /**
     * HTTPS URL of a sprite page, or {@code null} when the page is out of
     * range or the API supplied no usable URL for that slot. The slot is kept
     * so later pages stay at their original index.
     */
    public String pageUrl(int page) {
        if (page < 0 || page >= this.pageUrls.size()) {
            return null;
        }
        return this.pageUrls.get(page);
    }
}
