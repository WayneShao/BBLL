package com.xx.blbl.player;

import android.media.audiofx.LoudnessEnhancer;
import androidx.media3.common.C;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;
import com.xx.blbl.model.player.VolumeInfoModel;
import com.xx.blbl.playback.AudioGainCalculator;

/**
 * Applies the independent player volume, loudness normalization and audio-only
 * mode to the live {@link ExoPlayer}.
 *
 * <p>The controller owns no UI and no persistence: the dialog reports values,
 * {@link AudioControlPreferences} stores them, and this class only translates
 * them into player state. It is intentionally defensive about platform audio
 * effects. {@link LoudnessEnhancer} is a device HAL feature; it may be missing,
 * may reject a session, or may throw on emulators and Robolectric, so every
 * bind is wrapped and a failure simply leaves the attenuation-only path in
 * place instead of crashing playback.</p>
 *
 * <p>Not thread-safe: call it from the thread that owns the player (the main
 * thread in this app).</p>
 */
public final class PlayerAudioController {

    private ExoPlayer player;
    private LoudnessEnhancer loudnessEnhancer;
    private int enhancerSessionId = C.AUDIO_SESSION_ID_UNSET;
    private int audioSessionId = C.AUDIO_SESSION_ID_UNSET;
    private VolumeInfoModel volumeInfo;
    private float userVolume = 1f;
    private float transientGainScale = 1f;
    private boolean normalizeEnabled;
    private boolean audioOnlyEnabled;
    private AudioGainCalculator.Result lastResult =
            AudioGainCalculator.compute(1f, false, null, null, null);

    /** Binds a new player. An existing enhancer is released first. */
    public void attach(ExoPlayer player) {
        this.player = player;
        this.transientGainScale = 1f;
        releaseEnhancer();
        this.audioSessionId = C.AUDIO_SESSION_ID_UNSET;
        if (player == null) {
            return;
        }
        this.audioSessionId = readAudioSessionId(player);
        if (audioOnlyEnabled) {
            applyVideoDisabled(player, true);
        }
        applyAudioGain();
    }

    /**
     * Called from {@code Player.Listener.onAudioSessionIdChanged}. A new session
     * invalidates the bound enhancer, so it is rebound on demand.
     */
    public void onAudioSessionIdChanged(int audioSessionId) {
        int next = audioSessionId > 0 ? audioSessionId : C.AUDIO_SESSION_ID_UNSET;
        if (next == this.audioSessionId) {
            return;
        }
        this.audioSessionId = next;
        releaseEnhancer();
        applyAudioGain();
    }

    /** Replaces the loudness metadata for the current video and reapplies gain. */
    public void setVolumeInfo(VolumeInfoModel info) {
        this.volumeInfo = info;
        applyAudioGain();
    }

    /** Sets the independent volume from a 0..100 preference value. */
    public void setUserVolumePercent(int percent) {
        this.userVolume = AudioGainCalculator.clampVolume(percent / 100f);
        applyAudioGain();
    }

    public void setNormalizeEnabled(boolean enabled) {
        this.normalizeEnabled = enabled;
        applyAudioGain();
    }

    /** Sets a transient [0..1] multiplier (e.g. micro fade-in after seamless skip) without altering user volume. */
    public void setTransientGainScale(float scale) {
        float clamped = Float.isFinite(scale) ? Math.max(0f, Math.min(1f, scale)) : 1f;
        if (Math.abs(clamped - this.transientGainScale) < 1e-4f) {
            return;
        }
        this.transientGainScale = clamped;
        applyAudioGain();
    }

    /**
     * Recomputes the gain and pushes it to the player and, when a positive boost
     * is needed, to a {@link LoudnessEnhancer}.
     */
    public void applyAudioGain() {
        VolumeInfoModel info = this.volumeInfo;
        AudioGainCalculator.Result result = AudioGainCalculator.compute(
                this.userVolume,
                this.normalizeEnabled,
                info != null ? info.getMeasured_i() : null,
                info != null ? info.getMeasured_tp() : null,
                info != null ? info.getTarget_i() : null);
        this.lastResult = result;

        ExoPlayer current = this.player;
        if (current != null) {
            try {
                current.setVolume(result.volumeMultiplier * this.transientGainScale);
            } catch (Throwable ignored) {
                // A released player must not take the screen down with it.
            }
        }
        applyEnhancer(result.boostMillibels);
    }

