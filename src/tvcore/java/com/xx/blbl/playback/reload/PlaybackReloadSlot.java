package com.xx.blbl.playback.reload;

/**
 * The single pending manual reload.
 *
 * <p>Starting a new reload cancels the previous one. A response is accepted only
 * while it is still the current request, so a late answer from a superseded
 * request can never replace the source the player is already using. Completing
 * or failing clears the slot, which makes every later duplicate callback a no-op.
 */
public final class PlaybackReloadSlot {

    private PlaybackReloadSession current;

    /**
     * Starts a new request, cancelling anything still in flight.
     *
     * @return the new session, or {@code null} when the snapshot is not reloadable
     */
    public synchronized PlaybackReloadSession begin(PlaybackReloadSnapshot snapshot) {
        PlaybackReloadSession next = PlaybackReloadSession.begin(snapshot);
        if (next == null) {
            return null;
        }
        if (current != null) {
            current.cancel();
        }
        current = next;
        return next;
    }

    public synchronized PlaybackReloadSession current() {
        return current;
    }

    /** Whether this exact request is still waiting for its response. */
    public synchronized boolean isCurrent(PlaybackReloadSession session) {
        return session != null && session == current && session.isRequested();
    }

    /** Marks the request applied and clears the slot. */
    public synchronized boolean complete(PlaybackReloadSession session) {
        if (!isCurrent(session)) {
            return false;
        }
        current = null;
        return session.complete();
    }

    /** Marks the request failed (stale or broken response) and clears the slot. */
    public synchronized boolean fail(PlaybackReloadSession session) {
        if (session == null || session != current) {
            return false;
        }
        current = null;
        return session.fail();
    }

    /** Drops a pending request, e.g. when the player page is destroyed. */
    public synchronized boolean cancel() {
        if (current == null) {
            return false;
        }
        PlaybackReloadSession session = current;
        current = null;
        return session.cancel();
    }
}
