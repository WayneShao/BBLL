package com.xx.blbl.network;

import android.app.Application;
import okhttp3.HttpUrl;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/**
 * Contract checks for the P0-3 risk-control scope: the desktop recommendation
 * feed and the ranking list get their own cooldown buckets, PGC v2 joins the
 * playurl bucket, and the interceptor recognises the challenge markers those
 * endpoints actually return.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class RiskControlWbiScopeTest {

    @Test
    public void recommendRankingAndPgcV2MapToExpectedGroups() {
        assertEquals(RiskControlCooldown.GROUP_RECOMMEND,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/x/web-interface/wbi/index/top/feed/rcmd"
                                + "?fresh_idx=0&fresh_type=0&ps=24")));
        assertEquals(RiskControlCooldown.GROUP_RECOMMEND,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/x/web-interface/index/top/feed/rcmd"
                                + "?fresh_idx=0&fresh_type=4&ps=24")));
        assertEquals(RiskControlCooldown.GROUP_RANKING,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/x/web-interface/ranking/v2?rid=1&type=all")));
        assertEquals(RiskControlCooldown.GROUP_PLAYURL,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/pgc/player/web/v2/playurl?ep_id=1")));

        // The UGC WBI player keeps its immediate plain fallback and stays exempt.
        assertNull(RiskControlCooldown.classifyGroup(HttpUrl.get(
                "https://api.bilibili.com/x/player/wbi/playurl?bvid=BV1xx&cid=1")));
    }

    @Test
    public void challengeMarkersAndRateLimitCodesAreDetected() {
        assertEquals(-352, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":-352,\"message\":\"risk\"}"));
        assertEquals(-412, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":-412}"));
        assertEquals(-509, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":-509,\"message\":\"too many requests\"}"));
        assertEquals(-799, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":-799}"));

        // PGC v2 keeps the challenge in result or result.video_info.
        assertEquals(-352, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":0,\"result\":{\"v_voucher\":\"voucher\"}}"));
        assertEquals(-352, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":0,\"result\":{\"video_info\":{\"v_voucher\":\"voucher\"}}}"));
        // Legacy UGC envelope.
        assertEquals(-352, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":0,\"data\":{\"v_voucher\":\"voucher\"}}"));

        // Nested business codes and empty vouchers are not risk-control signals.
        assertEquals(0, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":0,\"result\":{\"video_info\":{\"code\":-352}}}"));
        assertEquals(0, RiskControlInterceptor.detectBlockedBusinessCode(
                "{\"code\":0,\"v_voucher\":\"\"}"));
        // A WBI -403 is a stale key, not a cooldown.
        assertEquals(0, RiskControlInterceptor.detectBlockedBusinessCode("{\"code\":-403}"));
    }
}
