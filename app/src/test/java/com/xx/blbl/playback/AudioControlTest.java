package com.xx.blbl.playback;

import android.content.Context;
import android.content.SharedPreferences;
import com.xx.blbl.player.AudioControlPreferences;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Wave 1 checks for the A4 audio building blocks: the pure gain math and the
 * persisted volume/loudness preferences.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class AudioControlTest {

    private Context context;

    @Before
    public void setUp() {
        this.context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = this.context.getSharedPreferences(
                AudioControlPreferences.FILE, Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
    }

    @Test
    public void unityWhenNormalizationIsOffOrMetadataIsUnusable() {
        AudioGainCalculator.Result off = AudioGainCalculator.compute(
                0.8f, false, -6.0, -0.5, -14.0);
        assertEquals(0.8f, off.volumeMultiplier, 0.0001f);
        assertEquals(0, off.boostMillibels);
        assertEquals(0.0, off.appliedGainDb, 0.000001);

        AudioGainCalculator.Result missing = AudioGainCalculator.compute(
                0.8f, true, null, null, null);
        assertEquals(0.8f, missing.volumeMultiplier, 0.0001f);
        assertEquals(0, missing.boostMillibels);

        AudioGainCalculator.Result notANumber = AudioGainCalculator.compute(
                0.8f, true, Double.NaN, -0.5, -14.0);
        assertEquals(0.8f, notANumber.volumeMultiplier, 0.0001f);
        assertEquals(0, notANumber.boostMillibels);

        AudioGainCalculator.Result infinite = AudioGainCalculator.compute(
                0.8f, true, Double.NEGATIVE_INFINITY, null, null);
        assertEquals(0.8f, infinite.volumeMultiplier, 0.0001f);
    }

    @Test
    public void loudTrackIsAttenuatedByTheLufsDelta() {
        // -6 LUFS measured against the -14 LUFS default target is -8 dB.
        AudioGainCalculator.Result loud = AudioGainCalculator.compute(
                1f, true, -6.0, null, null);
        assertEquals((float) Math.pow(10.0, -8.0 / 20.0), loud.volumeMultiplier, 0.0001f);
        assertEquals(0.3981f, loud.volumeMultiplier, 0.001f);
        assertEquals(0, loud.boostMillibels);
        assertEquals(-8.0, loud.appliedGainDb, 0.000001);

        // An explicit target from the response wins over the default.
        AudioGainCalculator.Result explicitTarget = AudioGainCalculator.compute(
                1f, true, -10.0, null, -20.0);
        assertEquals((float) Math.pow(10.0, -10.0 / 20.0),
                explicitTarget.volumeMultiplier, 0.0001f);
        assertEquals(-10.0, explicitTarget.appliedGainDb, 0.000001);
    }

    @Test
    public void quietTrackBoostsThroughTheEnhancerAndCapsAtSixDb() {
        // -22 LUFS is 8 dB below target: capped to +6 dB = 600 millibels.
        AudioGainCalculator.Result quiet = AudioGainCalculator.compute(
                1f, true, -22.0, null, null);
        assertEquals(1f, quiet.volumeMultiplier, 0.0001f);
        assertEquals(600, quiet.boostMillibels);
        assertEquals(6.0, quiet.appliedGainDb, 0.000001);

        AudioGainCalculator.Result mild = AudioGainCalculator.compute(
                1f, true, -18.0, null, null);
        assertEquals(400, mild.boostMillibels);
        assertEquals(4.0, mild.appliedGainDb, 0.000001);
    }

    @Test
    public void truePeakHeadroomLimitsBothBoostAndAttenuation() {
        // The track is quiet on average but its peak is +3 dBTP:
        // -1 - 3 = -4 dB, so it is attenuated instead of boosted.
        AudioGainCalculator.Result hotPeak = AudioGainCalculator.compute(
                1f, true, -22.0, 3.0, null);
        assertEquals(0, hotPeak.boostMillibels);
        assertEquals((float) Math.pow(10.0, -4.0 / 20.0),
                hotPeak.volumeMultiplier, 0.0001f);
        assertEquals(-4.0, hotPeak.appliedGainDb, 0.000001);

        // A peak just below the ceiling leaves only -0.5 dB of headroom, so a
        // track that wanted +8 dB ends up attenuated by 0.5 dB instead.
        AudioGainCalculator.Result nearCeiling = AudioGainCalculator.compute(
                1f, true, -22.0, -0.5, null);
        assertEquals(0, nearCeiling.boostMillibels);
        assertEquals((float) Math.pow(10.0, -0.5 / 20.0),
                nearCeiling.volumeMultiplier, 0.0001f);
        assertEquals(-0.5, nearCeiling.appliedGainDb, 0.000001);

        // The peak ceiling is an upper bound on gain: it never turns an
        // existing -8 dB attenuation into a smaller one.
        AudioGainCalculator.Result stillLoud = AudioGainCalculator.compute(
                1f, true, -6.0, -0.5, null);
        assertEquals(0.3981f, stillLoud.volumeMultiplier, 0.001f);
        assertEquals(-8.0, stillLoud.appliedGainDb, 0.000001);
    }

    @Test
    public void userVolumeScalesIndependentlyOfNormalization() {
        // Boost path keeps the user's volume and only lifts via the enhancer.
        AudioGainCalculator.Result quietHalf = AudioGainCalculator.compute(
                0.5f, true, -20.0, null, null);
        assertEquals(0.5f, quietHalf.volumeMultiplier, 0.0001f);
        assertEquals(600, quietHalf.boostMillibels);

        // Attenuation path multiplies the user's volume.
        AudioGainCalculator.Result loudHalf = AudioGainCalculator.compute(
                0.5f, true, -6.0, null, null);
        assertEquals(0.5f * 0.3981f, loudHalf.volumeMultiplier, 0.001f);

        // With normalization off the user's volume passes through untouched.
        assertEquals(0.5f, AudioGainCalculator.compute(0.5f, false, -6.0, null, null)
                .volumeMultiplier, 0.0001f);

        // Volume is clamped to 0..1.
        assertEquals(1f, AudioGainCalculator.compute(2f, false, null, null, null)
                .volumeMultiplier, 0.0001f);
        assertEquals(0f, AudioGainCalculator.compute(-1f, false, null, null, null)
                .volumeMultiplier, 0.0001f);
    }

    @Test
    public void attenuationIsCappedAtMinusTwelveDb() {
        AudioGainCalculator.Result veryLoud = AudioGainCalculator.compute(
                1f, true, 0.0, null, null);
        assertEquals((float) Math.pow(10.0, -12.0 / 20.0),
                veryLoud.volumeMultiplier, 0.0001f);
        assertEquals(-12.0, veryLoud.appliedGainDb, 0.000001);
        assertEquals(0, veryLoud.boostMillibels);
    }

    @Test
    public void preferencesDefaultToOneHundredPercentAndNormalizationOff() {
        assertEquals(100, AudioControlPreferences.getVolumePercent(this.context));
        assertEquals(1f, AudioControlPreferences.getVolumeFraction(this.context), 0.0001f);
        assertFalse(AudioControlPreferences.isLoudnessNormalizationEnabled(this.context));
    }

    @Test
    public void preferencesSaveLoadAndClamp() {
        AudioControlPreferences.setVolumePercent(this.context, 42);
        assertEquals(42, AudioControlPreferences.getVolumePercent(this.context));
        assertEquals(0.42f, AudioControlPreferences.getVolumeFraction(this.context), 0.0001f);

        AudioControlPreferences.setVolumePercent(this.context, 140);
        assertEquals(100, AudioControlPreferences.getVolumePercent(this.context));
        AudioControlPreferences.setVolumePercent(this.context, -5);
        assertEquals(0, AudioControlPreferences.getVolumePercent(this.context));

        assertFalse(AudioControlPreferences.isLoudnessNormalizationEnabled(this.context));
        AudioControlPreferences.setLoudnessNormalizationEnabled(this.context, true);
        assertTrue(AudioControlPreferences.isLoudnessNormalizationEnabled(this.context));
        AudioControlPreferences.setLoudnessNormalizationEnabled(this.context, false);
        assertFalse(AudioControlPreferences.isLoudnessNormalizationEnabled(this.context));
    }

    @Test
    public void preferencesSurviveAWrongStoredType() {
        SharedPreferences prefs = this.context.getSharedPreferences(
                AudioControlPreferences.FILE, Context.MODE_PRIVATE);
        prefs.edit()
                .putString(AudioControlPreferences.KEY_VOLUME_PERCENT, "broken")
                .putString(AudioControlPreferences.KEY_LOUDNESS_NORMALIZATION, "broken")
                .commit();
        assertEquals(100, AudioControlPreferences.getVolumePercent(this.context));
        assertFalse(AudioControlPreferences.isLoudnessNormalizationEnabled(this.context));
    }
}
