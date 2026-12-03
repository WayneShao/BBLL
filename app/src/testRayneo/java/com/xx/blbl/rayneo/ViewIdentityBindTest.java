package com.xx.blbl.rayneo;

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
import com.xx.blbl.ui.adapter.series.SeriesFilterAdapter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * A queued X3 Pro input action remembers the view it was captured on. A
 * {@link RecyclerView} may rebind that very view, at the same adapter index,
 * with different content while the row is attached, visible and enabled. The
 * rebind must invalidate the remembered target, while ordinary focus movement
 * and rebinds of other rows must not.
 *
 * <p>The cases drive the real {@link SeriesFilterAdapter} through a real
 * {@link RecyclerView}: the adapter's own {@code onBindViewHolder} is the
 * production bind entry point, so a missing bind marker is exactly what the
 * failing assertions report.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class ViewIdentityBindTest {

    @Test
    public void rebindOfSameHolderAtSameIndexInvalidatesQueuedTarget() {
        try (ActivityController<Activity> window = Robolectric.buildActivity(Activity.class).setup()) {
            Harness harness = Harness.attach(appCompat(window.get()), 2);
            RecyclerView.ViewHolder row = harness.holder(0);
            View root = row.itemView.getRootView();
            View button = row.itemView.findViewById(R.id.click_view);
            button.setFocusableInTouchMode(true);

            assertTrue("the bound row must be attached", row.itemView.isAttachedToWindow());
            assertTrue("the bound row must be visible", row.itemView.isShown());
            assertTrue("the bound row must be enabled", row.itemView.isEnabled());

            ViewIdentity rowIdentity = new ViewIdentity(root, row.itemView);
            ViewIdentity nestedIdentity = new ViewIdentity(root, button);
            assertTrue(rowIdentity.matches(root));
            assertTrue(nestedIdentity.matches(root));

            assertTrue(button.requestFocus());
            assertTrue("focus alone must keep the queued target", nestedIdentity.matches(root));
            assertTrue(rowIdentity.matches(root));

            // Same adapter index, same holder instance, different content.
            harness.rebind(0, 1);
            assertEquals("完结", harness.label(0));
            assertSame("the same holder must stay bound at index 0", row, harness.holder(0));

            assertFalse("a rebind of the same holder must invalidate its queued target",
                    rowIdentity.matches(root));
            assertFalse("a rebind must also invalidate a nested target inside the holder",
                    nestedIdentity.matches(root));
            assertTrue("a target captured after the rebind must be valid",
                    new ViewIdentity(root, harness.holder(0).itemView).matches(root));
        }
    }

    @Test
    public void rebindOfAnotherRowKeepsTheQueuedTarget() {
        try (ActivityController<Activity> window = Robolectric.buildActivity(Activity.class).setup()) {
            Harness harness = Harness.attach(appCompat(window.get()), 3);
            View root = harness.holder(0).itemView.getRootView();
            ViewIdentity rowIdentity = new ViewIdentity(root, harness.holder(0).itemView);
            assertTrue(rowIdentity.matches(root));

            harness.rebind(1, 1);
            assertEquals("完结", harness.label(1));
            assertTrue("binding a different row must not invalidate this target",
                    rowIdentity.matches(root));
        }
    }

    private static Activity appCompat(Activity activity) {
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
        return activity;
    }

    private static final class Harness {
        private final RecyclerView list;
        private final SeriesFilterAdapter adapter;

        private Harness(RecyclerView list, SeriesFilterAdapter adapter) {
            this.list = list;
            this.adapter = adapter;
        }

        static Harness attach(Activity activity, int rows) {
            RecyclerView list = new RecyclerView(activity);
            list.setLayoutManager(new LinearLayoutManager(activity));
            // In-place rebind: the row keeps its view instance and only its
            // content changes. This is what a null animator (or a view coming
            // back from the cache) does, and it is the case a structural check
            // cannot see.
            list.setItemAnimator(null);
            SeriesFilterAdapter adapter = new SeriesFilterAdapter((view, row) -> { }, () -> { });
            List<AllSeriesFilterModel> filters = new ArrayList<>();
            for (int i = 0; i < rows; i++) {
                AllSeriesFilterModel filter = new AllSeriesFilterModel();
                filter.setTitle("row" + i);
                filter.setOptions(Arrays.asList(option("全部状态"), option("完结")));
                filters.add(filter);
            }
            adapter.replace(filters);
            list.setAdapter(adapter);

            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.addView(list);
            activity.setContentView(content);

            Harness harness = new Harness(list, adapter);
            harness.layout();
            return harness;
        }

        void layout() {
            list.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
            list.layout(0, 0, 1000, 2000);
        }

        RecyclerView.ViewHolder holder(int position) {
            RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
            assertNotNull("row " + position + " was not laid out", holder);
            return holder;
        }

        String label(int position) {
            TextView text = (TextView) holder(position).itemView.findViewById(R.id.text_filter);
            assertNotNull("row " + position + " has no filter label", text);
            return text.getText().toString();
        }

        void rebind(int position, int option) {
            adapter.select(position, option);
            layout();
        }

        private static AllSeriesFilterOption option(String title) {
            AllSeriesFilterOption option = new AllSeriesFilterOption();
            option.setTitle(title);
            return option;
        }
    }
}
