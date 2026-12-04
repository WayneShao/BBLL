package com.xx.blbl.playback;

import android.app.Activity;
import android.app.Application;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import com.google.gson.Gson;
import com.xx.blbl.R;
import com.xx.blbl.network.response.CommentItemModel;
import com.xx.blbl.network.response.VideoCommentsResponse;
import com.xx.blbl.ui.dialog.CommentsSidebarDialog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Offline coverage for the B1 WBI signer, timestamp parser, DTO and sidebar. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class B1CommentsAndWbiTest {

    private static final String WBI_IMG_KEY = "7cd084941338484aae1ad9425b84077c";
    private static final String WBI_SUB_KEY = "4932caff0ff746eab6f01bf08b70ac45";
    private static final String WBI_MIXIN = "ea1db124af3c7062474693fa704f4ff8";

    // ------------------------------------------------------------------ WBI

    @Test
    public void wbiMixinKeyUsesCanonicalOrderAndRejectsShortKeys() {
        assertEquals(WBI_MIXIN, WbiCanonicalSigner.mixinKey(
                "https://i0.hdslb.com/bfs/wbi/" + WBI_IMG_KEY + ".png?x=1",
                "https://i0.hdslb.com/bfs/wbi/" + WBI_SUB_KEY + ".png"));
        assertEquals(WBI_MIXIN, WbiCanonicalSigner.mixinKey(WBI_IMG_KEY, WBI_SUB_KEY));
        assertEquals("", WbiCanonicalSigner.mixinKey(null, WBI_SUB_KEY));
        assertEquals("", WbiCanonicalSigner.mixinKey(WBI_IMG_KEY, null));
        assertEquals("", WbiCanonicalSigner.mixinKey("short", WBI_SUB_KEY));
    }

    @Test
    public void wbiCanonicalQuerySortsKeysAndEncodesJsonPagination() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("mode", "3");
        params.put("oid", "12345");
        params.put("pagination_str", "{\"offset\":\"abc\"}");
        params.put("type", "1");
        params.put("plat", "1");
        params.put("web_location", "1315875");
        params.put("next", "0");
        assertEquals("mode=3&next=0&oid=12345"
                        + "&pagination_str=%7B%22offset%22%3A%22abc%22%7D"
                        + "&plat=1&type=1&web_location=1315875",
                WbiCanonicalSigner.canonicalQuery(params));
        assertTrue(WbiCanonicalSigner.canonicalQuery(null).isEmpty());
        assertTrue(WbiCanonicalSigner.canonicalQuery(
                Collections.<String, String>emptyMap()).isEmpty());
    }

    @Test
    public void wbiEncodeFiltersBangQuoteParenStarAndKeepsRfc3986() {
        assertEquals("abcdef", WbiCanonicalSigner.encodeValue("a!b'c(d)e*f"));
        assertEquals("a%20b", WbiCanonicalSigner.encodeValue("a b"));
        assertEquals("%E4%BD%A0%E5%A5%BD", WbiCanonicalSigner.encodeValue("你好"));
        assertEquals("a-b_c.d~e", WbiCanonicalSigner.encodeValue("a-b_c.d~e"));
        assertEquals("%2F%3F%26%3D", WbiCanonicalSigner.encodeValue("/?&="));
        assertEquals("", WbiCanonicalSigner.encodeValue(null));
    }

    @Test
    public void wbiSignAddsRidWithoutMutatingCallerValues() {
        Map<String, String> input = new LinkedHashMap<>();
        input.put("oid", "42");
        input.put("pagination_str", "{\"offset\":\"x\"}");
        Map<String, String> copy = new LinkedHashMap<>(input);

        Map<String, String> signed = WbiCanonicalSigner.sign(
                input, WBI_IMG_KEY, WBI_SUB_KEY, 1700000000L);
        assertEquals(copy, input);
        assertEquals("42", signed.get("oid"));
        assertEquals("{\"offset\":\"x\"}", signed.get("pagination_str"));
        assertEquals("1700000000", signed.get("wts"));
        assertEquals("966cac5ccb1f8636102e522d09f8d5a9", signed.get("w_rid"));

        Map<String, String> unsigned = WbiCanonicalSigner.sign(input, null, null, 5L);
        assertFalse(unsigned.containsKey("w_rid"));
        assertEquals("5", unsigned.get("wts"));
        assertEquals(copy, input);

        Map<String, String> empty = WbiCanonicalSigner.sign(
                null, WBI_IMG_KEY, WBI_SUB_KEY, 1700000000L);
        assertEquals("1700000000", empty.get("wts"));
        assertNotNull(empty.get("w_rid"));
        assertEquals(32, empty.get("w_rid").length());
    }

    // ------------------------------------------------------------ timestamps

    @Test
    public void timestampParserAcceptsMinuteAndHourForms() {
        assertEquals(83000L, CommentTimestampParser.parse("1:23").get(0).getTimeMs());
        assertEquals(30000L, CommentTimestampParser.parse("0:30").get(0).getTimeMs());
        assertEquals("1:23", CommentTimestampParser.parse("看 1:23").get(0).getRawText());
        assertEquals(2, CommentTimestampParser.parse("看 1:23").get(0).getStart());
        assertEquals(3723000L, CommentTimestampParser.parse("01:02:03").get(0).getTimeMs());
        assertEquals(3600000L, CommentTimestampParser.parse("1:00:00").get(0).getTimeMs());
        assertEquals(5999000L, CommentTimestampParser.parse("99:59").get(0).getTimeMs());
    }

    @Test
    public void timestampParserAcceptsFullWidthAndMixedColons() {
        assertEquals(83000L, CommentTimestampParser.parse("1：23").get(0).getTimeMs());
        assertEquals(3723000L, CommentTimestampParser.parse("01：02：03").get(0).getTimeMs());
        assertEquals(3723000L, CommentTimestampParser.parse("1:02：03").get(0).getTimeMs());
        assertEquals(83000L, CommentTimestampParser.parse("1：23").get(0).getTimeMs());
    }

    @Test
    public void timestampParserRejectsMalformedChainsAndUrls() {
        assertTrue(CommentTimestampParser.parse("12:99").isEmpty());
        assertTrue(CommentTimestampParser.parse("1:60").isEmpty());
        assertTrue(CommentTimestampParser.parse("1:2:3").isEmpty());
        assertTrue(CommentTimestampParser.parse("12:3").isEmpty());
        assertTrue(CommentTimestampParser.parse("https://example.com/1:23").isEmpty());
        assertTrue(CommentTimestampParser.parse("http://example.com/a/01:02:03").isEmpty());
        assertTrue(CommentTimestampParser.parse(null).isEmpty());
        assertTrue(CommentTimestampParser.parse("").isEmpty());

        List<CommentTimestampParser.TimestampMatch> mixed = CommentTimestampParser.parse(
                "看 https://b23.tv/1:23 还有 00:45");
        assertEquals(1, mixed.size());
        assertEquals(45000L, mixed.get(0).getTimeMs());
    }

    @Test
    public void timestampParserFiltersDurationAndDeduplicates() {
        assertEquals(1, CommentTimestampParser.parse("0:30 和 1:30", 60000L).size());
        assertEquals(30000L, CommentTimestampParser.parse("0:30 和 1:30", 60000L)
                .get(0).getTimeMs());
        assertEquals(2, CommentTimestampParser.parse("0:30 和 1:30", 0L).size());
        assertEquals(1, CommentTimestampParser.parse("0:30 再看 0:30").size());
    }

    // ------------------------------------------------------------------ DTO

    @Test
    public void commentsResponseParsesMainPageCursorAndPinnedReplies() {
        String json = "{\"code\":0,\"message\":\"0\",\"ttl\":1,\"data\":{"
                + "\"cursor\":{\"is_end\":false,\"all_count\":42,"
                + "\"pagination_reply\":{\"next_offset\":\"tok-2\"}},"
                + "\"top_replies\":[{\"rpid\":10,\"rpid_str\":\"10\",\"like\":7,"
                + "\"member\":{\"uname\":\"置顶\"},\"content\":{\"message\":\"顶部 1:23\"}}],"
                + "\"replies\":["
                + "{\"rpid\":11,\"rpid_str\":\"11\",\"like\":3,\"rcount\":1,\"ctime\":100,"
                + "\"member\":{\"uname\":\"甲\"},\"content\":{\"message\":\"你好 00:45\"},"
                + "\"replies\":[{\"rpid\":111,\"member\":{\"uname\":\"乙\"},"
                + "\"content\":{\"message\":\"回复内容\"}}]},"
                + "{\"rpid\":10,\"rpid_str\":\"10\",\"like\":7,"
                + "\"member\":{\"uname\":\"重复\"},\"content\":{\"message\":\"重复\"}}]}}";
        VideoCommentsResponse response = new Gson().fromJson(json, VideoCommentsResponse.class);

        assertEquals(0, response.getCode());
        assertEquals(2, response.getReplies().size());
        assertEquals(1, response.getTopReplies().size());
        assertFalse(response.isEnd());
        assertEquals("tok-2", response.nextOffset());
        assertEquals(42, response.allCount());
        assertEquals(2, response.collectPinnedAndReplies().size());
        assertEquals("置顶", response.collectPinnedAndReplies().get(0).effectiveAuthor());
        CommentItemModel second = response.getReplies().get(0);
        assertEquals("11", second.effectiveRpid());
        assertEquals("甲", second.effectiveAuthor());
        assertEquals("你好 00:45", second.effectiveMessage());
        assertEquals(1, second.effectiveReplyCount());
        assertEquals(1, second.getReplies().size());
        assertEquals("乙", second.getReplies().get(0).effectiveAuthor());
    }

    @Test
    public void commentsResponseParsesReplyPageAndStaysNullSafe() {
        String json = "{\"code\":0,\"data\":{\"page\":{\"num\":1,\"size\":20,\"count\":21},"
                + "\"root\":{\"rpid\":7,\"member\":{\"uname\":\"楼主\"},"
                + "\"content\":{\"message\":\"根\"}},"
                + "\"replies\":[{\"rpid\":8,\"member\":{\"uname\":\"层主\"},"
                + "\"content\":{\"message\":\"子评论\"}}]}}";
        VideoCommentsResponse response = new Gson().fromJson(json, VideoCommentsResponse.class);

        assertEquals(21, response.allCount());
        assertEquals(1, response.getPage().getNum());
        assertEquals(20, response.getPage().getSize());
        assertEquals("楼主", response.getRoot().effectiveAuthor());
        assertEquals(1, response.getReplies().size());
        assertNull(response.nextOffset());
        assertFalse(response.isEnd());

        VideoCommentsResponse empty = new Gson().fromJson("{}", VideoCommentsResponse.class);
        assertTrue(empty.getReplies().isEmpty());
        assertTrue(empty.getTopReplies().isEmpty());
        assertTrue(empty.collectPinnedAndReplies().isEmpty());
        assertEquals(0, empty.allCount());
        assertNull(empty.nextOffset());
        assertFalse(empty.isEnd());
        assertNull(empty.getData());
    }

    // -------------------------------------------------------------- sidebar

    @Test
    public void sidebarRendersHotCommentsAndJumpsFromTimestamp() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            AtomicLong jumped = new AtomicLong(-1L);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, null, 3, true, null, Arrays.asList(
                    comment(1, "alice", "开头 1:23 高能", 9, 0),
                    comment(2, "bob", "结尾 00:45", 2, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, jumped::set);
            View root = dialog.findViewById(android.R.id.content);
            assertNotNull(root);

            TextView hot = root.findViewWithTag(CommentsSidebarDialog.TAG_SORT_HOT);
            TextView latest = root.findViewWithTag(CommentsSidebarDialog.TAG_SORT_LATEST);
            TextView close = root.findViewWithTag(CommentsSidebarDialog.TAG_CLOSE);
            assertNotNull(hot);
            assertNotNull(latest);
            assertNotNull(close);
            assertTrue(hot.isFocusable());
            assertTrue(latest.isFocusable());
            assertTrue(close.isFocusable());
            assertTrue(hot.isSelected());
            assertFalse(latest.isSelected());

            TextView count = root.findViewWithTag(CommentsSidebarDialog.TAG_COUNT);
            assertNotNull(count);
            assertEquals(activity.getString(R.string.comments_sidebar_count, 3),
                    count.getText().toString());
            assertTrue(hasText(root, "开头 1:23 高能"));

            TextView stamp = root.findViewWithTag(CommentsSidebarDialog.TAG_TIMESTAMP_PREFIX + 0);
            assertNotNull(stamp);
            assertEquals("01:23", stamp.getText().toString());
            assertTrue(stamp.isFocusable());
            assertTrue(stamp.isClickable());
            assertNotNull(stamp.getContentDescription());
            assertTrue(stamp.performClick());
            assertEquals(83000L, jumped.get());
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void sidebarSwitchesSortAndReloadsFromFirstPage() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, null, 2, true, null,
                    Collections.singletonList(comment(1, "alice", "热门评论", 5, 0)));
            source.latest = mainPage(0, null, 1, true, null,
                    Collections.singletonList(comment(3, "carol", "最新评论", 1, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            assertTrue(hasText(root, "热门评论"));

            TextView hot = root.findViewWithTag(CommentsSidebarDialog.TAG_SORT_HOT);
            TextView latest = root.findViewWithTag(CommentsSidebarDialog.TAG_SORT_LATEST);
            assertTrue(latest.performClick());

            assertEquals(CommentsSidebarDialog.Sort.LATEST,
                    source.sorts.get(source.sorts.size() - 1));
            assertNull(source.cursors.get(source.cursors.size() - 1));
            assertTrue(latest.isSelected());
            assertFalse(hot.isSelected());
            assertTrue(hasText(root, "最新评论"));
            assertFalse(hasText(root, "热门评论"));
            dialog.dismiss();
        }
    }

    @Test
    public void sidebarLoadsNextPageWithCursorAndStopsAtEnd() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, "tok-next", 5, false, null,
                    Collections.singletonList(comment(1, "alice", "第一页", 5, 0)));
            source.hotSecond = mainPage(0, null, 5, true, null,
                    Collections.singletonList(comment(2, "bob", "第二页", 2, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView more = root.findViewWithTag(CommentsSidebarDialog.TAG_LOAD_MORE);
            assertNotNull(more);
            assertEquals(View.VISIBLE, more.getVisibility());
            assertEquals(activity.getString(R.string.comments_sidebar_load_more),
                    more.getText().toString());
            assertTrue(more.isFocusable());

            assertTrue(more.performClick());
            assertEquals("tok-next", source.cursors.get(source.cursors.size() - 1));
            assertTrue(hasText(root, "第一页"));
            assertTrue(hasText(root, "第二页"));
            assertEquals(activity.getString(R.string.comments_sidebar_no_more),
                    more.getText().toString());
            assertFalse(more.isFocusable());
            dialog.dismiss();
        }
    }

    @Test
    public void sidebarExpandsNestedRepliesAndOffersMore() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            CommentItemModel rootComment = comment(10, "alice", "主楼没有时间", 4, 2);
            List<CommentItemModel> preview = new ArrayList<>();
            preview.add(comment(101, "bob", "楼中楼 2:00", 0, 0));
            rootComment.setReplies(preview);
            source.hotFirst = mainPage(0, null, 4, true, null,
                    Collections.singletonList(rootComment));
            source.replyPage = replyPage(1, 1, 2, Arrays.asList(
                    comment(101, "bob", "楼中楼 2:00", 0, 0),
                    comment(102, "carol", "第二条回复", 0, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);

            TextView toggle = root.findViewWithTag(
                    CommentsSidebarDialog.TAG_REPLY_TOGGLE_PREFIX + 0);
            assertNotNull(toggle);
            assertTrue(toggle.isFocusable());
            assertTrue(toggle.performClick());

            assertEquals(1, source.replyPages.get(0).intValue());
            assertTrue(hasText(root, "第二条回复"));
            View moreReplies = root.findViewWithTag(
                    CommentsSidebarDialog.TAG_MORE_REPLIES_PREFIX + 0);
            assertNotNull(moreReplies);
            assertTrue(moreReplies.isFocusable());
            assertTrue(moreReplies.performClick());
            assertEquals(2, source.replyPages.get(1).intValue());
            dialog.dismiss();
        }
    }

    @Test
    public void sidebarShowsErrorAndRetries() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.failLoad = true;

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView status = root.findViewWithTag(CommentsSidebarDialog.TAG_STATUS);
            TextView retry = root.findViewWithTag(CommentsSidebarDialog.TAG_RETRY);
            assertNotNull(status);
            assertNotNull(retry);
            assertEquals(activity.getString(R.string.comments_sidebar_error),
                    status.getText().toString());
            assertEquals(View.VISIBLE, retry.getVisibility());
            assertTrue(retry.isFocusable());

            source.failLoad = false;
            source.hotFirst = mainPage(0, null, 1, true, null,
                    Collections.singletonList(comment(9, "dave", "恢复成功", 1, 0)));
            assertTrue(retry.performClick());
            assertTrue(hasText(root, "恢复成功"));
            assertEquals(View.GONE, status.getVisibility());
            assertEquals(View.GONE, retry.getVisibility());
            dialog.dismiss();
        }
    }

    @Test
    public void sidebarShowsEmptyState() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, null, 0, true, null,
                    Collections.<CommentItemModel>emptyList());

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView status = root.findViewWithTag(CommentsSidebarDialog.TAG_STATUS);
            assertEquals(activity.getString(R.string.comments_sidebar_empty),
                    status.getText().toString());
            TextView count = root.findViewWithTag(CommentsSidebarDialog.TAG_COUNT);
            assertEquals(View.GONE, count.getVisibility());
            TextView more = root.findViewWithTag(CommentsSidebarDialog.TAG_LOAD_MORE);
            assertEquals(View.GONE, more.getVisibility());
            dialog.dismiss();
        }
    }

    @Test
    public void sidebarPanelTracksLogicalWidthAndRightEdge() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, null, 1, true, null,
                    Collections.singletonList(comment(1, "alice", "评论", 1, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content)
                    .findViewWithTag(CommentsSidebarDialog.TAG_ROOT);
            assertNotNull(root);
            View panel = root.findViewWithTag(CommentsSidebarDialog.TAG_PANEL);
            assertNotNull(panel);

            layout(root, 1920, 1080);
            assertEquals(1920, panel.getRight());
            assertEquals(1080, panel.getHeight());
            assertPanelRatio(panel.getWidth(), 1920);

            // One RayNeo eye: the panel follows the logical root, not the display.
            layout(root, 800, 600);
            assertEquals(800, panel.getRight());
            assertEquals(600, panel.getHeight());
            assertPanelRatio(panel.getWidth(), 800);
            dialog.dismiss();
        }
    }

    @Test
    public void backCollapsesReplyThreadBeforeClosingDialog() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, null, 1, true, null,
                    Collections.singletonList(comment(10, "alice", "主楼", 4, 2)));
            source.replyPage = replyPage(1, 1, 0, Collections.<CommentItemModel>emptyList());

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView toggle = root.findViewWithTag(
                    CommentsSidebarDialog.TAG_REPLY_TOGGLE_PREFIX + 0);
            assertNotNull(toggle);
            assertTrue(toggle.performClick());
            assertTrue(toggle.isSelected());

            dialog.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK));
            dialog.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK));
            assertTrue("first Back only collapses the thread", dialog.isShowing());
            assertFalse(toggle.isSelected());
            dialog.dismiss();
        }
    }

    @Test
    public void loadMoreStopsWhenPageRepeatsKnownComments() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, "tok-2", 5, false, null,
                    Collections.singletonList(comment(1, "alice", "第一页", 5, 0)));
            source.hotSecond = mainPage(0, "tok-3", 5, false, null,
                    Collections.singletonList(comment(1, "alice", "重复", 5, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView more = root.findViewWithTag(CommentsSidebarDialog.TAG_LOAD_MORE);
            assertTrue(more.performClick());
            assertEquals("tok-2", source.cursors.get(source.cursors.size() - 1));
            assertEquals(activity.getString(R.string.comments_sidebar_no_more),
                    more.getText().toString());
            assertFalse(more.isFocusable());

            int calls = source.cursors.size();
            more.performClick();
            assertEquals(calls, source.cursors.size());
            dialog.dismiss();
        }
    }

    @Test
    public void mainListStopsAtEndEvenWhenCursorCarriesOffset() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            // end=true while a next_offset is still present: the end flag wins.
            source.hotFirst = mainPage(0, "tok-should-be-ignored", 5, true, null,
                    Collections.singletonList(comment(1, "alice", "最后一页", 5, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView more = root.findViewWithTag(CommentsSidebarDialog.TAG_LOAD_MORE);
            assertNotNull(more);
            assertEquals(activity.getString(R.string.comments_sidebar_no_more),
                    more.getText().toString());
            assertFalse(more.isFocusable());
            int calls = source.cursors.size();
            more.performClick();
            assertEquals("cursor.isEnd() must stop paging", calls, source.cursors.size());
            dialog.dismiss();
        }
    }

    @Test
    public void nestedReplyPagesAppendAndDeduplicateByRpid() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            CommentItemModel rootComment = comment(10, "alice", "主楼", 4, 3);
            List<CommentItemModel> preview = new ArrayList<>();
            preview.add(comment(101, "bob", "预览回复", 0, 0));
            rootComment.setReplies(preview);
            source.hotFirst = mainPage(0, null, 4, true, null,
                    Collections.singletonList(rootComment));
            source.replyPage = replyPage(1, 2, 3, Arrays.asList(
                    comment(101, "bob", "预览回复", 0, 0),
                    comment(102, "carol", "第二条回复", 0, 0)));
            source.replyPageTwo = replyPage(2, 2, 3, Arrays.asList(
                    comment(102, "carol", "第二条回复", 0, 0),
                    comment(103, "dave", "第三条回复", 0, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView toggle = root.findViewWithTag(
                    CommentsSidebarDialog.TAG_REPLY_TOGGLE_PREFIX + 0);
            assertTrue(toggle.performClick());
            assertEquals(1, source.replyPages.get(0).intValue());
            assertEquals(1, countText(root, "预览回复"));
            assertTrue(hasText(root, "第二条回复"));

            View more = root.findViewWithTag(CommentsSidebarDialog.TAG_MORE_REPLIES_PREFIX + 0);
            assertNotNull(more);
            assertTrue(more.performClick());
            assertEquals(2, source.replyPages.get(1).intValue());
            // Page 2 appended: old replies stay, the repeated rpid is not duplicated.
            assertEquals(1, countText(root, "预览回复"));
            assertEquals(1, countText(root, "第二条回复"));
            assertTrue(hasText(root, "第三条回复"));
            dialog.dismiss();
        }
    }

    @Test
    public void reloadClearsExpandedReplyGroupsSoBackDismissesDialog() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FakeSource source = new FakeSource();
            source.hotFirst = mainPage(0, null, 2, true, null,
                    Collections.singletonList(comment(10, "alice", "主楼", 4, 1)));
            source.latest = mainPage(0, null, 1, true, null,
                    Collections.singletonList(comment(11, "bob", "最新", 1, 0)));
            source.replyPage = replyPage(1, 1, 1,
                    Collections.singletonList(comment(101, "carol", "回复", 0, 0)));

            AppCompatDialog dialog = CommentsSidebarDialog.show(activity, source, null);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            View root = dialog.findViewById(android.R.id.content);
            TextView toggle = root.findViewWithTag(
                    CommentsSidebarDialog.TAG_REPLY_TOGGLE_PREFIX + 0);
            assertTrue(toggle.performClick());
            assertTrue(toggle.isSelected());

            TextView latest = root.findViewWithTag(CommentsSidebarDialog.TAG_SORT_LATEST);
            assertTrue(latest.performClick());
            assertTrue(hasText(root, "最新"));

            // The rebuilt list must not keep the old (detached) group in the
            // back-collapse stack; Back now belongs to the dialog.
            assertTrue(dialog.dispatchKeyEvent(
                    new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)));
            assertTrue(dialog.dispatchKeyEvent(
                    new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)));
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertFalse(dialog.isShowing());
        }
    }

    // --------------------------------------------------------------- helpers

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private static void assertPanelRatio(int panelWidth, int rootWidth) {
        assertTrue("panel too narrow: " + panelWidth + "/" + rootWidth,
                panelWidth >= Math.round(rootWidth * 0.46f));
        assertTrue("panel too wide: " + panelWidth + "/" + rootWidth,
                panelWidth <= Math.round(rootWidth * 0.52f));
    }

    private static CommentItemModel comment(long rpid, String author, String message,
            int like, int replyCount) {
        CommentItemModel item = new CommentItemModel();
        item.setRpid(rpid);
        item.setRpidStr(Long.toString(rpid));
        item.setLike(like);
        item.setRcount(replyCount);
        item.setCtime(1000L + rpid);
        CommentItemModel.Member member = new CommentItemModel.Member();
        member.setUname(author);
        item.setMember(member);
        CommentItemModel.Content content = new CommentItemModel.Content();
        content.setMessage(message);
        item.setContent(content);
        return item;
    }

    private static VideoCommentsResponse mainPage(int code, String nextOffset, int allCount,
            boolean end, List<CommentItemModel> pinned, List<CommentItemModel> replies) {
        VideoCommentsResponse response = new VideoCommentsResponse();
        response.setCode(code);
        VideoCommentsResponse.CommentData data = new VideoCommentsResponse.CommentData();
        data.setTopReplies(pinned);
        data.setReplies(replies);
        VideoCommentsResponse.Cursor cursor = new VideoCommentsResponse.Cursor();
        cursor.setEnd(end);
        cursor.setAllCount(allCount);
        if (nextOffset != null) {
            VideoCommentsResponse.PaginationReply pagination =
                    new VideoCommentsResponse.PaginationReply();
            pagination.setNextOffset(nextOffset);
            cursor.setPaginationReply(pagination);
        }
        data.setCursor(cursor);
        response.setData(data);
        return response;
    }

    private static VideoCommentsResponse replyPage(int num, int size, int count,
            List<CommentItemModel> replies) {
        VideoCommentsResponse response = new VideoCommentsResponse();
        response.setCode(0);
        VideoCommentsResponse.CommentData data = new VideoCommentsResponse.CommentData();
        VideoCommentsResponse.Page page = new VideoCommentsResponse.Page();
        page.setNum(num);
        page.setSize(size);
        page.setCount(count);
        data.setPage(page);
        data.setReplies(replies);
        response.setData(data);
        return response;
    }

    private static boolean hasText(View view, String expected) {
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null && text.toString().contains(expected)) {
                return true;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasText(group.getChildAt(i), expected)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int countText(View view, String expected) {
        int count = 0;
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null && text.toString().contains(expected)) {
                count++;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                count += countText(group.getChildAt(i), expected);
            }
        }
        return count;
    }

    private static final class FakeSource implements CommentsSidebarDialog.CommentSource {
        VideoCommentsResponse hotFirst;
        VideoCommentsResponse hotSecond;
        VideoCommentsResponse latest;
        VideoCommentsResponse replyPage;
        VideoCommentsResponse replyPageTwo;
        boolean failLoad;
        final List<CommentsSidebarDialog.Sort> sorts = new ArrayList<>();
        final List<String> cursors = new ArrayList<>();
        final List<Integer> replyPages = new ArrayList<>();

        @Override
        public void load(CommentsSidebarDialog.Sort sort, String cursor,
                CommentsSidebarDialog.PageCallback callback) {
            sorts.add(sort);
            cursors.add(cursor);
            if (failLoad) {
                callback.onError();
                return;
            }
            if (sort == CommentsSidebarDialog.Sort.LATEST) {
                callback.onPage(latest);
            } else {
                callback.onPage(cursor == null ? hotFirst : hotSecond);
            }
        }

        @Override
        public void loadReplies(String rootRpid, int page,
                CommentsSidebarDialog.ReplyCallback callback) {
            replyPages.add(page);
            callback.onReplies(page <= 1 || replyPageTwo == null ? replyPage : replyPageTwo);
        }
    }
}
