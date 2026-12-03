package com.xx.blbl.ui.adapter.series;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.AllSeriesFilterOption;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SeriesFilterAdapterTest {
    @Test public void selectionAndRecycledRowDisplayFollowTheQueryModel() {
        try (ActivityController<Activity> window = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = window.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            RecyclerView list = new RecyclerView(activity);
            list.setLayoutManager(new LinearLayoutManager(activity));
            int[] clicked = {-1};
            int[] gains = {0};
            SeriesFilterAdapter adapter = new SeriesFilterAdapter((view, row) -> clicked[0] = row, () -> gains[0]++);
            AllSeriesFilterModel filter = new AllSeriesFilterModel();
            filter.setTitle("状态");
            filter.setOptions(Arrays.asList(option("全部状态"), option("完结")));
            adapter.replace(Collections.singletonList(filter));
            list.setAdapter(adapter);
            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            View outside = new View(activity);
            outside.setFocusableInTouchMode(true);
            content.addView(outside, 10, 10);
            content.addView(list);
            activity.setContentView(content);
            list.measure(android.view.View.MeasureSpec.makeMeasureSpec(800, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(600, android.view.View.MeasureSpec.EXACTLY));
            list.layout(0, 0, 800, 600);
            SeriesFilterAdapter.Holder holder = (SeriesFilterAdapter.Holder) list.findViewHolderForAdapterPosition(0);
            assertNotNull(holder);
            TextView label = holder.itemView.findViewById(R.id.text_filter);
            assertEquals("全部状态", label.getText().toString());
            int defaultColor = label.getCurrentTextColor();
            View button = holder.itemView.findViewById(R.id.click_view);
            button.setFocusableInTouchMode(true);
            assertTrue(outside.requestFocus());
            int before = gains[0];
            assertTrue(button.requestFocus());
            assertTrue(outside.requestFocus());
            assertEquals("open the filter panel on gain, not on loss", before + 1, gains[0]);
            button.performClick();
            assertEquals(0, clicked[0]);
            adapter.select(0, 1);
            adapter.onBindViewHolder(holder, 0);
            assertEquals(1, adapter.filters().get(0).getCurrentSelect());
            assertEquals("完结", label.getText().toString());
            assertNotEquals(defaultColor, label.getCurrentTextColor());
            adapter.select(0, 3);
            adapter.onBindViewHolder(holder, 0);
            assertEquals("全部状态", label.getText().toString());
            assertEquals(defaultColor, label.getCurrentTextColor());
            filter.setOptions(null);
            adapter.onBindViewHolder(holder, 0);
            assertEquals("状态", label.getText().toString());
        }
    }

    private static AllSeriesFilterOption option(String title) {
        AllSeriesFilterOption option = new AllSeriesFilterOption();
        option.setTitle(title);
        return option;
    }
}
