package com.xx.blbl.ui.view.seekpreview;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Glue between the scrub callbacks of the player control view and
 * {@link SeekPreviewLoader}.
 *
 * <p>Scheduling rules:</p>
 * <ul>
 *     <li>the requested time is shown as text immediately, so dragging feels
 *     responsive even before the network answers;</li>
 *     <li>a different target second never keeps the previous second's picture:
 *     the bubble falls back to the new time until that tile arrives, while the
 *     same second keeps whatever it already shows;</li>
 *     <li>the actual request is delayed briefly and coalesced, so a fast drag
 *     does not enqueue a download per pixel;</li>
 *     <li>the bubble follows the dragged position, sits above the time bar and
 *     disappears when the drag ends;</li>
 *     <li>nothing happens when no video-shot media has been attached (live
 *     streams, PGC, or a failed lookup), which keeps the seek behaviour
 *     untouched.</li>
 * </ul>
 */
public final class SeekPreviewController implements SeekPreviewLoader.Listener {

    private static final long REQUEST_DELAY_MS = 120L;
    private static final int EDGE_MARGIN_DP = 8;
    private static final int GAP_DP = 12;

    private final FrameLayout host;
    private final SeekPreviewOverlay overlay;
    private final VideoShotSource source;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable requestAction;
    private final Runnable hideAction;
    private final int edgeMargin;
    private final int gap;

    private SeekPreviewLoader loader;
    private boolean scrubbing;
    private int pendingSeconds = -1;
    private long lastPositionMs;
    private int shownSeconds = Integer.MIN_VALUE;
    private View timeBar;
    private View topAnchorView;
    private long durationMs;

    /**
     * Optional view directly above the time bar (such as the high-energy
     * mountain rail). When visible and laid out, the preview bubble sits above
     * it so scrubbing never obscures the mountain curve or chapter dots.
     */
    public void setTopAnchorView(View topAnchorView) {
        this.topAnchorView = topAnchorView;
    }

    public SeekPreviewController(FrameLayout host) {
        this(host, null);
    }

