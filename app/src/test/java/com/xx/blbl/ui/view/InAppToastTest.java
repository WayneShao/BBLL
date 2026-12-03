package com.xx.blbl.ui.view;

import static org.junit.Assert.*;

import android.app.Activity;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class InAppToastTest {
    @Test public void displaysAndDismissesMessageInAnOrdinaryActivityWithoutAMenu() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            FrameLayout screen = new FrameLayout(activity);
            activity.setContentView(screen);
            assertEquals(0, screen.getChildCount());

            InAppToast.show(activity, "Playback failed", 0);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals("message attached to the activity content", 1, screen.getChildCount());
            ViewGroup overlay = (ViewGroup) screen.getChildAt(0);
            assertEquals("Playback failed", ((TextView) overlay.getChildAt(0)).getText().toString());

            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2300));
            assertEquals(0, screen.getChildCount());
        }
    }
}
