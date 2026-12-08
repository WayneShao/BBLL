package com.xx.blbl.ui.view.exoplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import androidx.media3.ui.DefaultTimeBar;
import com.google.gson.Gson;
import com.xx.blbl.R;
import com.xx.blbl.network.response.AiConclusionResponse;
import com.xx.blbl.playback.pbp.PbpCurve;
import com.xx.blbl.playback.pbp.TimelineNode;
import com.xx.blbl.playback.skip.SkipSegment;
import com.xx.blbl.player.pbp.TimelineNodeMapper;
import com.xx.blbl.session.SessionState;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import kotlin.Unit;
import kotlin.jvm.internal.Reflection;
import kotlin.reflect.KClass;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.Koin;
import org.koin.core.context.GlobalContext;
import org.koin.core.definition.BeanDefinition;
import org.koin.core.definition.BeanDefinitionKt;
import org.koin.core.definition.Kind;
import org.koin.core.instance.SingleInstanceFactory;
import org.koin.core.qualifier.Qualifier;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

/**
 * End-to-end regression suite for the redesigned high-energy mountain curve
 * and focusable chapter / AI node rail (Option 2: ambient silhouette on pause,
 * dashed preview rail on seek-bar focus, solid interactive rail with floating
 * summary card on node-rail focus).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class HighEnergyChapterRailTest {

    private static Koin ownedKoin;

    private Activity activity;
    private MyPlayerView playerView;

    @Before
    public void setUp() {
        Context application = RuntimeEnvironment.getApplication();
        Koin existing = GlobalContext.INSTANCE.getOrNull();
        if (existing != null) {
            if (existing != ownedKoin) {
                throw new IllegalStateException("global Koin was already started by another component");
            }
            GlobalContext.INSTANCE.stopKoin();
        }
        ownedKoin = GlobalContext.INSTANCE.startKoin(koinApplication -> {
            koinApplication.modules();
            return Unit.INSTANCE;
        }).getKoin();
        declareInstance(ownedKoin, new SessionState(application), SessionState.class);

        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_Blbl);
        playerView = new MyPlayerView(activity);
        activity.setContentView(playerView);
        playerView.measure(
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        playerView.layout(0, 0, 1920, 1080);
    }

    @After
    public void tearDown() {
        if (playerView != null) {
            playerView.destroy();
        }
        if (ownedKoin != null && GlobalContext.INSTANCE.getOrNull() == ownedKoin) {
            GlobalContext.INSTANCE.stopKoin();
        }
        ownedKoin = null;
    }

    @SuppressWarnings("unchecked")
    private static <T> void declareInstance(Koin koin, T instance, Class<T> type) {
        KClass<T> kClass = (KClass<T>) Reflection.getOrCreateKotlinClass(type);
        Qualifier rootScope = koin.getScopeRegistry().getRootScope().getScopeQualifier();
        BeanDefinition<T> def = new BeanDefinition<>(
                rootScope, kClass, null, (scope, params) -> instance,
                Kind.Singleton, Collections.emptyList());
        SingleInstanceFactory<T> factory = new SingleInstanceFactory<>(def);
        String key = BeanDefinitionKt.indexKey(kClass, null, rootScope);
        koin.getInstanceRegistry().saveMapping(true, key, factory, false);
    }

    @Test
    public void timelineNodeMergeEnrichesNearbyChaptersAndResolvesSegments() {
        List<PbpCurve.Chapter> chapters = Arrays.asList(
                new PbpCurve.Chapter(10_000L, 60_000L, "规则介绍"),
                new PbpCurve.Chapter(120_000L, 200_000L, "决赛圈"));
        List<TimelineNode> aiNodes = Arrays.asList(
                TimelineNode.ai(12_000L, "开局说明", "主持人讲解10万元奖金规则"),
                TimelineNode.ai(65_000L, "藏身阶段", "蓝队躲进集装箱"),
                TimelineNode.ai(999_000L, "越界节点", "超过视频总时长应被过滤"));

        List<TimelineNode> merged = TimelineNode.merge(chapters, aiNodes, 300_000L);
        assertEquals(3, merged.size());

        // Official chapter at 10s absorbs AI node at 12s (within 3s threshold).
        assertEquals(TimelineNode.Source.COMBINED, merged.get(0).getSource());
        assertEquals(10_000L, merged.get(0).getTimestampMs());
        assertEquals("规则介绍", merged.get(0).displayTitle());
        assertEquals("主持人讲解10万元奖金规则", merged.get(0).displaySummary());

        // Standalone AI node at 65s survives intact.
        assertEquals(TimelineNode.Source.AI, merged.get(1).getSource());
        assertEquals(65_000L, merged.get(1).getTimestampMs());
        assertEquals("藏身阶段", merged.get(1).displayTitle());
        assertEquals("蓝队躲进集装箱", merged.get(1).displaySummary());

        // Official chapter at 120s remains CHAPTER.
        assertEquals(TimelineNode.Source.CHAPTER, merged.get(2).getSource());
        assertEquals(120_000L, merged.get(2).getTimestampMs());

        // Segment membership: position between nodes belongs to the left node.
        assertNull(TimelineNode.activeNodeAt(merged, 5_000L));
        assertEquals("规则介绍", TimelineNode.activeNodeAt(merged, 35_000L).displayTitle());
        assertEquals("藏身阶段", TimelineNode.activeNodeAt(merged, 90_000L).displayTitle());
        assertEquals("决赛圈", TimelineNode.activeNodeAt(merged, 180_000L).displayTitle());

        assertEquals(0, TimelineNode.nearestIndex(merged, 0L));
        assertEquals(1, TimelineNode.nearestIndex(merged, 70_000L));
        assertEquals(2, TimelineNode.nearestIndex(merged, 250_000L));

        assertEquals("01:05", TimelineNode.formatTimestamp(65_000L));
        assertEquals("1:02:03", TimelineNode.formatTimestamp(3_723_000L));
    }

    @Test
    public void timelineNodeMapperExtractsAiOutlineParts() {
        AiConclusionResponse response = new Gson().fromJson(
                "{\"code\":0,\"model_result\":{\"summary\":\"总览\",\"outline\":["
                        + "{\"title\":\"热身\",\"part_outline\":["
                        + "{\"timestamp\":15,\"content\":\"介绍参赛选手\"},"
                        + "{\"timestamp\":80,\"content\":\"热身\"}"
                        + "]},"
                        + "{\"title\":\"\",\"part_outline\":["
                        + "{\"timestamp\":150,\"content\":\"高能反转\"}"
                        + "]}"
                        + "]}}",
                AiConclusionResponse.class);
        List<TimelineNode> nodes = TimelineNodeMapper.fromAiConclusion(response);
        assertEquals(3, nodes.size());
        assertEquals(15_000L, nodes.get(0).getTimestampMs());
        assertEquals("热身", nodes.get(0).displayTitle());
        assertEquals("介绍参赛选手", nodes.get(0).displaySummary());
        assertEquals("", nodes.get(1).displaySummary());
        assertEquals("高能反转", nodes.get(2).displayTitle());

        AiConclusionResponse processing = new Gson().fromJson("{\"code\":1}", AiConclusionResponse.class);
        assertTrue(TimelineNodeMapper.fromAiConclusion(processing).isEmpty());
    }

    @Test
    public void highEnergyOverlayThreeStatesAndDpadInteraction() {
        HighEnergyOverlayView overlay = new HighEnergyOverlayView(activity);
        List<TimelineNode> nodes = Arrays.asList(
                TimelineNode.chapter(10_000L, 50_000L, "第一章"),
                TimelineNode.ai(60_000L, "AI重点", "这里出现名场面"),
                TimelineNode.chapter(120_000L, 180_000L, "尾声"));
        overlay.setDurationMs(200_000L);
        overlay.setTimelineNodes(nodes);
        overlay.setCurrentPositionMs(75_000L);
        overlay.setTrackHorizontalInsets(20, 20);

        // Chapter-only video in ambient state stays hidden and non-focusable.
        assertEquals(HighEnergyOverlayView.DISPLAY_AMBIENT, overlay.getDisplayState());
        assertFalse(overlay.shouldBeVisible());
        assertFalse(overlay.isFocusable());

        // Switching to preview (seek bar focused) reveals the dashed node rail and makes it focusable.
        overlay.setDisplayState(HighEnergyOverlayView.DISPLAY_PREVIEW);
        assertTrue(overlay.shouldBeVisible());
        assertTrue(overlay.isFocusable());

        // Curve-only video without nodes stays visible in ambient & preview, never focusable.
        HighEnergyOverlayView curveOnly = new HighEnergyOverlayView(activity);
        PbpCurve curve = PbpCurve.fromEvents(new double[]{1, 4, 2, 7, 3, 6}, 1.0, 6_000L, 64);
        assertNotNull(curve);
        curveOnly.setPbpCurve(curve);
        assertTrue(curveOnly.shouldBeVisible());
        assertFalse(curveOnly.isFocusable());
        curveOnly.setDisplayState(HighEnergyOverlayView.DISPLAY_PREVIEW);
        assertTrue(curveOnly.shouldBeVisible());
        assertFalse(curveOnly.isFocusable());

        // Interactive focused state on overlay with curve + nodes.
        overlay.setPbpCurve(curve);
        overlay.setDurationMs(200_000L);
        overlay.measure(
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(64, View.MeasureSpec.EXACTLY));
        overlay.layout(0, 0, 800, 64);

        AtomicReference<TimelineNode> highlighted = new AtomicReference<>();
        AtomicLong activated = new AtomicLong(-1L);
        AtomicInteger exits = new AtomicInteger(0);
        overlay.setOnNodeInteractionListener(new HighEnergyOverlayView.OnNodeInteractionListener() {
            @Override
            public void onNodeHighlighted(TimelineNode node, int index, int total, float anchorX) {
                highlighted.set(node);
            }

            @Override
            public void onNodeActivated(TimelineNode node) {
                activated.set(node.getTimestampMs());
            }

            @Override
            public void onNodeRailExited() {
                exits.incrementAndGet();
            }
        });

        // Draw all three states to verify Canvas paths/gradients never throw.
        Bitmap bmp = Bitmap.createBitmap(800, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        overlay.setDisplayState(HighEnergyOverlayView.DISPLAY_AMBIENT);
        overlay.draw(canvas);
        overlay.setDisplayState(HighEnergyOverlayView.DISPLAY_PREVIEW);
        overlay.draw(canvas);
        overlay.onFocusChanged(true, View.FOCUS_UP, null);
        assertEquals(HighEnergyOverlayView.DISPLAY_FOCUSED, overlay.getDisplayState());
        assertEquals(1, overlay.getSelectedNodeIndex());
        assertEquals("AI重点", highlighted.get().displayTitle());
        overlay.draw(canvas);

        assertTrue(overlay.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)));
        assertEquals(2, overlay.getSelectedNodeIndex());
        assertEquals("尾声", highlighted.get().displayTitle());

        assertTrue(overlay.onKeyDown(KeyEvent.KEYCODE_DPAD_LEFT,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)));
        assertEquals(1, overlay.getSelectedNodeIndex());

        assertTrue(overlay.onKeyDown(KeyEvent.KEYCODE_DPAD_UP,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)));
        assertEquals(1, overlay.getSelectedNodeIndex());

        assertTrue(overlay.onKeyDown(KeyEvent.KEYCODE_DPAD_CENTER,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)));
        assertEquals(60_000L, activated.get());

        assertTrue(overlay.onKeyDown(KeyEvent.KEYCODE_BACK,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)));
        assertEquals(1, exits.get());
    }

    @Test
    public void controlViewCoordinatesAmbientPreviewFocusedAndJumpFlow() {
        MyPlayerControlView control = playerView.findViewById(androidx.media3.ui.R.id.exo_controller);
        assertNotNull(control);
        HighEnergyOverlayView rail = control.findViewById(R.id.view_high_energy);
        DefaultTimeBar timeBar = control.findViewById(R.id.exo_progress);
        View playButton = control.findViewById(R.id.button_play);
        ProgressBarChapterOverlayView barDots = control.progressChapterOverlayForTest();
        TextView pill = control.currentChapterPillForTest();
        ChapterNodeCardView card = control.chapterNodeCardForTest();

        assertNotNull(rail);
        assertNotNull(timeBar);
        assertNotNull(playButton);
        assertNotNull(barDots);
        assertNotNull(pill);
        assertNotNull(card);

        AtomicLong jumpedTo = new AtomicLong(-1L);
        playerView.setOnTimelineNodeJumpListener(jumpedTo::set);

        List<TimelineNode> nodes = Arrays.asList(
                TimelineNode.chapter(10_000L, 60_000L, "开场"),
                TimelineNode.ai(80_000L, "名场面", "AI总结的高能细节"));
        playerView.setTimelineNodes(nodes, 200_000L);

        // State 0 (ambient, play button focused): chapter-only hides rail, shows subtle progress dots.
        playButton.requestFocus();
        assertEquals(View.GONE, rail.getVisibility());
        assertFalse(rail.isFocusable());
        assertEquals(View.VISIBLE, barDots.getVisibility());
        assertEquals(View.GONE, card.getVisibility());

        // Adding a PBP curve makes ambient mountain silhouette visible while still non-focusable.
        PbpCurve curve = PbpCurve.fromEvents(new double[]{1, 3, 8, 2, 5, 4, 7, 2}, 25.0, 200_000L, 64);
        assertNotNull(curve);
        playerView.setHighEnergyCurve(curve);
        assertEquals(View.VISIBLE, rail.getVisibility());
        assertEquals(HighEnergyOverlayView.DISPLAY_AMBIENT, rail.getDisplayState());
        assertFalse(rail.isFocusable());

        // State 1 (preview, timeBar focused): rail enters PREVIEW and becomes focusable.
        timeBar.requestFocus();
        assertEquals(View.VISIBLE, rail.getVisibility());
        assertEquals(HighEnergyOverlayView.DISPLAY_PREVIEW, rail.getDisplayState());
        assertTrue(rail.isFocusable());
        assertEquals(View.GONE, card.getVisibility());

        // State 2 (focused, rail focused): card appears above selected node, title hides cleanly; RIGHT steps; OK jumps while keeping focus on rail.
        View viewTitle = control.findViewById(R.id.view_title);
        assertNotNull(viewTitle);
        assertEquals(View.VISIBLE, viewTitle.getVisibility());

        assertTrue(rail.requestFocus());
        assertEquals(HighEnergyOverlayView.DISPLAY_FOCUSED, rail.getDisplayState());
        assertEquals(View.VISIBLE, card.getVisibility());
        assertEquals(View.INVISIBLE, viewTitle.getVisibility());
        assertEquals("开场", card.currentTitle());
        assertEquals(View.GONE, pill.getVisibility());

        assertTrue(rail.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)));
        assertEquals("名场面", card.currentTitle());
        assertEquals("AI总结的高能细节", card.currentSummary());
        assertEquals("01:20", card.currentTime());

        assertTrue(rail.onKeyDown(KeyEvent.KEYCODE_DPAD_CENTER,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)));
        assertEquals(80_000L, jumpedTo.get());
        assertTrue(rail.isFocused());
        assertEquals(HighEnergyOverlayView.DISPLAY_FOCUSED, rail.getDisplayState());
        assertEquals(View.VISIBLE, card.getVisibility());
        assertEquals(View.INVISIBLE, viewTitle.getVisibility());
        assertEquals(View.GONE, pill.getVisibility());

        // Stepping LEFT immediately after OK works without pressing UP again.
        assertTrue(rail.onKeyDown(KeyEvent.KEYCODE_DPAD_LEFT,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)));
        assertEquals("开场", card.currentTitle());

        // Calling BACK exit helper returns focus to timeBar, hides card, restores title & updates pill.
        assertTrue(playerView.exitChapterNodeRailIfFocused());
        assertTrue(timeBar.isFocused());
        assertEquals(View.GONE, card.getVisibility());
        assertEquals(View.VISIBLE, viewTitle.getVisibility());
        assertEquals(View.VISIBLE, pill.getVisibility());
        assertTrue(pill.getText().toString().contains("名场面"));

        // Regression: entering State 2 while view_title is temporarily INVISIBLE (e.g. post-scrub fade)
        // must still keep view_title hidden while card is active and restore it on exit.
        viewTitle.setVisibility(View.INVISIBLE);
        assertTrue(rail.requestFocus());
        assertTrue(control.isChapterNodeCardActive());
        assertEquals(View.INVISIBLE, viewTitle.getVisibility());
        assertTrue(playerView.exitChapterNodeRailIfFocused());
        assertEquals(View.VISIBLE, viewTitle.getVisibility());

        // Clear resets everything cleanly.
        playerView.clearHighEnergyAndChapters();
        assertEquals(View.GONE, rail.getVisibility());
        assertEquals(View.GONE, barDots.getVisibility());
        assertEquals(View.GONE, pill.getVisibility());
        assertEquals(View.GONE, card.getVisibility());
    }

    @Test
    public void progressBarOverlayDrawsSkipBandsAndSurvivesNodeRefresh() {
        MyPlayerControlView control = playerView.findViewById(androidx.media3.ui.R.id.exo_controller);
        assertNotNull(control);
        ProgressBarChapterOverlayView overlay = control.progressChapterOverlayForTest();
        assertNotNull(overlay);

        long duration = 200_000L;
        List<SkipSegment> segments = Arrays.asList(
                new SkipSegment("s1", SkipSegment.Kind.SPONSOR, 10_000L, 30_000L),
                new SkipSegment("s2", SkipSegment.Kind.INTRO, 40_000L, 55_000L),
                new SkipSegment("s3", SkipSegment.Kind.ED, 180_000L, 200_000L));

        playerView.setSkipSegments(segments, duration);
        assertEquals(View.VISIBLE, overlay.getVisibility());
        assertTrue(overlay.hasMarkers());

        // Bands must render without throwing and stay non-interactive.
        overlay.measure(
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(24, View.MeasureSpec.EXACTLY));
        overlay.layout(0, 0, 800, 24);
        Bitmap bmp = Bitmap.createBitmap(800, 24, Bitmap.Config.ARGB_8888);
        overlay.draw(new Canvas(bmp));
        assertFalse(overlay.isFocusable());
        assertFalse(overlay.isClickable());

        // Node ticks are cleared independently: the skip bands must remain.
        playerView.setTimelineNodes(
                Collections.singletonList(TimelineNode.ai(60_000L, "重点", "AI 高能")), duration);
        assertTrue(overlay.hasMarkers());
        playerView.clearHighEnergyAndChapters();
        assertTrue("skip bands must survive a chapter/node refresh", overlay.hasMarkers());
        assertEquals(View.VISIBLE, overlay.getVisibility());

        // Clearing the bands removes the last markers and hides the overlay.
        playerView.clearSkipSegments();
        assertFalse(overlay.hasMarkers());
        assertEquals(View.GONE, overlay.getVisibility());
    }
}
