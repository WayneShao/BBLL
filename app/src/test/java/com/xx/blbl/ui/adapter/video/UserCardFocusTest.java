package com.xx.blbl.ui.adapter.video;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.LinearLayout;
import com.xx.blbl.R;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class UserCardFocusTest {
    @Test public void titleScrollsOnlyWhileItsCardHasFocus() {
        try (ActivityController<Activity> window = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = window.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            LinearLayout list = new LinearLayout(activity);
            View other = new View(activity);
            other.setFocusableInTouchMode(true);
            list.addView(other);
            View card = activity.getLayoutInflater().inflate(R.layout.cell_user, list, false);
            list.addView(card);
            card.setFocusableInTouchMode(true);
            List<Boolean> changes = new ArrayList<>();
            UserCardHolder holder = new UserCardHolder(card, (view, position) -> fail(),
                    (view, position) -> changes.add(view.hasFocus()));
            activity.setContentView(list);
            assertTrue(other.requestFocus());
            changes.clear();
            assertTrue(card.requestFocus());
            assertTrue("focused user name must be selected for marquee", holder.title.isSelected());
            assertTrue(other.requestFocus());
            assertFalse(holder.title.isSelected());
            assertEquals(Arrays.asList(true, false), changes);
        }
    }
}
