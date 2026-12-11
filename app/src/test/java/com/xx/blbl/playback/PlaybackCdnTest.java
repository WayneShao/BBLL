package com.xx.blbl.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoSegmentModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** CDN tier ordering, including the Akamai demotion for overseas playback. */
public class PlaybackCdnTest {

    private static final String AKAMAI =
            "https://upos-hz-mirrorakam.akamaized.net/upgcxcode/v.m4s?sign=akam";
    private static final String AKAMAI_TWO =
            "https://upos-sz-mirrorakam2.akamaized.net/upgcxcode/v2.m4s?sign=akam2";
    private static final String BILIVIDEO =
            "https://upos-sz-estgoss.bilivideo.com/upgcxcode/v.m4s?sign=est";
    private static final String MIRROR_HW =
            "https://upos-sz-mirrorhw.bilivideo.com/upgcxcode/v.m4s?sign=hw";
    private static final String BILIVIDEO_CN =
            "https://cn-sh-ct-01-01.bilivideo.cn/upgcxcode/v.m4s?sign=cn";
    private static final String PCDN =
            "https://xy180x153x161x210xy.mcdn.bilivideo.cn/v1/resource/1?sign=a";

    @Test
    public void akamaiIsStableSortedBehindRegularRoutesAndBeforePcdn() {
        List<String> ranked = PlaybackCdn.rankUrls(AKAMAI, Arrays.asList(
                BILIVIDEO, MIRROR_HW, BILIVIDEO_CN, PCDN, AKAMAI_TWO));

        assertEquals(Arrays.asList(BILIVIDEO, MIRROR_HW, BILIVIDEO_CN,
                AKAMAI, AKAMAI_TWO, PCDN), ranked);
    }

    @Test
    public void akamaiStaysWhenItIsTheOnlyCandidate() {
        assertEquals(Collections.singletonList(AKAMAI),
                PlaybackCdn.rankUrls(AKAMAI, null));
        assertEquals(Collections.singletonList(AKAMAI),
                PlaybackCdn.rankUrls(null, Collections.singletonList(AKAMAI)));
    }

    @Test
    public void akamaiDetectionIsCaseInsensitiveAndSubdomainOnly() {
        assertTrue(PlaybackCdn.isAkamaiHost("upos-hz-mirrorakam.akamaized.net"));
        assertTrue(PlaybackCdn.isAkamaiHost("AKAMAIZED.NET"));
        assertTrue(PlaybackCdn.isAkamaiHost("a.b.akamaized.net"));
        assertFalse(PlaybackCdn.isAkamaiHost("akamaized.net.example.com"));
        assertFalse(PlaybackCdn.isAkamaiHost("notakamaized.net"));
        assertFalse(PlaybackCdn.isAkamaiHost(""));
        assertFalse(PlaybackCdn.isAkamaiHost(null));
    }

    @Test
    public void applyRanksDashAndDurlWithoutDroppingAkamaiFallback() {
        DashMediaModel video = new DashMediaModel();
        video.setBase_url(AKAMAI);
        video.setBackup_url(new ArrayList<>(Arrays.asList(BILIVIDEO, PCDN)));

        VideoSegmentModel segment = new VideoSegmentModel();
        segment.setUrl(AKAMAI);
        segment.setBackup_url(new ArrayList<>(Arrays.asList(BILIVIDEO_CN, PCDN)));

        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(Collections.singletonList(video));
        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setDurl(new ArrayList<>(Collections.singletonList(segment)));

        PlaybackCdn.apply(info);

        assertEquals(BILIVIDEO, video.getBase_url());
        assertEquals(Arrays.asList(AKAMAI, PCDN), video.getBackup_url());
        assertEquals(BILIVIDEO_CN, segment.getUrl());
        assertEquals(Arrays.asList(AKAMAI, PCDN), segment.getBackup_url());
    }

    @Test
    public void existingPcdnDemotionIsUnchangedWithoutAkamai() {
        String pcdnIp = "https://114.114.114.114:443/upgcxcode/v.m4s?sign=c";
        List<String> ranked = PlaybackCdn.rankUrls(PCDN, Arrays.asList(
                MIRROR_HW, BILIVIDEO, BILIVIDEO_CN, pcdnIp));
        assertEquals(Arrays.asList(BILIVIDEO, MIRROR_HW, BILIVIDEO_CN, PCDN, pcdnIp), ranked);
    }
}
