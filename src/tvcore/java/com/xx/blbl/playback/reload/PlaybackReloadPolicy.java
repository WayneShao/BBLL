package com.xx.blbl.playback.reload;

import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import java.util.List;

/**
 * Which captured playback intent survives a same-title stream reload.
 *
 * <p>Position, speed and play/pause state always survive. Track choices survive
 * only when the refreshed stream still advertises them: a reload must not force a
 * quality, codec or audio track that the new play info dropped, because the
 * normal selection ladder (owned elsewhere) then has to fall back on its own.
 */
public final class PlaybackReloadPolicy {

    /** Marker for a window duration the player has not resolved yet. */
    public static final long UNKNOWN_DURATION = -1L;

    /** A resolved position in a multi-window layout. */
    public static final class Position {
        private final int window;
        private final long positionMs;

        Position(int window, long positionMs) {
            this.window = window;
            this.positionMs = positionMs;
        }

        public int window() {
            return window;
        }

        public long positionMs() {
            return positionMs;
        }
    }

    private PlaybackReloadPolicy() {
    }

    public static long resumePosition(PlaybackReloadSnapshot snapshot) {
        return snapshot.positionMs();
    }

    /** The media item index to resume inside; 0 for single-item (DASH) playback. */
    public static int resumeWindow(PlaybackReloadSnapshot snapshot) {
        return snapshot.windowIndex();
    }

    /**
     * Converts a position inside one window into a position in the whole title.
     *
     * <p>DURL playback is a concatenation of clipped segments, one window each, so
     * a window index alone is not portable: after a reload the answer may split
     * the same title differently (or serve DASH as one window). Only the sum of
     * the installed window durations plus the offset identifies the spot in the
     * title. A preceding window with an unknown duration makes that sum
     * impossible; the caller must then keep the raw window/offset instead of
     * guessing that the position was near the beginning.
     *
     * @param windowDurationsMs duration per installed window, in order;
     *        {@link #UNKNOWN_DURATION} for an unresolved one
     * @return the whole-title position, or
     *         {@link PlaybackReloadSnapshot#UNKNOWN_POSITION} when it cannot be computed
     */
    public static long absolutePosition(long[] windowDurationsMs, int windowIndex, long positionMs) {
        if (windowDurationsMs == null || windowIndex < 0
                || windowIndex >= windowDurationsMs.length) {
            return PlaybackReloadSnapshot.UNKNOWN_POSITION;
        }
        long offset = Math.max(0L, positionMs);
        long current = windowDurationsMs[windowIndex];
        if (current >= 0L && offset > current) {
            offset = current;
        }
        long absolute = offset;
        for (int i = 0; i < windowIndex; i++) {
            long duration = windowDurationsMs[i];
            if (duration < 0L) {
                return PlaybackReloadSnapshot.UNKNOWN_POSITION;
            }
            absolute += duration;
        }
        return absolute;
    }

    /**
     * Maps a whole-title position onto a window layout.
     *
     * <p>A window whose duration is unknown is treated as extending to the end:
     * its start is still known, so the whole-title offset relative to that start
     * is kept. Falling back to {@link #resumePosition} instead would put a 65s
     * position at 5s of the first segment when the new layout's first length is
     * unknown.
     *
     * @return {@code null} when there is nothing to map the position onto
     */
    public static Position position(long absolutePositionMs, long[] windowDurationsMs) {
        if (absolutePositionMs < 0L || windowDurationsMs == null || windowDurationsMs.length == 0) {
            return null;
        }
        long start = 0L;
        for (int i = 0; i < windowDurationsMs.length; i++) {
            long duration = windowDurationsMs[i];
            if (duration < 0L) {
                return new Position(i, Math.max(0L, absolutePositionMs - start));
            }
            if (absolutePositionMs < start + duration) {
                return new Position(i, absolutePositionMs - start);
            }
            start += duration;
        }
        int last = windowDurationsMs.length - 1;
        long lastDuration = Math.max(0L, windowDurationsMs[last]);
        return new Position(last, lastDuration);
    }

    /**
     * The tier the refreshed endpoints are asked for.
     *
     * <p>A reload has to request the tier that was actually playing: asking for
     * the configured preference can return a play list that does not contain the
     * on-screen tier (so the downstream restore cannot recover it) or can switch
     * the user to a tier they had fallen back from. The preference is only used
     * before the first play, when no served tier is known.
     */
    public static VideoQuality requestQuality(PlaybackReloadSnapshot snapshot, VideoQuality fallback) {
        VideoQuality captured = snapshot.quality();
        return captured != null ? captured : fallback;
    }

    public static float speed(PlaybackReloadSnapshot snapshot) {
        float speed = snapshot.speed();
        if (Float.isNaN(speed) || Float.isInfinite(speed) || speed <= 0.0f) {
            return 1.0f;
        }
        return speed;
    }

    public static boolean playWhenReady(PlaybackReloadSnapshot snapshot) {
        return snapshot.playWhenReady();
    }

    /** @return the captured quality when the refreshed list still has it, else null */
    public static VideoQuality quality(List<?> available, PlaybackReloadSnapshot snapshot) {
        VideoQuality preferred = snapshot.quality();
        if (preferred == null || available == null) {
            return null;
        }
        for (Object candidate : available) {
            if (candidate == preferred) {
                return preferred;
            }
        }
        return null;
    }

    /** @return the captured codec when the refreshed list still has it, else null */
    public static VideoCodecEnum codec(List<?> available, PlaybackReloadSnapshot snapshot) {
        VideoCodecEnum preferred = snapshot.codec();
        if (preferred == null || available == null) {
            return null;
        }
        for (Object candidate : available) {
            if (candidate == preferred) {
                return preferred;
            }
        }
        return null;
    }

    /** @return the captured audio track when the refreshed list still has it, else null */
    public static AudioQuality audio(List<?> available, PlaybackReloadSnapshot snapshot) {
        AudioQuality preferred = snapshot.audio();
        if (preferred == null || available == null) {
            return null;
        }
        for (Object candidate : available) {
            if (candidate == preferred) {
                return preferred;
            }
        }
        return null;
    }
}
