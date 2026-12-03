package com.xx.blbl.playback.reload;

import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;

/**
 * Immutable capture of the playback state a manual in-place reload must keep.
 *
 * <p>The menu action reloads the stream for the title that is playing right now:
 * it never changes episode, page or season. The snapshot therefore records the
 * identity the response is checked against ({@code aid}/{@code cid}/{@code epid})
 * and the intent that {@code ui.fragment.u.Y} re-applies once the new media
 * source is installed. It is a plain value object so the contract can be tested
 * without Android or a player.
 */
public final class PlaybackReloadSnapshot {

    /** Ordinary UGC playback. */
    public static final int KIND_UGC = 0;
    /** Bangumi / PGC playback. */
    public static final int KIND_PGC = 1;
    /** Live playback, which has no play-url reload. */
    public static final int KIND_LIVE = 2;

    /** Marker for a whole-title position that the captured layout could not resolve. */
    public static final long UNKNOWN_POSITION = -1L;

    private final int kind;
    private final long aid;
    private final long cid;
    private final long epid;
    private final long sid;
    private final int windowIndex;
    private final long positionMs;
    private final long absolutePositionMs;
    private final VideoQuality quality;
    private final VideoCodecEnum codec;
    private final AudioQuality audio;
    private final float speed;
    private final boolean playWhenReady;
    private final boolean dash;

    /**
     * Snapshot without a whole-title position. Used when the captured timeline does
     * not reveal how the playing window starts; the reload then falls back to the
     * raw window/offset pair.
     */
    public PlaybackReloadSnapshot(int kind, long aid, long cid, long epid, long sid,
            int windowIndex, long positionMs, VideoQuality quality, VideoCodecEnum codec,
            AudioQuality audio, float speed, boolean playWhenReady, boolean dash) {
        this(kind, aid, cid, epid, sid, windowIndex, positionMs, UNKNOWN_POSITION,
                quality, codec, audio, speed, playWhenReady, dash);
    }

    /**
     * @param absolutePositionMs position in the whole title, or
     *        {@link #UNKNOWN_POSITION} when it could not be computed from the
     *        installed window layout
     */
    public PlaybackReloadSnapshot(int kind, long aid, long cid, long epid, long sid,
            int windowIndex, long positionMs, long absolutePositionMs, VideoQuality quality,
            VideoCodecEnum codec, AudioQuality audio, float speed, boolean playWhenReady,
            boolean dash) {
        if (kind != KIND_UGC && kind != KIND_PGC && kind != KIND_LIVE) {
            throw new IllegalArgumentException("unknown kind " + kind);
        }
        if (cid <= 0L) {
            throw new IllegalArgumentException("reload needs a cid");
        }
        if (positionMs < 0L) {
            throw new IllegalArgumentException("negative position");
        }
        this.kind = kind;
        this.aid = aid;
        this.cid = cid;
        this.epid = epid;
        this.sid = sid;
        this.windowIndex = Math.max(0, windowIndex);
        this.positionMs = positionMs;
        this.absolutePositionMs = absolutePositionMs;
        this.quality = quality;
        this.codec = codec;
        this.audio = audio;
        this.speed = speed;
        this.playWhenReady = playWhenReady;
        this.dash = dash;
    }

    /** @return whether the currently playing model still is the captured title */
    public boolean matches(long aid, long cid, long epid) {
        return this.aid == aid && this.cid == cid && this.epid == epid;
    }

    public boolean isLive() {
        return kind == KIND_LIVE;
    }

    public int kind() {
        return kind;
    }

    public long aid() {
        return aid;
    }

    public long cid() {
        return cid;
    }

    public long epid() {
        return epid;
    }

    public long sid() {
        return sid;
    }

    /** Index of the media item playing at capture time (DURL playlists have several). */
    public int windowIndex() {
        return windowIndex;
    }

    /** Playback position in milliseconds within {@link #windowIndex()}; never negative. */
    public long positionMs() {
        return positionMs;
    }

    /**
     * Position in the whole title, independent of how it is split into windows.
     *
     * <p>{@link #positionMs()} alone cannot survive a layout change: a durl answer
     * split into 60s + 10s at 5s inside the second segment is at 65s of the title,
     * but a DASH answer has one window, so reusing the raw 5s would restart near
     * the beginning. {@code u} computes this from the installed timeline before
     * asking for the reload and maps it onto whatever layout the answer installs.
     *
     * @return the whole-title position, or {@link #UNKNOWN_POSITION} when a
     *         preceding window's duration was not available at capture time
     */
    public long absolutePositionMs() {
        return absolutePositionMs;
    }

    public VideoQuality quality() {
        return quality;
    }

    public VideoCodecEnum codec() {
        return codec;
    }

    public AudioQuality audio() {
        return audio;
    }

    /** Player speed at capture time. */
    public float speed() {
        return speed;
    }

    /** Whether playback was playing ({@code true}) or paused ({@code false}). */
    public boolean playWhenReady() {
        return playWhenReady;
    }

    /** Whether the captured source was DASH ({@code true}) or a {@code durl} list. */
    public boolean dash() {
        return dash;
    }
}
