package com.xx.blbl.ui.dialog;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.view.View;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Focused checks for the canonical {@link EpisodeChooserDialog}.
 *
 * <p>These run the real AppCompat dialog, real layouts and a real
 * {@link RecyclerView}. The network-backed cover loader is not invoked: the
 * more-info button is checked for its visible, focusable state, and the
 * {@code VideoInfoDialog} wiring is covered by the source-contract checks.
 * The cases cover the three data modes, the initial selection and focus, the
 * more-info button and the click/dismiss ordering.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class EpisodeChooserDialogTest {

    @Test
    public void pgcModeLabelsBadgesSelectsCurrentAndReportsOneClickBeforeDismiss() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = appCompat(controller.get());

            List<EpisodeModel> episodes = new ArrayList<>();
            episodes.add(episode(101L, "", "第一话"));
            episodes.add(episode(202L, "会员", "第二话"));
            episodes.add(episode(303L, "", "第三话"));

            List<Integer> clicks = new ArrayList<>();
            List<String> order = new ArrayList<>();

            EpisodeChooserDialog.show(activity, EpisodeChooserDialog.MODE_PGC, episodes, "测试番剧",
                    video(202L, "番剧标题", "番剧简介"),
                    (view, position) -> {
                        clicks.add(position);
                        order.add("click:" + position);
                    },
                    dialog -> order.add("dismiss"));

            Dialog dialog = ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            assertEquals("测试番剧", text(dialog, R.id.top_title));
            assertEquals(View.GONE, dialog.findViewById(R.id.button_more_info).getVisibility());

            RecyclerView recycler = recycler(dialog);
            assertEquals(3, recycler.getAdapter().getItemCount());
            layout(recycler);

            assertEquals("1、第一话", text(row(recycler, 0), R.id.text_title));
            assertEquals("2、(会员)第二话", text(row(recycler, 1), R.id.text_title));
            assertEquals("3、第三话", text(row(recycler, 2), R.id.text_title));

            assertRowState(recycler, 0, false);
            assertRowState(recycler, 1, true);
            assertRowState(recycler, 2, false);

            // The dialog posts the focus request; run it after the rows exist.
            ShadowLooper.idleMainLooper();
            View selectedRow = row(recycler, 1);
            assertTrue("the playing episode should take focus", selectedRow.isFocused());
            assertTrue("focus should select the title for the marquee",
                    ((TextView) selectedRow.findViewById(R.id.text_title)).isSelected());

            View otherRow = row(recycler, 0);
            assertTrue(otherRow.requestFocus());
            assertTrue(((TextView) otherRow.findViewById(R.id.text_title)).isSelected());
            assertFalse(((TextView) selectedRow.findViewById(R.id.text_title)).isSelected());

            assertTrue(row(recycler, 2).performClick());
            ShadowLooper.idleMainLooper();
            assertEquals(Arrays.asList(2), clicks);
            assertEquals(Arrays.asList("click:2", "dismiss"), order);
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void multipartModeUsesPartNamesShowsInfoAndReportsOneClick() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = appCompat(controller.get());

            List<VideoPvModel> parts = new ArrayList<>();
            parts.add(part(11L, "第一部分"));
            parts.add(part(22L, "第二部分"));
            parts.add(part(33L, "第三部分"));

            List<Integer> clicks = new ArrayList<>();
            List<String> order = new ArrayList<>();

            EpisodeChooserDialog.show(activity, EpisodeChooserDialog.MODE_MULTIPART, parts, "ignored",
                    video(33L, "正片标题", "正片简介"),
                    (view, position) -> {
                        clicks.add(position);
                        order.add("click:" + position);
                    },
                    dialog -> order.add("dismiss"));

            Dialog dialog = ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            assertEquals(activity.getString(R.string.choose_episode), text(dialog, R.id.top_title));
            View moreInfo = dialog.findViewById(R.id.button_more_info);
            assertEquals(View.VISIBLE, moreInfo.getVisibility());
            assertEquals(activity.getString(R.string.video_info),
                    ((TextView) moreInfo).getText().toString());
            assertTrue(moreInfo.isClickable());
            assertTrue(moreInfo.isFocusable());

            RecyclerView recycler = recycler(dialog);
            assertEquals(3, recycler.getAdapter().getItemCount());
            layout(recycler);

            assertEquals("第一部分", text(row(recycler, 0), R.id.text_title));
            assertEquals("第二部分", text(row(recycler, 1), R.id.text_title));
            assertEquals("第三部分", text(row(recycler, 2), R.id.text_title));

            assertRowState(recycler, 0, false);
            assertRowState(recycler, 1, false);
            assertRowState(recycler, 2, true);

            assertTrue(row(recycler, 0).performClick());
            ShadowLooper.idleMainLooper();
            assertEquals(Arrays.asList(0), clicks);
            assertEquals(Arrays.asList("click:0", "dismiss"), order);
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void multipartWithoutCurrentHidesInfoAndKeepsDefaultSelection() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = appCompat(controller.get());

            List<VideoPvModel> parts = new ArrayList<>();
            parts.add(part(11L, "第一部分"));
            parts.add(part(22L, "第二部分"));

            List<Integer> clicks = new ArrayList<>();

            EpisodeChooserDialog.show(activity, EpisodeChooserDialog.MODE_MULTIPART, parts, null, null,
                    (view, position) -> clicks.add(position), null);

            Dialog dialog = ShadowDialog.getLatestDialog();
            assertEquals(View.GONE, dialog.findViewById(R.id.button_more_info).getVisibility());

            RecyclerView recycler = recycler(dialog);
            layout(recycler);
            // The adapter's selection field defaults to 0, exactly like the
            // shipped p031e5.c; without a current CID no row is focused.
            assertRowState(recycler, 0, true);
            assertRowState(recycler, 1, false);

            ShadowLooper.idleMainLooper();
            assertFalse(row(recycler, 0).isFocused());
            assertFalse(row(recycler, 1).isFocused());

            assertTrue(row(recycler, 1).performClick());
            ShadowLooper.idleMainLooper();
            assertEquals(Arrays.asList(1), clicks);
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void ugcModeUsesEpisodeTitlesAndTitleHeader() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = appCompat(controller.get());

            List<UgcEpisodeModel> episodes = new ArrayList<>();
            episodes.add(ugc(11L, "上"));
            episodes.add(ugc(22L, "中"));
            episodes.add(ugc(33L, "下"));

            List<Integer> clicks = new ArrayList<>();
            List<String> order = new ArrayList<>();

            EpisodeChooserDialog.show(activity, EpisodeChooserDialog.MODE_UGC, episodes, "合集标题",
                    video(22L, "合集", "合集简介"),
                    (view, position) -> {
                        clicks.add(position);
                        order.add("click:" + position);
                    },
                    dialog -> order.add("dismiss"));

            Dialog dialog = ShadowDialog.getLatestDialog();
            assertEquals("合集标题", text(dialog, R.id.top_title));
            assertEquals(View.GONE, dialog.findViewById(R.id.button_more_info).getVisibility());

            RecyclerView recycler = recycler(dialog);
            layout(recycler);

            assertEquals("上", text(row(recycler, 0), R.id.text_title));
            assertEquals("中", text(row(recycler, 1), R.id.text_title));
            assertEquals("下", text(row(recycler, 2), R.id.text_title));

            assertRowState(recycler, 0, false);
            assertRowState(recycler, 1, true);
            assertRowState(recycler, 2, false);

            assertTrue(row(recycler, 2).performClick());
            ShadowLooper.idleMainLooper();
            assertEquals(Arrays.asList(2), clicks);
            assertEquals(Arrays.asList("click:2", "dismiss"), order);
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void combinedModeListsPartsAndCollectionWithHeadersAndSeparatePicks() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = appCompat(controller.get());

            List<VideoPvModel> parts = new ArrayList<>();
            parts.add(part(11L, "第一P"));
            parts.add(part(12L, "第二P"));

            List<UgcEpisodeModel> episodes = new ArrayList<>();
            episodes.add(ugc(11L, 100L, "BV100", "上"));
            episodes.add(ugc(21L, 200L, "BV200", "下"));

            VideoModel current = video(12L, "合集视频", "简介");
            current.setAid(100L);
            current.setBvid("BV100");

            List<String> picks = new ArrayList<>();
            List<String> order = new ArrayList<>();

            EpisodeChooserDialog.showWithParts(activity, parts, episodes, "合集标题", current,
                    new EpisodeChooserDialog.PickListener() {
                        @Override
                        public void onPart(int position) {
                            picks.add("part:" + position);
                            order.add("part:" + position);
                        }

                        @Override
                        public void onEpisode(int position) {
                            picks.add("episode:" + position);
                            order.add("episode:" + position);
                        }
                    },
                    dialog -> order.add("dismiss"));

            Dialog dialog = ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            assertEquals("合集标题", text(dialog, R.id.top_title));

            RecyclerView recycler = recycler(dialog);
            assertEquals("header + 2 parts + header + 2 episodes", 6, recycler.getAdapter().getItemCount());
            layout(recycler);

            assertEquals("分P", text(row(recycler, 0), R.id.text_section));
            assertEquals("第一P", text(row(recycler, 1), R.id.text_title));
            assertEquals("第二P", text(row(recycler, 2), R.id.text_title));
            assertEquals("合集", text(row(recycler, 3), R.id.text_section));
            assertEquals("上", text(row(recycler, 4), R.id.text_title));
            assertEquals("下", text(row(recycler, 5), R.id.text_title));

            assertFalse("headers are not focusable", row(recycler, 0).isFocusable());
            assertFalse("headers are not focusable", row(recycler, 3).isFocusable());

            // The playing part and the playing collection entry are both marked.
            assertRowState(recycler, 1, false);
            assertRowState(recycler, 2, true);
            assertRowState(recycler, 4, true);
            assertRowState(recycler, 5, false);

            // Focus starts on the playing part; the entry is not a second stop.
            ShadowLooper.idleMainLooper();
            assertTrue(row(recycler, 2).isFocused());
            assertFalse(row(recycler, 4).isFocused());

            assertTrue(row(recycler, 5).performClick());
            ShadowLooper.idleMainLooper();
            assertEquals(Arrays.asList("episode:1"), picks);
            assertEquals(Arrays.asList("episode:1", "dismiss"), order);
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void combinedModeReportsThePartIndexWithoutTheHeaderRows() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = appCompat(controller.get());

            List<VideoPvModel> parts = new ArrayList<>();
            parts.add(part(11L, "第一P"));
            parts.add(part(12L, "第二P"));

            List<UgcEpisodeModel> episodes = new ArrayList<>();
            episodes.add(ugc(11L, 100L, "BV100", "上"));

            VideoModel current = video(12L, "合集视频", "简介");
            current.setAid(100L);
            current.setBvid("BV100");

            List<String> picks = new ArrayList<>();

            EpisodeChooserDialog.showWithParts(activity, parts, episodes, "合集标题", current,
                    new EpisodeChooserDialog.PickListener() {
                        @Override
                        public void onPart(int position) {
                            picks.add("part:" + position);
                        }

                        @Override
                        public void onEpisode(int position) {
                            picks.add("episode:" + position);
                        }
                    },
                    null);

            Dialog dialog = ShadowDialog.getLatestDialog();
            RecyclerView recycler = recycler(dialog);
            layout(recycler);

            assertTrue(row(recycler, 1).performClick());
            ShadowLooper.idleMainLooper();
            assertEquals(Arrays.asList("part:0"), picks);
            assertFalse(dialog.isShowing());
        }
    }

    private static Activity appCompat(Activity activity) {
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
        return activity;
    }

    private static EpisodeModel episode(long cid, String badge, String longTitle) {
        EpisodeModel episode = new EpisodeModel();
        episode.setCid(cid);
        episode.setBadge(badge);
        episode.setLong_title(longTitle);
        return episode;
    }

    private static VideoPvModel part(long cid, String name) {
        VideoPvModel part = new VideoPvModel();
        part.setCid(cid);
        part.setPart(name);
        return part;
    }

    private static UgcEpisodeModel ugc(long cid, String title) {
        UgcEpisodeModel episode = new UgcEpisodeModel();
        episode.setCid(cid);
        episode.setTitle(title);
        return episode;
    }

    private static UgcEpisodeModel ugc(long cid, long aid, String bvid, String title) {
        UgcEpisodeModel episode = ugc(cid, title);
        episode.setAid(aid);
        episode.setBvid(bvid);
        return episode;
    }

    private static VideoModel video(long cid, String title, String description) {
        VideoModel video = new VideoModel();
        video.setCid(cid);
        video.setTitle(title);
        video.setDesc(description);
        return video;
    }

    private static RecyclerView recycler(Dialog dialog) {
        RecyclerView recycler = (RecyclerView) dialog.findViewById(R.id.recyclerView);
        assertNotNull("chooser RecyclerView is missing", recycler);
        return recycler;
    }

    private static void layout(RecyclerView recycler) {
        recycler.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        recycler.layout(0, 0, 1000, 600);
    }

    private static View row(RecyclerView recycler, int position) {
        RecyclerView.ViewHolder holder = recycler.findViewHolderForAdapterPosition(position);
        assertNotNull("row " + position + " was not laid out", holder);
        return holder.itemView;
    }

    private static void assertRowState(RecyclerView recycler, int position, boolean selected) {
        View row = row(recycler, position);
        assertEquals(selected ? View.VISIBLE : View.GONE,
                row.findViewById(R.id.icon_playing).getVisibility());
        assertEquals(selected, row.isSelected());
    }

    private static String text(Dialog dialog, int id) {
        TextView text = (TextView) dialog.findViewById(id);
        assertNotNull("text view " + id + " is missing", text);
        return text.getText().toString();
    }

    private static String text(View root, int id) {
        TextView text = (TextView) root.findViewById(id);
        assertNotNull("text view " + id + " is missing", text);
        return text.getText().toString();
    }
}
