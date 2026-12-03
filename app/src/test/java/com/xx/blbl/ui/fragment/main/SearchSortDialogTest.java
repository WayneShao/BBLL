package com.xx.blbl.ui.fragment.main;

import android.app.Activity;
import android.app.Application;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.xx.blbl.model.search.SearchVideoOrder;
import java.util.concurrent.atomic.AtomicReference;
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
public class SearchSortDialogTest {
    @Test public void everyDisplayedOrderSelectsItsApiValueUpdatesTheLabelAndCloses() {
        String[] expected = {"totalrank", "click", "pubdate", "dm", "stow", "scores"};
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            TextView label = new TextView(activity);
            for (int i = 0; i < expected.length; i++) {
                AtomicReference<SearchVideoOrder> selected = new AtomicReference<>();
                SearchSortDialog.show(activity, label, selected::set);
                AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
                assertTrue(dialog.isShowing());
                ListView list = dialog.getListView();
                assertEquals(expected.length, list.getCount());
                String shown = list.getItemAtPosition(i).toString();
                list.performItemClick(list.getAdapter().getView(i, null, list), i, i);
                assertEquals(expected[i], selected.get().getValue());
                assertEquals(selected.get().getShowName(), shown);
                assertEquals(shown, label.getText().toString());
                assertFalse(dialog.isShowing());
            }
        }
    }
}
