package com.xx.blbl.playback;

import android.app.Application;
import android.content.Context;
import com.kuaishou.akdanmaku.DanmakuConfig;
import com.kuaishou.akdanmaku.data.DanmakuItem;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.danmaku.DanmakuContentFilter;
import com.xx.blbl.danmaku.DanmakuDisplayOptions;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.player.ClipInfoModel;
import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import com.xx.blbl.playback.skip.SkipSegment;
import com.xx.blbl.player.skip.SkipSegmentParser;
import com.xx.blbl.playback.skip.SkipSegmentTracker;
import com.xx.blbl.player.PlayerAudioController;
import com.xx.blbl.player.SubtitlePreferences;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import androidx.media3.exoplayer.ExoPlayer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PlaybackWave2Test {

    @Test
    public void opEdAndSponsorBlockParseAndDoNotRepeatOnRewind() {
        ClipInfoModel op = new ClipInfoModel();
        op.setClipType("CLIP_TYPE_OP");
        op.setStart(0.0);
        op.setEnd(16.5);
        ClipInfoModel ed = new ClipInfoModel();
        ed.setClipType("CLIP_TYPE_ED");
        ed.setStart(1400.0);
        ed.setEnd(1490.0);
        ClipInfoModel unknown = new ClipInfoModel();
        unknown.setClipType("CLIP_TYPE_OTHER");
        unknown.setStart(5.0);
        unknown.setEnd(20.0);

        List<SkipSegment> clips = SkipSegmentParser.fromClipInfoList(Arrays.asList(op, ed, unknown));
        assertEquals(2, clips.size());
        assertEquals(SkipSegment.Kind.OP, clips.get(0).kind);
        assertEquals(0L, clips.get(0).startMs);
        assertEquals(16500L, clips.get(0).endMs);

        SkipSegmentTracker tracker = new SkipSegmentTracker();
        tracker.bindSource("1:100:200:300", clips);
        SkipSegmentTracker.Decision d1 = tracker.evaluate(500L, 1500_000L,
                SkipSegmentTracker.MODE_AUTO, SkipSegmentTracker.MODE_OFF);
        assertEquals(SkipSegmentTracker.DecisionType.AUTO_SKIP, d1.type);
        assertEquals(16500L, d1.segment.endMs);

        // User rewinds back into OP -> must NOT auto-skip again!
        SkipSegmentTracker.Decision d2 = tracker.evaluate(1000L, 1500_000L,
                SkipSegmentTracker.MODE_AUTO, SkipSegmentTracker.MODE_OFF);
        assertEquals(SkipSegmentTracker.DecisionType.NONE, d2.type);

        // Same-source quality reload preserves handled state
        tracker.bindSource("1:100:200:300", clips);
        assertEquals(SkipSegmentTracker.DecisionType.NONE,
                tracker.evaluate(1000L, 1500_000L, SkipSegmentTracker.MODE_AUTO, SkipSegmentTracker.MODE_OFF).type);

        // SponsorBlock JSON: keeps matching cid & actionType=skip, ignores mute/other cid
        String sbJson = "["
                + "{\"segment\":[30.0,65.5],\"cid\":\"999\",\"UUID\":\"u1\",\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                + "{\"segment\":[70.0,90.0],\"cid\":\"888\",\"UUID\":\"u2\",\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                + "{\"segment\":[100.0,120.0],\"cid\":\"999\",\"UUID\":\"u3\",\"category\":\"sponsor\",\"actionType\":\"mute\"}"
                + "]";
        List<SkipSegment> sb = SkipSegmentParser.fromSponsorBlockJson(sbJson, 999L);
        assertEquals(1, sb.size());
        assertEquals(SkipSegment.Kind.SPONSOR, sb.get(0).kind);
        assertEquals(30000L, sb.get(0).startMs);
        assertEquals(65500L, sb.get(0).endMs);

        // Seamless auto-skip helpers: findNextAutoSkip & findUpcomingAutoSkipWithin
        SkipSegmentTracker seamlessTracker = new SkipSegmentTracker();
        seamlessTracker.bindSource("1:200:300:400", Arrays.asList(
                new SkipSegment("op1", SkipSegment.Kind.OP, 0L, 15_000L),
                new SkipSegment("ad1", SkipSegment.Kind.SPONSOR, 120_000L, 195_000L),
                new SkipSegment("ad2", SkipSegment.Kind.SPONSOR, 400_000L, 460_000L)));
        // OP is MODE_PROMPT, SponsorBlock is MODE_AUTO -> next auto-skip from 10s is ad1 (120s)
        SkipSegment next = seamlessTracker.findNextAutoSkip(10_000L, 600_000L,
                SkipSegmentTracker.MODE_PROMPT, SkipSegmentTracker.MODE_AUTO);
        assertNotNull(next);
        assertEquals("ad1", next.id);
        // Not yet within 15s lead at 100s
        assertNull(seamlessTracker.findUpcomingAutoSkipWithin(100_000L, 600_000L,
                SkipSegmentTracker.MODE_PROMPT, SkipSegmentTracker.MODE_AUTO, 15_000L));
        // Within 15s lead at 106s -> returns ad1 for prefetching
        SkipSegment upcoming = seamlessTracker.findUpcomingAutoSkipWithin(106_000L, 600_000L,
                SkipSegmentTracker.MODE_PROMPT, SkipSegmentTracker.MODE_AUTO, 15_000L);
        assertNotNull(upcoming);
        assertEquals("ad1", upcoming.id);
        assertFalse(seamlessTracker.isHandled("ad1"));
        seamlessTracker.markHandled("ad1");
        assertTrue(seamlessTracker.isHandled("ad1"));
        // After marking ad1 handled, next auto-skip advances to ad2
        SkipSegment afterAd1 = seamlessTracker.findNextAutoSkip(106_000L, 600_000L,
                SkipSegmentTracker.MODE_PROMPT, SkipSegmentTracker.MODE_AUTO);
        assertNotNull(afterAd1);
        assertEquals("ad2", afterAd1.id);
    }

    @Test
    public void danmakuContentFilterHandlesWeightColorKeywordsAndIdempotentDedup() {
        DanmakuContentFilter filter = new DanmakuContentFilter();
        DanmakuConfig config = new DanmakuConfig();
        filter.configure(new DanmakuDisplayOptions(true, 0, 5, true, true, "剧透, 打卡"));

        // Low-weight protobuf rejected; unknown weight (0, XML/live) passes
        DanmakuItem lowWeight = new DanmakuItem(DanmakuItems.create(1L, 1000L, "hello", 1, 25, 0xFFFFFF, 0, 3), null);
        DanmakuItem unknownWeight = new DanmakuItem(DanmakuItems.create(2L, 1000L, "live msg", 1, 25, 0xFFFFFF, 0, 0), null);
        assertTrue(filter.shouldReject(lowWeight));
        assertFalse(filter.shouldReject(unknownWeight));

        // Colored danmaku rejected when blockColor=true; white passes
        DanmakuItem red = new DanmakuItem(DanmakuItems.create(3L, 2000L, "colored", 1, 25, 0xFF0000, 0, 8), null);
        DanmakuItem white = new DanmakuItem(DanmakuItems.create(4L, 2000L, "white", 1, 25, 0xFFFFFF, 0, 8), null);
        assertTrue(filter.shouldReject(red));
        assertFalse(filter.shouldReject(white));

        // Keyword blocked
        DanmakuItem spoiler = new DanmakuItem(DanmakuItems.create(5L, 3000L, "前方剧透预警", 1, 25, 0xFFFFFF, 0, 10), null);
        assertTrue(filter.shouldReject(spoiler));

        // Short-window dedup: first passes (and stays pass on re-eval), duplicate within 5s rejected, after 5s passes
        DanmakuItem first = new DanmakuItem(DanmakuItems.create(10L, 10000L, "2333", 1, 25, 0xFFFFFF, 0, 8), null);
        DanmakuItem dup = new DanmakuItem(DanmakuItems.create(11L, 12000L, "  2333 ", 1, 25, 0xFFFFFF, 0, 8), null);
        DanmakuItem later = new DanmakuItem(DanmakuItems.create(12L, 18000L, "2333", 1, 25, 0xFFFFFF, 0, 8), null);
        assertFalse(filter.shouldReject(first));
        assertFalse(filter.shouldReject(first)); // idempotent!
        assertTrue(filter.shouldReject(dup));
        assertFalse(filter.shouldReject(later));
    }

    @Test
    public void subtitleSelectorFormatsAiLabelsAndPersistsPreference() {
        SubtitleInfoModel manualZh = new SubtitleInfoModel();
        manualZh.setId("1");
        manualZh.setLan("zh-CN");
        manualZh.setLan_doc("中文（简体）");
        manualZh.setType(0);

        SubtitleInfoModel aiZh = new SubtitleInfoModel();
        aiZh.setId("2");
        aiZh.setLan("ai-zh");
        aiZh.setLan_doc("中文");
        aiZh.setType(1);
        aiZh.setAi_type(0);

        SubtitleInfoModel aiEn = new SubtitleInfoModel();
        aiEn.setId("3");
        aiEn.setLan("ai-en");
        aiEn.setLan_doc("英语");
        aiEn.setType(1);
        aiEn.setAi_type(1);

        assertEquals("中文（简体）", SubtitleSelector.formatLabel(manualZh, " · AI", " · AI 翻译"));
        assertEquals("中文 · AI", SubtitleSelector.formatLabel(aiZh, " · AI", " · AI 翻译"));
        assertEquals("英语 · AI 翻译", SubtitleSelector.formatLabel(aiEn, " · AI", " · AI 翻译"));

        List<SubtitleInfoModel> tracks = Arrays.asList(aiEn, aiZh, manualZh);
        assertEquals(3, SubtitleSelector.chooseIndex(tracks, SubtitleSelector.MODE_OFF, "zh-CN", true));
        assertEquals(2, SubtitleSelector.chooseIndex(tracks, SubtitleSelector.MODE_ON, "zh-CN", false));
        // Asking for ai-zh on an episode with zh-CN prefers exact ai-zh (index 1)
        assertEquals(1, SubtitleSelector.chooseIndex(tracks, SubtitleSelector.MODE_ON, "ai-zh", false));
        // Asking for ai-zh when only manual zh-CN exists matches family
        assertEquals(1, SubtitleSelector.chooseIndex(Arrays.asList(aiEn, manualZh), SubtitleSelector.MODE_ON, "ai-zh", false));

        Context ctx = RuntimeEnvironment.getApplication();
        SubtitlePreferences.saveExplicitTrack(ctx, "ai-zh");
        assertEquals(SubtitleSelector.MODE_ON, SubtitlePreferences.getMode(ctx));
        assertEquals("ai-zh", SubtitlePreferences.getPreferredLan(ctx));
        SubtitlePreferences.saveExplicitOff(ctx);
        assertEquals(SubtitleSelector.MODE_OFF, SubtitlePreferences.getMode(ctx));
    }

    @Test
    public void playerAudioControllerTransientGainComposesWithUserVolumeAndResetsOnAttach() {
        AtomicReference<Float> appliedVolume = new AtomicReference<>(1.0f);
        ExoPlayer fakePlayer = (ExoPlayer) Proxy.newProxyInstance(
                ExoPlayer.class.getClassLoader(),
                new Class<?>[]{ExoPlayer.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("setVolume".equals(name) && args != null && args.length == 1) {
                        appliedVolume.set((Float) args[0]);
                        return null;
                    }
                    if ("getAudioSessionId".equals(name)) {
                        return 0;
                    }
                    Class<?> ret = method.getReturnType();
                    if (ret == boolean.class) return false;
                    if (ret == int.class) return 0;
                    if (ret == long.class) return 0L;
                    if (ret == float.class) return 0f;
                    return null;
                });

        PlayerAudioController controller = new PlayerAudioController();
        controller.setUserVolumePercent(80);
        controller.attach(fakePlayer);
        assertEquals(0.80f, appliedVolume.get(), 0.01f);

        controller.setTransientGainScale(0.0f);
        assertEquals(0.0f, appliedVolume.get(), 0.001f);

        controller.setTransientGainScale(0.25f);
        assertEquals(0.20f, appliedVolume.get(), 0.01f);

        controller.setTransientGainScale(1.0f);
        assertEquals(0.80f, appliedVolume.get(), 0.01f);

        // Re-attaching a new player resets any stuck transient fade scale to 1.0
        controller.setTransientGainScale(0.0f);
        assertEquals(0.0f, appliedVolume.get(), 0.001f);
        controller.attach(fakePlayer);
        assertEquals(0.80f, appliedVolume.get(), 0.01f);
    }
}
