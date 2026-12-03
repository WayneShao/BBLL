package com.xx.blbl.playback.reload;

import java.util.concurrent.atomic.AtomicLong;

/**
 * One in-flight manual reload request.
 *
 * <p>A request is a generation token: the network callback that carries it may
 * only touch the player while {@link PlaybackReloadSlot#isCurrent} still says so.
 * That is what protects against the two stale cases — the user leaving the page
 * and the user switching episode/page while the reload is in flight — and against
 * an older response overtaking a newer request.
 */
public final class PlaybackReloadSession {

    public enum State {
        /** Waiting for the play-url response. */
        REQUESTED,
        /** The new source was installed and the playback intent restored. */
        APPLIED,
        /** The response was rejected or the request failed; playback is untouched. */
        FAILED,
        /** Superseded by a newer request or dropped because the page is leaving. */
        CANCELLED
    }

    private static final AtomicLong NEXT_ID = new AtomicLong();

    private final long id;
    private final PlaybackReloadSnapshot snapshot;
    private State state = State.REQUESTED;

    private PlaybackReloadSession(long id, PlaybackReloadSnapshot snapshot) {
        this.id = id;
        this.snapshot = snapshot;
    }

    /**
     * @return a new pending session, or {@code null} when this playback cannot be
     *         reloaded (no snapshot or live playback)
     */
    public static PlaybackReloadSession begin(PlaybackReloadSnapshot snapshot) {
        if (snapshot == null || snapshot.isLive()) {
            return null;
        }
        return new PlaybackReloadSession(NEXT_ID.incrementAndGet(), snapshot);
    }

    public long id() {
        return id;
    }

    public PlaybackReloadSnapshot snapshot() {
        return snapshot;
    }

    public synchronized State state() {
        return state;
    }

    public synchronized boolean isRequested() {
        return state == State.REQUESTED;
    }

    synchronized boolean complete() {
        if (state != State.REQUESTED) {
            return false;
        }
        state = State.APPLIED;
        return true;
    }

    synchronized boolean fail() {
        if (state != State.REQUESTED) {
            return false;
        }
        state = State.FAILED;
        return true;
    }

    synchronized boolean cancel() {
        if (state != State.REQUESTED) {
            return false;
        }
        state = State.CANCELLED;
        return true;
    }
}
