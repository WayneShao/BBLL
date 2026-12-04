package com.xx.blbl.playback;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import com.google.gson.Gson;
import com.xx.blbl.R;
import com.xx.blbl.network.response.AiConclusionResponse;
import com.xx.blbl.network.response.ViewPointModel;
import com.xx.blbl.playback.pbp.PbpCurve;
import com.xx.blbl.player.pbp.PbpClient;
import com.xx.blbl.ui.dialog.ChaptersAndAiSummaryDialog;
import com.xx.blbl.ui.view.exoplayer.HighEnergyOverlayView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Offline coverage for the B2 PBP curve, PBP client, AI DTO, overlay and dialog. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class B2PbpAndAiTest {

    // ---------------------------------------------------------------- curve

    @Test
    public void pbpCurveNormalisesToUnitRange() {
        PbpCurve curve = PbpCurve.fromEvents(
                new double[]{0.0, 1.0, 2.0, 3.0, 4.0, 5.0}, 1.0, 6000L, 120);
        assertNotNull(curve);
        assertEquals(6, curve.size());
        assertEquals(6000L, curve.getDurationMs());
        assertEquals(1.0, curve.getStepSec(), 1e-9);
        float[] values = curve.getValues();
        assertEquals(0f, values[0], 1e-6f);
        assertEquals(1f, values[values.length - 1], 1e-6f);
        for (float value : values) {
            assertTrue("out of unit range: " + value, value >= 0f && value <= 1f);
        }
    }

    @Test
    public void pbpCurveDownsamplesWithinBudget() {
        double[] raw = new double[600];
        for (int i = 0; i < raw.length; i++) {
            raw[i] = i % 7;
        }
        PbpCurve curve = PbpCurve.fromEvents(raw, 0.1, 60000L, 120);
        assertNotNull(curve);
        assertTrue(curve.size() <= 120);
        assertEquals(120, curve.size());
        float[] values = curve.getValues();
        float max = 0f;
        for (float value : values) {
            assertTrue(value >= 0f && value <= 1f);
            max = Math.max(max, value);
        }
        // Bucket averaging keeps the shape and still carries a visible peak.
        assertTrue("peak should survive averaging: " + max, max > 0.5f);
    }

    @Test
    public void pbpCurveRejectsUnusablePayloads() {
        assertNull(PbpCurve.fromEvents(null, 1.0, 6000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{1.0}, 1.0, 1000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{0.0, 1.0}, 0.0, 1000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{0.0, 1.0}, -1.0, 1000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{0.0, Double.NaN}, 1.0, 2000L, 120));
        assertNull(PbpCurve.fromEvents(
                new double[]{0.0, Double.POSITIVE_INFINITY}, 1.0, 2000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{0.0, 0.0, 0.0}, 1.0, 3000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{2.0, 2.0, 2.0}, 1.0, 3000L, 120));
        assertNull(PbpCurve.fromEvents(new double[]{0.0, 1.0}, 1.0, 2000L, 0));
    }

    @Test
    public void pbpCurveRejectsAnotherPartDuration() {
        double[] tenSeconds = new double[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
        // 10 samples x 1 s = 10 s for a 10 min part: a multi-P mismatch.
        assertNull(PbpCurve.fromEvents(tenSeconds, 1.0, 600000L, 120));
        // Unknown duration cannot be checked and is accepted.
        assertNotNull(PbpCurve.fromEvents(tenSeconds, 1.0, 0L, 120));
        // Exactly 2 s of tolerance (max(step * 2000, 2000)) is allowed.
        assertNotNull(PbpCurve.fromEvents(tenSeconds, 1.0, 12000L, 120));
        assertNull(PbpCurve.fromEvents(tenSeconds, 1.0, 12002L, 120));
    }

    @Test
    public void chaptersAreFilteredByRangeTitleAndDuration() {
        List<PbpCurve.Chapter> chapters = Arrays.asList(
                new PbpCurve.Chapter(0L, 1000L, "开场"),
                new PbpCurve.Chapter(1000L, 1000L, "零长度"),
                new PbpCurve.Chapter(-1L, 100L, "负数"),
                new PbpCurve.Chapter(200L, 300L, "   "),
                new PbpCurve.Chapter(5000L, 6000L, "超出时长"),
                null);
        List<PbpCurve.Chapter> kept = PbpCurve.filterChapters(chapters, 4000L);
        assertEquals(1, kept.size());
        assertEquals("开场", kept.get(0).getTitle());

        // Unknown duration does not enforce the upper bound, so the late chapter stays.
        assertEquals(2, PbpCurve.filterChapters(chapters, 0L).size());
        assertTrue(PbpCurve.filterChapters(null, 4000L).isEmpty());
        assertTrue(PbpCurve.filterChapters(Collections.<PbpCurve.Chapter>emptyList(), 4000L)
                .isEmpty());
    }

    @Test
    public void viewPointsBecomeFilteredChapters() {
        ViewPointModel first = new ViewPointModel();
        first.setType(1);
        first.setFrom(0L);
        first.setTo(2000L);
        first.setContent("第一章");
        ViewPointModel blank = new ViewPointModel();
        blank.setFrom(2000L);
        blank.setTo(3000L);
        blank.setContent("");
        List<PbpCurve.Chapter> chapters = ChaptersAndAiSummaryDialog.toChapters(
                Arrays.asList(first, blank, null), 5000L);
        assertEquals(1, chapters.size());
        assertEquals(0L, chapters.get(0).getFromMs());
        assertEquals("第一章", chapters.get(0).getTitle());
    }

    @Test
    public void viewPointSecondsConvertToMillisecondsAndDisplay() {
        ViewPointModel point = new ViewPointModel();
        point.setType(1);
        point.setFrom(120L);
        point.setTo(245L);
        point.setContent("第二章");

        List<PbpCurve.Chapter> chapters = ChaptersAndAiSummaryDialog.toChapters(
                Collections.singletonList(point), 600_000L);
        assertEquals(1, chapters.size());
        // The endpoint reports seconds: 120s..245s becomes 120_000ms..245_000ms.
        assertEquals(120_000L, chapters.get(0).getFromMs());
        assertEquals(245_000L, chapters.get(0).getToMs());
        assertEquals("第二章", chapters.get(0).getTitle());

        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            AppCompatDialog dialog = ChaptersAndAiSummaryDialog.show(activity, "章节",
                    chapters, null, null);
            View root = dialog.findViewById(android.R.id.content);
            TextView item = root.findViewWithTag(
                    ChaptersAndAiSummaryDialog.TAG_CHAPTER_PREFIX + 0);
            assertNotNull(item);
            assertTrue("display should use the converted milliseconds: " + item.getText(),
                    item.getText().toString().startsWith("02:00"));
            dialog.dismiss();
        }
    }

    // --------------------------------------------------------------- client

    @Test
    public void pbpClientSelectsNamedPbpModuleOnly() {
        String json = "{\"modules\":["
                + "{\"name\":\"dash\",\"params\":{\"data\":{\"events\":{\"default\":\"x\"},"
                + "\"step_sec\":1}}},"
                + "{\"name\":\"pbp\",\"params\":{\"data\":{"
                + "\"events\":{\"default\":[0,1,2,3]},\"step_sec\":1}}}]}";
        PbpCurve curve = PbpClient.parseJson(json, 4000L, 120);
        assertNotNull(curve);
        assertEquals(4, curve.size());
        assertEquals(1f, curve.getValues()[3], 1e-6f);

        assertNull(PbpClient.parseJson("{\"modules\":[]}", 4000L, 120));
        assertNull(PbpClient.parseJson("{\"modules\":[{\"name\":\"dash\"}]}", 4000L, 120));
        assertNull(PbpClient.parseJson("not json", 4000L, 120));
        assertNull(PbpClient.parseJson(null, 4000L, 120));
        assertNull(PbpClient.parseJson("{}", 4000L, 120));
    }

    @Test
    public void pbpClientAcceptsNestedModulesAndFractionalStep() {
        String json = "{\"code\":0,\"data\":{\"modules\":[{\"name\":\"pbp\",\"params\":"
                + "{\"data\":{\"events\":{\"default\":[0,0.25,0.5,0.75,1,0.5]},"
                + "\"step_sec\":0.5}}}]}}";
        PbpCurve curve = PbpClient.parseJson(json, 3000L, 120);
        assertNotNull(curve);
        assertEquals(6, curve.size());
        assertEquals(0.5, curve.getStepSec(), 1e-9);
    }

    @Test
    public void pbpClientUsesFixedHttpsUrl() {
        String url = PbpClient.buildUrl(123L, 456L, "BV1xx411c7mD");
        assertNotNull(url);
        assertTrue(url.startsWith("https://bvc.bilivideo.com/pbp/data?"));
        assertTrue(url.contains("aid=123"));
        assertTrue(url.contains("cid=456"));
        assertTrue(url.contains("bvid=BV1xx411c7mD"));
        assertTrue(url.contains("r=loader"));
        assertNull(PbpClient.buildUrl(1L, 0L, "BV1xx411c7mD"));
        assertNull(PbpClient.buildUrl(1L, 2L, " "));
    }

    // ------------------------------------------------------------- AI DTO

    @Test
    public void aiConclusionParsesSummaryAndOutline() {
        String json = "{\"code\":0,\"model_result\":{\"summary\":\"一段总结\","
                + "\"outline\":[{\"title\":\"开头\",\"part_outline\":["
                + "{\"timestamp\":12,\"content\":\"开场内容\"},"
                + "{\"timestamp\":65.5,\"content\":\"下一点\"}]}]}}";
        AiConclusionResponse response = new Gson().fromJson(json, AiConclusionResponse.class);
        assertEquals(0, response.getCode());
        assertTrue(response.isSuccessful());
        assertEquals("一段总结", response.getSummary());
        assertEquals(1, response.getOutline().size());
        AiConclusionResponse.Outline outline = response.getOutline().get(0);
        assertEquals("开头", outline.getTitle());
        assertEquals(2, outline.getPartOutline().size());
        assertEquals(12000L, outline.getPartOutline().get(0).getTimestampMs());
        assertEquals(65500L, outline.getPartOutline().get(1).getTimestampMs());
        assertTrue(response.hasContent());
    }

    @Test
    public void aiConclusionIsNullSafe() {
        AiConclusionResponse empty = new Gson().fromJson("{\"code\":5}",
                AiConclusionResponse.class);
        assertEquals("", empty.getSummary());
        assertTrue(empty.getOutline().isEmpty());
        assertFalse(empty.hasContent());
        assertFalse(empty.isProcessing());
        assertEquals("", empty.getModelResult().getSummary());

        AiConclusionResponse processing = new Gson().fromJson("{\"code\":1}",
                AiConclusionResponse.class);
        assertTrue(processing.isProcessing());

        AiConclusionResponse nullResult = new Gson().fromJson(
                "{\"code\":0,\"model_result\":null}", AiConclusionResponse.class);
        assertTrue(nullResult.getOutline().isEmpty());
        assertFalse(nullResult.hasContent());
    }

    // ------------------------------------------------------------- overlay

    @Test
    public void highEnergyOverlayIsInertAndDrawsSafely() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            HighEnergyOverlayView overlay = new HighEnergyOverlayView(activity);

            assertFalse(overlay.isFocusable());
            assertFalse(overlay.isFocusableInTouchMode());
            assertFalse(overlay.isClickable());
            assertFalse(overlay.isLongClickable());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                    overlay.getImportantForAccessibility());
            assertFalse(overlay.performClick());

            MotionEvent down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 4f, 4f, 0);
            try {
                assertFalse(overlay.onTouchEvent(down));
            } finally {
                down.recycle();
            }

            PbpCurve curve = PbpCurve.fromEvents(
                    new double[]{0, 1, 3, 2, 5, 4, 6}, 1.0, 7000L, 120);
            assertNotNull(curve);
            overlay.setPbpCurve(curve);
            overlay.setChapters(Arrays.asList(
                    new PbpCurve.Chapter(0L, 1000L, "开场"),
                    new PbpCurve.Chapter(4000L, 5000L, "重点")));
            overlay.setTrackHorizontalInsets(12, 12);
            assertTrue(overlay.hasCurve());

            overlay.measure(
                    View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(28, View.MeasureSpec.EXACTLY));
            overlay.layout(0, 0, 400, 28);
            Bitmap bitmap = Bitmap.createBitmap(400, 28, Bitmap.Config.ARGB_8888);
            overlay.draw(new Canvas(bitmap));

            overlay.clear();
            assertFalse(overlay.hasCurve());
            assertFalse(overlay.isFocusable());
        }
    }

    // -------------------------------------------------------------- dialog

    @Test
    public void dialogChapterClickJumpsAndDismisses() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            AtomicLong jumped = new AtomicLong(-1L);

            AppCompatDialog dialog = ChaptersAndAiSummaryDialog.show(activity, "章节",
                    Arrays.asList(
                            new PbpCurve.Chapter(1500L, 3000L, "开场"),
                            new PbpCurve.Chapter(4000L, 5000L, "重点")),
                    jumped::set, null);
            View root = dialog.findViewById(android.R.id.content);
            assertNotNull(root);
            View first = root.findViewWithTag(
                    ChaptersAndAiSummaryDialog.TAG_CHAPTER_PREFIX + 0);
            assertNotNull(first);
            assertTrue(first.isFocusable());
            assertTrue(first.performClick());
            assertEquals(1500L, jumped.get());
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void dialogShowsAiSummaryAndPartJump() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            AtomicLong jumped = new AtomicLong(-1L);
            AiConclusionResponse response = new Gson().fromJson(
                    "{\"code\":0,\"model_result\":{\"summary\":\"总结正文\",\"outline\":["
                            + "{\"title\":\"开头\",\"part_outline\":["
                            + "{\"timestamp\":42,\"content\":\"关键内容\"}]}]}}",
                    AiConclusionResponse.class);

            AppCompatDialog dialog = ChaptersAndAiSummaryDialog.show(activity, null,
                    null, jumped::set, callback -> callback.onConclusion(response));
            View root = dialog.findViewById(android.R.id.content);
            TextView status = root.findViewWithTag(ChaptersAndAiSummaryDialog.TAG_AI_STATUS);
            assertNotNull(status);
            assertEquals(View.GONE, status.getVisibility());
            TextView summary = root.findViewWithTag(ChaptersAndAiSummaryDialog.TAG_AI_SUMMARY);
            assertNotNull(summary);
            assertEquals("总结正文", summary.getText().toString());

            View part = root.findViewWithTag(
                    ChaptersAndAiSummaryDialog.TAG_AI_PART_PREFIX + 0);
            assertNotNull(part);
            assertTrue(part.isFocusable());
            assertTrue(part.isClickable());
            part.performClick();
            assertEquals(42000L, jumped.get());
            assertFalse(dialog.isShowing());
        }
    }

    @Test
    public void dialogRendersNotLoggedInProcessingAndUnavailable() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);

            AppCompatDialog notLoggedIn = ChaptersAndAiSummaryDialog.show(activity, null,
                    null, null, callback -> callback.onNotLoggedIn());
            View root1 = notLoggedIn.findViewById(android.R.id.content);
            assertEquals(activity.getString(R.string.pbp_ai_not_logged_in),
                    ((TextView) root1.findViewWithTag(
                            ChaptersAndAiSummaryDialog.TAG_AI_STATUS)).getText().toString());
            notLoggedIn.dismiss();

            AiConclusionResponse processing = new Gson().fromJson("{\"code\":1}",
                    AiConclusionResponse.class);
            AppCompatDialog processingDialog = ChaptersAndAiSummaryDialog.show(activity, null,
                    null, null, callback -> callback.onConclusion(processing));
            View root2 = processingDialog.findViewById(android.R.id.content);
            assertEquals(activity.getString(R.string.pbp_ai_processing),
                    ((TextView) root2.findViewWithTag(
                            ChaptersAndAiSummaryDialog.TAG_AI_STATUS)).getText().toString());
            processingDialog.dismiss();

            AppCompatDialog unavailable = ChaptersAndAiSummaryDialog.show(activity, null,
                    null, null, callback -> callback.onUnavailable());
            View root3 = unavailable.findViewById(android.R.id.content);
            assertEquals(activity.getString(R.string.pbp_ai_unavailable),
                    ((TextView) root3.findViewWithTag(
                            ChaptersAndAiSummaryDialog.TAG_AI_STATUS)).getText().toString());
            unavailable.dismiss();
        }
    }

    @Test
    public void dialogShowsEmptyChapterState() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            AppCompatDialog dialog = ChaptersAndAiSummaryDialog.show(activity, null,
                    new ArrayList<PbpCurve.Chapter>(), null, null);
            View root = dialog.findViewById(android.R.id.content);
            assertNotNull(root);
            TextView status = root.findViewWithTag(ChaptersAndAiSummaryDialog.TAG_AI_STATUS);
            assertNull(status);
            dialog.dismiss();
        }
    }
}