    /**
     * Enables or disables audio-only playback by disabling the video track.
     *
     * <p>Refuses to enable when the current tracks are known and carry no
     * supported audio track, because the result would be silence with no way
     * back through the video. Unknown tracks (before preparation, live, or a
     * player that cannot answer) are allowed: the caller still has the exit
     * hint and the dialog.</p>
     *
     * @return true when the requested state is in effect
     */
    public boolean setAudioOnly(boolean enabled) {
        ExoPlayer current = this.player;
        if (enabled && current != null && !hasSupportedAudioTrack(current)) {
            return false;
        }
        if (current != null && !applyVideoDisabled(current, enabled)) {
            return false;
        }
        this.audioOnlyEnabled = enabled;
        return true;
    }

    public boolean isAudioOnly() {
        return this.audioOnlyEnabled;
    }

    public boolean isNormalizeEnabled() {
        return this.normalizeEnabled;
    }

    public float getUserVolume() {
        return this.userVolume;
    }

    public int getBoostMillibels() {
        return this.lastResult.boostMillibels;
    }

    public double getAppliedGainDb() {
        return this.lastResult.appliedGainDb;
    }

    /** Releases the enhancer and forgets the player. Safe to call twice. */
    public void release() {
        releaseEnhancer();
        this.player = null;
        this.audioSessionId = C.AUDIO_SESSION_ID_UNSET;
        this.volumeInfo = null;
        this.audioOnlyEnabled = false;
    }

    private void applyEnhancer(int boostMillibels) {
        if (boostMillibels <= 0 || this.audioSessionId <= 0) {
            releaseEnhancer();
            return;
        }
        try {
            if (this.loudnessEnhancer == null || this.enhancerSessionId != this.audioSessionId) {
                releaseEnhancer();
                this.loudnessEnhancer = new LoudnessEnhancer(this.audioSessionId);
                this.enhancerSessionId = this.audioSessionId;
            }
            this.loudnessEnhancer.setTargetGain(boostMillibels);
            this.loudnessEnhancer.setEnabled(true);
        } catch (Throwable ignored) {
            // Unsupported HAL, rejected session id, Robolectric: keep playing.
            releaseEnhancer();
        }
    }

    private void releaseEnhancer() {
        LoudnessEnhancer enhancer = this.loudnessEnhancer;
        this.loudnessEnhancer = null;
        this.enhancerSessionId = C.AUDIO_SESSION_ID_UNSET;
        if (enhancer == null) {
            return;
        }
        try {
            enhancer.setEnabled(false);
        } catch (Throwable ignored) {
            // Best effort: the effect is being torn down anyway.
        }
        try {
            enhancer.release();
        } catch (Throwable ignored) {
            // Best effort.
        }
    }

    private static int readAudioSessionId(ExoPlayer player) {
        try {
            int id = player.getAudioSessionId();
            return id > 0 ? id : C.AUDIO_SESSION_ID_UNSET;
        } catch (Throwable ignored) {
            return C.AUDIO_SESSION_ID_UNSET;
        }
    }

    /** Unknown tracks are treated as "may have audio" so the toggle still works. */
    private static boolean hasSupportedAudioTrack(ExoPlayer player) {
        try {
            Tracks tracks = player.getCurrentTracks();
            if (tracks == null || tracks.isEmpty()) {
                return true;
            }
            return tracks.isTypeSupported(C.TRACK_TYPE_AUDIO);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static boolean applyVideoDisabled(ExoPlayer player, boolean disabled) {
        try {
            TrackSelectionParameters params = player.getTrackSelectionParameters();
            player.setTrackSelectionParameters(params.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disabled)
                    .build());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
