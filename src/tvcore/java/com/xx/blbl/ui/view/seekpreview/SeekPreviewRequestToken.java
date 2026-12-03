package com.xx.blbl.ui.view.seekpreview;

/**
 * Identifies one play-info request, independent of the mutable
 * {@code VideoModel} its owner rewrites in place.
 *
 * <p>A token is created once per request boundary and travels with the network
 * callbacks of that request (including its ordinary-endpoint fallback). Because
 * every request gets a fresh object, the fragment can tell "this answer belongs
 * to the request that is still current" from "an older request answered late"
 * even when both asked for the same part. Only the current token may install a
 * preview; a superseded one can neither bind nor clear it.</p>
 */
public final class SeekPreviewRequestToken {

    private final SeekPreviewIdentity identity;

    public SeekPreviewRequestToken(SeekPreviewIdentity identity) {
        this.identity = identity;
    }

    /** The requested part, or {@code null} for PGC/live/unidentified playback. */
    public SeekPreviewIdentity identity() {
        return this.identity;
    }

    @Override
    public String toString() {
        return "SeekPreviewRequestToken(" + this.identity + ')';
    }
}
