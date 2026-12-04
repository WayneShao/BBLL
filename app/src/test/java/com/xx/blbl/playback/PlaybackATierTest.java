package com.xx.blbl.playback;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.common.PlayerSettingModel;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.playback.live.LiveStreamPlan;
import com.xx.blbl.player.BufferPresetPreferences;
import com.xx.blbl.playback.media3.PlaybackRuntimeConfig;
import com.xx.blbl.ui.adapter.live.LiveHomeLaneAdapter;
import com.xx.blbl.ui.dialog.LiveStreamOptionsDialog;
import com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PlaybackATierTest {

    @Test
    public void liveStreamOptionsDialogRoutesQualityLineAudioAndSleep() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);

            LiveStreamPlan plan = new LiveStreamPlan(
                    10086L, 1, 10000,
                    Arrays.asList(
                            new LiveStreamPlan.QualityOption(10000, "原画"),
                            new LiveStreamPlan.QualityOption(400, "蓝光")),
                    Arrays.asList(
                            new LiveStreamPlan.LineOption("线路 1", "a.live", "https://a.live/1.flv"),
                            new LiveStreamPlan.LineOption("线路 2", "b.live", "https://b.live/1.flv")),
                    0);
            AtomicInteger pickedQn = new AtomicInteger(-1);
            AtomicInteger pickedLine = new AtomicInteger(-1);
            AtomicBoolean audioOpened = new AtomicBoolean(false);
            AtomicBoolean sleepOpened = new AtomicBoolean(false);

            AppCompatDialog dialog = LiveStreamOptionsDialog.show(activity, plan,
                    new LiveStreamOptionsDialog.Listener() {
                        @Override public void onSelectQuality(int qn) { pickedQn.set(qn); }
                        @Override public void onSelectLine(int lineIndex) { pickedLine.set(lineIndex); }
                        @Override public void onOpenAudioControl() { audioOpened.set(true); }
                        @Override public void onOpenSleepTimer() { sleepOpened.set(true); }
                    });
            View root = dialog.findViewById(android.R.id.content);
            assertNotNull(root);
            View qBtn = root.findViewWithTag(LiveStreamOptionsDialog.TAG_QUALITY_PREFIX + "400");
            assertNotNull(qBtn);
            qBtn.performClick();
            assertEquals(400, pickedQn.get());
            dialog.dismiss();

            AppCompatDialog dialog2 = LiveStreamOptionsDialog.show(activity, plan,
                    new LiveStreamOptionsDialog.Listener() {
                        @Override public void onSelectQuality(int qn) {}
                        @Override public void onSelectLine(int lineIndex) { pickedLine.set(lineIndex); }
                        @Override public void onOpenAudioControl() { audioOpened.set(true); }
                        @Override public void onOpenSleepTimer() { sleepOpened.set(true); }
                    });
            View root2 = dialog2.findViewById(android.R.id.content);
            View lineBtn = root2.findViewWithTag(LiveStreamOptionsDialog.TAG_LINE_PREFIX + "1");
            assertNotNull(lineBtn);
            lineBtn.performClick();
            assertEquals(1, pickedLine.get());
            dialog2.dismiss();

            AppCompatDialog dialog3 = LiveStreamOptionsDialog.show(activity, plan,
                    new LiveStreamOptionsDialog.Listener() {
                        @Override public void onSelectQuality(int qn) {}
                        @Override public void onSelectLine(int lineIndex) {}
                        @Override public void onOpenAudioControl() { audioOpened.set(true); }
                        @Override public void onOpenSleepTimer() { sleepOpened.set(true); }
                    });
            View root3 = dialog3.findViewById(android.R.id.content);
            root3.findViewWithTag(LiveStreamOptionsDialog.TAG_AUDIO_CONTROL).performClick();
            assertTrue(audioOpened.get());
            dialog3.dismiss();

            AppCompatDialog dialog4 = LiveStreamOptionsDialog.show(activity, plan,
                    new LiveStreamOptionsDialog.Listener() {
                        @Override public void onSelectQuality(int qn) {}
                        @Override public void onSelectLine(int lineIndex) {}
                        @Override public void onOpenAudioControl() {}
                        @Override public void onOpenSleepTimer() { sleepOpened.set(true); }
                    });
            View root4 = dialog4.findViewById(android.R.id.content);
            root4.findViewWithTag(LiveStreamOptionsDialog.TAG_SLEEP_TIMER).performClick();
            assertTrue(sleepOpened.get());
            dialog4.dismiss();
        }
    }

    @Test
    public void liveHomeLaneAdapterCountsFollowingLaneCorrectly() {
        LiveHomeLaneAdapter adapter = new LiveHomeLaneAdapter();
        assertEquals(0, adapter.getItemCount());
        LiveRoomItem item = new LiveRoomItem();
        item.setRoomid(777);
        item.setTitle("Live Room");
        adapter.setFollowingRooms(Collections.singletonList(item));
        assertEquals(1, adapter.getItemCount());
        adapter.setFollowingRooms(Collections.emptyList());
        assertEquals(0, adapter.getItemCount());
    }

    @Test
    public void bufferPresetPreferencesPersistAndApplyToRuntime() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            BufferPresetPreferences.save(activity, BufferPreset.STABLE);
            assertEquals(BufferPreset.STABLE, BufferPresetPreferences.load(activity));
            BufferPresetPreferences.applyToRuntime(activity);
            assertEquals(BufferPreset.STABLE.getBufferForPlaybackMs(),
                    PlaybackRuntimeConfig.getBufferForPlaybackMs());
            assertEquals(BufferPreset.STABLE.getBufferForPlaybackAfterRebufferMs(),
                    PlaybackRuntimeConfig.getBufferForPlaybackAfterRebufferMs());

            BufferPresetPreferences.save(activity, BufferPreset.BALANCED);
            BufferPresetPreferences.applyToRuntime(activity);
        }
    }
}
