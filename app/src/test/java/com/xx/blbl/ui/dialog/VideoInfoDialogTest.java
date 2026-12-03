package com.xx.blbl.ui.dialog;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.widget.TextView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class VideoInfoDialogTest {
    @Test public void showsCurrentVideoAndDismissesFromFocusableCloseButton() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            VideoModel video = new VideoModel();
            video.setTitle("测试标题");
            video.setDesc("第一行\n第二行");
            video.setPic("//example.invalid/cover.jpg");
            AtomicInteger covers = new AtomicInteger();
            VideoInfoDialog.show(activity, video, (url, image) -> {
                assertEquals(video.getPic(), url);
                Dialog shown = ShadowDialog.getLatestDialog();
                assertTrue(shown.isShowing());
                assertSame(shown.findViewById(R.id.imageView), image);
                covers.incrementAndGet();
            });
            Dialog dialog = ShadowDialog.getLatestDialog();
            assertEquals(1, covers.get());
            assertEquals(video.getTitle(), ((TextView) dialog.findViewById(R.id.text_title)).getText().toString());
            assertEquals(video.getDesc(), ((TextView) dialog.findViewById(R.id.text_description)).getText().toString());
            assertTrue(dialog.findViewById(R.id.button_close).isFocusable());
            assertTrue(dialog.findViewById(R.id.button_close).performClick());
            assertFalse(dialog.isShowing());
        }
    }
}
