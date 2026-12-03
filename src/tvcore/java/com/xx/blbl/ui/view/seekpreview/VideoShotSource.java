package com.xx.blbl.ui.view.seekpreview;

import java.io.IOException;

/**
 * Network boundary for seek previews.
 *
 * <p>Split from {@link SeekPreviewLoader} so preview scheduling, generation
 * checks and decoding can be reasoned about (and tested) without touching the
 * network. Implementations must use HTTPS only and must not attach account
 * cookies or tokens.</p>
 *
 * <p>Both calls are abortable: the loader only ever has one request in flight,
 * and cancelling it must close the underlying socket instead of leaving the
 * single worker thread blocked on a dead episode.</p>
 */
public interface VideoShotSource {

    /** Loads and validates the sprite description for one video part. */
    VideoShotInfo loadInfo(long aid, String bvid, long cid) throws IOException;

    /** Downloads a sprite page or the {@code pvdata} binary. */
    byte[] loadPage(String url) throws IOException;

    /**
     * Aborts the request that is currently in flight, if any.
     *
     * <p>Called from the UI thread while a worker may be blocked inside
     * {@link #loadInfo} or {@link #loadPage}. Implementations must be
     * thread-safe and idempotent; a cancelled call fails with an
     * {@link IOException} that the loader treats as "no longer wanted"
     * rather than as a real error.</p>
     */
    void cancel();

    /** Releases transport resources; the source is unusable afterwards. */
    void close();
}
