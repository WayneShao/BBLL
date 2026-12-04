package com.xx.blbl.playback;

/**
 * Turns Bilibili's per-video loudness metadata into a safe gain decision.
 *
 * <p>Pure Java on purpose: this file is compiled by {@code :tv-playback} and is
 * unit-tested on the JVM without Android, so it must not import anything from
 * {@code android.*} or media3. The caller applies the result to the player
 * ({@code volumeMultiplier}) and to a {@code LoudnessEnhancer}
 * ({@code boostMillibels}).</p>
 *
 * <p>Bilibili reports {@code measured_i} in LUFS (integrated loudness) and
 * {@code measured_tp} in dBTP (true peak). A typical target is -14 LUFS with
 * -1 dBTP of headroom. Attenuation is always done with the player volume, which
 * is lossless for the decoded PCM; boosting is only ever done digitally through
 * the enhancer, capped at +6 dB so quiet dialogue becomes audible without
 * amplifying codec noise into distortion.</p>
 */
public final class AudioGainCalculator {

    /** Target integrated loudness when the response carries no usable one. */
    public static final double DEFAULT_TARGET_LUFS = -14.0;

    /** Largest attenuation the volume path will apply, in dB. */
    public static final double MAX_ATTENUATION_DB = -12.0;

    /** Largest digital boost the enhancer path will apply, in dB. */
    public static final double MAX_BOOST_DB = 6.0;

    /** True-peak ceiling: boost/attenuate so the peak lands at most here. */
    public static final double TRUE_PEAK_CEILING_DBTP = -1.0;

    /** Loudness enhancer gain is expressed in millibels. */
    private static final int MAX_BOOST_MILLIBELS = 600;

    private AudioGainCalculator() {
    }

    /**
     * Immutable outcome. {@code volumeMultiplier} is what the player volume must
     * be set to (already clamped to 0..1), {@code boostMillibels} is what a
     * {@code LoudnessEnhancer} must be set to, and {@code appliedGainDb} is the
     * gain actually applied, in dB (negative = attenuation).
     */
    public static final class Result {
        public final float volumeMultiplier;
        public final int boostMillibels;
        public final double appliedGainDb;

        Result(float volumeMultiplier, int boostMillibels, double appliedGainDb) {
            this.volumeMultiplier = volumeMultiplier;
            this.boostMillibels = boostMillibels;
            this.appliedGainDb = appliedGainDb;
        }

        @Override
        public String toString() {
            return "AudioGainCalculator.Result(volumeMultiplier=" + this.volumeMultiplier
                    + ", boostMillibels=" + this.boostMillibels
                    + ", appliedGainDb=" + this.appliedGainDb + ')';
        }
    }

    /**
     * Computes the gain for one track.
     *
     * @param userVolume        user-chosen independent volume, 0..1
     * @param normalizeEnabled  whether the user enabled loudness normalization
     * @param measuredI         measured integrated loudness in LUFS, or null
     * @param measuredTp        measured true peak in dBTP, or null
     * @param targetI           target integrated loudness in LUFS, or null
     */
    public static Result compute(float userVolume, boolean normalizeEnabled,
            Double measuredI, Double measuredTp, Double targetI) {
        float volume = clampVolume(userVolume);
        if (!normalizeEnabled || measuredI == null || !Double.isFinite(measuredI)) {
            return new Result(volume, 0, 0.0);
        }

        double target = (targetI != null && Double.isFinite(targetI))
                ? targetI : DEFAULT_TARGET_LUFS;
        double deltaDb = target - measuredI;

        if (measuredTp != null && Double.isFinite(measuredTp)) {
            // Never push the loudest sample past the true-peak ceiling.
            deltaDb = Math.min(deltaDb, TRUE_PEAK_CEILING_DBTP - measuredTp);
        }
        deltaDb = Math.max(MAX_ATTENUATION_DB, Math.min(MAX_BOOST_DB, deltaDb));

        if (deltaDb <= 0.0) {
            float attenuation = (float) Math.pow(10.0, deltaDb / 20.0);
            return new Result(clampVolume(volume * attenuation), 0, deltaDb);
        }

        int boostMillibels = (int) Math.round(deltaDb * 100.0);
        boostMillibels = Math.max(0, Math.min(MAX_BOOST_MILLIBELS, boostMillibels));
        return new Result(volume, boostMillibels, boostMillibels / 100.0);
    }

    /**
     * Clamps a volume to 0..1. A non-finite value is treated as muted rather
     * than passed through: {@code ExoPlayer.setVolume(NaN)} is not safe and an
     * accidental boost is worse than a silent frame.
     */
    public static float clampVolume(float volume) {
        if (!(volume >= 0f)) {
            return 0f;
        }
        return volume > 1f ? 1f : volume;
    }

    /** Converts a 0..100 preference value to a 0..1 volume. */
    public static float percentToFraction(int percent) {
        int clamped = Math.max(0, Math.min(100, percent));
        return clamped / 100f;
    }

    /** Converts a 0..1 volume to a 0..100 preference value. */
    public static int fractionToPercent(float fraction) {
        return Math.round(clampVolume(fraction) * 100f);
    }
}
