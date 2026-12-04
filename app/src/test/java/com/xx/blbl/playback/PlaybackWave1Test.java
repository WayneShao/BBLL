package com.xx.blbl.playback;

import android.app.Application;
import android.content.Context;
import org.robolectric.RuntimeEnvironment;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.player.IncognitoPreferences;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PlaybackWave1Test {

    @Test
    public void tempSpeedBoostsAndRestoresPriorSpeed() {
        TempSpeedController ctrl = new TempSpeedController();
        assertFalse(ctrl.isActive());
        assertEquals(2.0f, ctrl.engage(1.25f), 0.001f);
        assertTrue(ctrl.isActive());
        assertEquals(-1f, ctrl.engage(1.5f), 0.001f);
        assertEquals(1.25f, ctrl.release(), 0.001f);
        assertFalse(ctrl.isActive());
        assertEquals(-1f, ctrl.release(), 0.001f);

        // Already at 2.0x -> boosts to 3.0x and restores 2.0x
        assertEquals(3.0f, ctrl.engage(2.0f), 0.001f);
        assertEquals(2.0f, ctrl.release(), 0.001f);
    }

    @Test
    public void sleepTimerWarnsBeforeExpiringAndConsumesEpisodeEnd() {
        SleepTimerController timer = new SleepTimerController();
        assertFalse(timer.isActive());
        timer.select(SleepTimerController.Mode.MINUTES_15, 1000L);
        assertTrue(timer.isTimed());
        assertEquals(SleepTimerController.TickResult.NONE, timer.onTick(1000L + 14L * 60_000L));
        assertEquals(SleepTimerController.TickResult.WARN_SOON,
                timer.onTick(1000L + 15L * 60_000L - 5_000L));
        assertEquals(SleepTimerController.TickResult.NONE,
                timer.onTick(1000L + 15L * 60_000L - 2_000L));
        assertEquals(SleepTimerController.TickResult.EXPIRED,
                timer.onTick(1000L + 15L * 60_000L));
        assertFalse(timer.isActive());

        timer.select(SleepTimerController.Mode.AFTER_EPISODE, 5000L);
        assertTrue(timer.isActive());
        assertFalse(timer.isTimed());
        assertTrue(timer.consumeEpisodeEnd());
        assertFalse(timer.isActive());
        assertFalse(timer.consumeEpisodeEnd());
    }

    @Test
    public void incognitoPreferenceDefaultsOffAndPersistsToggle() {
        Context ctx = RuntimeEnvironment.getApplication();
        IncognitoPreferences.setEnabled(ctx, false);
        assertFalse(IncognitoPreferences.isEnabled(ctx));
        assertTrue(IncognitoPreferences.toggle(ctx));
        assertTrue(IncognitoPreferences.isEnabled(ctx));
        assertFalse(IncognitoPreferences.toggle(ctx));
        assertFalse(IncognitoPreferences.isEnabled(ctx));
    }

    @Test
    public void continuationEnumPreservesLegacyOrdersAndAddsLoops() {
        assertEquals(0, ContinuationPlayEnum.Disable.getOrder());
        assertEquals(1, ContinuationPlayEnum.Recommend.getOrder());
        assertEquals(2, ContinuationPlayEnum.CurrentList.getOrder());
        assertEquals(3, ContinuationPlayEnum.PlayEpisode.getOrder());
        assertEquals(4, ContinuationPlayEnum.SingleLoop.getOrder());
        assertEquals(5, ContinuationPlayEnum.ListLoop.getOrder());
    }
}
