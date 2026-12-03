package com.xx.blbl.ui.fragment.main;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.TextView;
import com.google.android.flexbox.FlexboxLayout;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class RecentSearchViewTest {
    @Test public void recentWordsAreFocusableNewestFirstAndReuseReplacesTheList() {
        try (ActivityController<Activity> activity = Robolectric.buildActivity(Activity.class).setup()) {
            TextView title = new TextView(activity.get());
            FlexboxLayout group = new FlexboxLayout(activity.get());
            title.setVisibility(View.GONE);
            group.setVisibility(View.GONE);
            AtomicReference<String> selected = new AtomicReference<>();
            List<String> history = Arrays.asList("旧词", "新词");
            View.OnClickListener select = view -> selected.set((String) view.getTag());

            RecentSearchView.show(activity.get(), title, group, history, select);
            assertEquals(View.VISIBLE, title.getVisibility());
            assertEquals(View.VISIBLE, group.getVisibility());
            assertEquals(2, group.getChildCount());
            TextView first = (TextView) group.getChildAt(0);
            assertEquals("新词", first.getText().toString());
            assertEquals("旧词", group.getChildAt(1).getTag());
            assertTrue(first.isFocusable());
            assertTrue(first.performClick());
            assertEquals("新词", selected.get());
            assertEquals(Arrays.asList("旧词", "新词"), history);

            RecentSearchView.show(activity.get(), title, group, Collections.singletonList("保留"), select);
            assertEquals(1, group.getChildCount());
            assertEquals("保留", group.getChildAt(0).getTag());
        }
    }
}