    /** Test seam: a non-null source replaces the real HTTPS client. */
    SeekPreviewController(FrameLayout host, VideoShotSource source) {
        this.host = host;
        this.source = source;
        this.overlay = new SeekPreviewOverlay(host.getContext());
        float density = host.getResources().getDisplayMetrics().density;
        this.edgeMargin = Math.round(EDGE_MARGIN_DP * density);
        this.gap = Math.round(GAP_DP * density);
        this.requestAction = new Runnable() {
            @Override
            public void run() {
                SeekPreviewLoader current = SeekPreviewController.this.loader;
                if (SeekPreviewController.this.scrubbing
                        && current != null
                        && SeekPreviewController.this.pendingSeconds >= 0) {
                    current.request(SeekPreviewController.this.pendingSeconds);
                }
            }
        };
        this.hideAction = new Runnable() {
            @Override
            public void run() {
                SeekPreviewController.this.overlay.hidePreview();
                SeekPreviewController.this.shownSeconds = Integer.MIN_VALUE;
            }
        };
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                this.overlay.bubbleWidth(), this.overlay.bubbleHeight());
        params.gravity = Gravity.TOP | Gravity.START;
        host.addView(this.overlay, params);
    }

    /** Binds previews to one video part; repeated calls for the same part keep caches. */
    public void setMedia(long aid, String bvid, long cid) {
        if (aid <= 0 || cid <= 0) {
            clearMedia();
            return;
        }
        SeekPreviewLoader current = ensureLoader();
        if (!current.isSameMedia(aid, bvid, cid)) {
            // Switching part or video: drop the previous part's picture and
            // every scheduled request synchronously, so no old frame can be
            // seen or resurface while the new part starts playing.
            resetScrubState();
        }
        current.setMedia(aid, bvid, cid);
    }

    /** Drops the current media, queued work and cached tiles. */
    public void clearMedia() {
        resetScrubState();
        SeekPreviewLoader current = this.loader;
        if (current != null) {
            current.clearMedia();
        }
    }

    private void resetScrubState() {
        this.handler.removeCallbacks(this.requestAction);
        this.handler.removeCallbacks(this.hideAction);
        this.pendingSeconds = -1;
        this.scrubbing = false;
        this.shownSeconds = Integer.MIN_VALUE;
        this.overlay.hidePreview();
    }

    /**
     * Called from {@code onScrubStart}; the very first position of the drag
     * shows the bubble at once instead of waiting for the first move.
     */
    public void onScrubStart(View timeBar, long positionMs, long durationMs) {
        this.timeBar = timeBar;
        this.durationMs = durationMs;
        this.scrubbing = true;
        this.shownSeconds = Integer.MIN_VALUE;
        this.handler.removeCallbacks(this.hideAction);
        if (!canPreview()) {
            this.overlay.hidePreview();
            return;
        }
        showAt(positionMs);
    }

    /** Called from {@code onScrubMove}; {@code positionMs} is the target time. */
    public void onScrubMove(View timeBar, long positionMs, long durationMs) {
        this.timeBar = timeBar;
        this.durationMs = durationMs;
        if (!this.scrubbing) {
            return;
        }
        if (!canPreview()) {
            this.overlay.hidePreview();
            return;
        }
        showAt(positionMs);
    }

    /** Shows the bubble for one target position and schedules its tile. */
    private void showAt(long positionMs) {
        if (!positionBubble(this.timeBar, positionMs)) {
            // The bar is not laid out yet: never pin the bubble to a corner,
            // and drop whatever the previous target had drawn.
            this.overlay.hidePreview();
            return;
        }
        int seconds = (int) Math.max(0L, positionMs / 1000L);
        this.lastPositionMs = positionMs;
        this.pendingSeconds = seconds;
        if (seconds != this.shownSeconds || !this.overlay.isPreviewShown()) {
            // A different second has no picture yet: show its own time at once
            // and never let the previous second's frame stand in for it. The
            // same second keeps whatever it already displays.
            this.overlay.showTime(seconds);
            this.shownSeconds = seconds;
        }
        this.handler.removeCallbacks(this.requestAction);
        this.handler.postDelayed(this.requestAction, REQUEST_DELAY_MS);
    }

    /** Called from {@code onScrubStop}: the bubble disappears immediately. */
    public void onScrubStop() {
        this.handler.removeCallbacks(this.requestAction);
        this.scrubbing = false;
        this.pendingSeconds = -1;
        this.shownSeconds = Integer.MIN_VALUE;
        this.handler.removeCallbacks(this.hideAction);
        this.handler.post(this.hideAction);
        SeekPreviewLoader current = this.loader;
        if (current != null) {
            current.cancelPending();
        }
    }

    /**
     * Player-side stop hook: the fragment is pausing or the source is being
     * released while the control view may stay attached.
     *
     * <p>Unlike {@link #onScrubStop()} the bubble is hidden synchronously, and
     * the bound part is kept: a network answer that lands after the stop is
     * invalidated ({@code scrubbing} is false and the loader token moved), so
     * it cannot re-show the bubble over a parent that is no longer playing,
     * while a scrub after returning to the foreground still has its cached
     * description and tiles.</p>
     */
    public void onPlayerSuspended() {
        this.handler.removeCallbacks(this.requestAction);
        this.handler.removeCallbacks(this.hideAction);
        this.pendingSeconds = -1;
        this.scrubbing = false;
        this.shownSeconds = Integer.MIN_VALUE;
        this.overlay.hidePreview();
        SeekPreviewLoader current = this.loader;
        if (current != null) {
            current.cancelPending();
        }
    }

    /** Detaches the loader; a later {@link #setMedia} recreates it. */
    public void release() {
        resetScrubState();
        SeekPreviewLoader current = this.loader;
        this.loader = null;
        if (current != null) {
            current.setListener(null);
            current.shutdown();
        }
    }

    @Override
    public void onPreviewLoaded(Bitmap bitmap, int seconds) {
        if (!this.scrubbing || seconds != this.pendingSeconds || bitmap == null) {
            return;
        }
        // The answer is only usable once the bubble has an anchor: a drag that
        // left the layout (or a bar that was never measured) must never show a
        // picture pinned to the corner.
        if (this.timeBar == null || !positionBubble(this.timeBar, this.lastPositionMs)) {
            this.overlay.hidePreview();
            return;
        }
        this.shownSeconds = seconds;
        this.overlay.showTile(bitmap, seconds);
    }

    @Override
    public void onPreviewUnavailable(int seconds) {
        if (!this.scrubbing || seconds != this.pendingSeconds) {
            return;
        }
        // This target has no picture of its own. showAt already dropped the
        // previous second's frame; keep the bubble on this target's time.
        this.shownSeconds = seconds;
        if (this.timeBar == null || !positionBubble(this.timeBar, this.lastPositionMs)) {
            // A late failure must not resurrect a bubble that has no anchor.
            this.overlay.hidePreview();
            return;
        }
        this.overlay.showTime(seconds);
    }

    private boolean canPreview() {
        SeekPreviewLoader current = this.loader;
        return current != null && current.hasMedia() && this.durationMs > 0;
    }

    private SeekPreviewLoader ensureLoader() {
        SeekPreviewLoader current = this.loader;
        if (current == null) {
            VideoShotSource actual = this.source != null ? this.source : new BiliVideoShotSource();
            current = new SeekPreviewLoader(actual);
            current.setListener(this);
            this.loader = current;
        }
        return current;
    }

    /** Visible bubble text, for tests. */
    String bubbleText() {
        return this.overlay.text();
    }

    /** Whether the bubble is currently on screen, for tests. */
    boolean isBubbleShown() {
        return this.overlay.isPreviewShown();
    }

    /** Whether the bubble draws a sprite tile instead of only the time, for tests. */
    boolean isBubblePictureShown() {
        return this.overlay.hasPicture();
    }

    /** Bubble top edge in control-view coordinates, for tests. */
    int bubbleTop() {
        return Math.round(this.overlay.getY());
    }

    /**
     * Places the bubble above the time bar, centred on the dragged position and
     * clamped inside the control view. Falls back to below the bar when there is
     * no room above (very small windows).
     */
    private boolean positionBubble(View bar, long positionMs) {
        if (bar == null || this.durationMs <= 0) {
            return false;
        }
        // Start from the bar's own drawing rect: offsetDescendantRectToMyCoords
        // maps that rect into host coordinates, while an empty input rect would
        // stay empty and silently drop the bubble.
        Rect rect = new Rect();
        bar.getDrawingRect(rect);
        try {
            this.host.offsetDescendantRectToMyCoords(bar, rect);
        } catch (IllegalArgumentException error) {
            return false;
        }
        if (rect.width() <= 0 || rect.height() <= 0) {
            // Not laid out yet (or detached): keep the bubble hidden rather
            // than pinning it to the top-left corner.
            return false;
        }
        float fraction = positionMs / (float) this.durationMs;
        if (fraction < 0.0f) {
            fraction = 0.0f;
        } else if (fraction > 1.0f) {
            fraction = 1.0f;
        }
        int centerX = rect.left + Math.round(fraction * rect.width());
        int maxLeft = Math.max(this.edgeMargin, this.host.getWidth() - this.overlay.bubbleWidth() - this.edgeMargin);
        int left = centerX - (this.overlay.bubbleWidth() / 2);
        if (left < this.edgeMargin) {
            left = this.edgeMargin;
        } else if (left > maxLeft) {
            left = maxLeft;
        }
        int anchorTop = rect.top;
        View extraAnchor = this.topAnchorView;
        if (extraAnchor != null && extraAnchor.getVisibility() == View.VISIBLE
                && extraAnchor.getHeight() > 0) {
            Rect extraRect = new Rect();
            extraAnchor.getDrawingRect(extraRect);
            try {
                this.host.offsetDescendantRectToMyCoords(extraAnchor, extraRect);
                if (extraRect.height() > 0 && extraRect.top < anchorTop) {
                    anchorTop = extraRect.top;
                }
            } catch (IllegalArgumentException ignored) {
                // Keep bar's own top when extra anchor is detached.
            }
        }
        int top = anchorTop - this.overlay.bubbleHeight() - this.gap;
        if (top < this.edgeMargin) {
            top = rect.bottom + this.gap;
        }
        int maxTop = Math.max(this.edgeMargin, this.host.getHeight() - this.overlay.bubbleHeight() - this.edgeMargin);
        if (top > maxTop) {
            top = maxTop;
        }
        this.overlay.setX(left);
        this.overlay.setY(top);
        if (this.overlay.getVisibility() != View.VISIBLE) {
            this.overlay.setVisibility(View.VISIBLE);
        }
        return true;
    }
}
