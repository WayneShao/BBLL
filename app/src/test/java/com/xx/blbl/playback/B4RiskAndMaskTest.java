package com.xx.blbl.playback;

import android.app.Activity;
import android.app.Application;
import android.graphics.RectF;
import android.util.Base64;
import com.xx.blbl.danmaku.mask.DanmakuMaskParser;
import com.xx.blbl.danmaku.mask.DanmakuMaskPreferences;
import com.xx.blbl.network.RiskControlCooldown;
import com.xx.blbl.network.RiskControlException;
import com.xx.blbl.network.RiskControlInterceptor;
import com.xx.blbl.ui.view.exoplayer.MaskedDanmakuContainer;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.GZIPOutputStream;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class B4RiskAndMaskTest {

    @Test
    public void riskControlInterceptorEnforcesGroupCooldownWithoutExtendingOnShortCircuit() throws Exception {
        final AtomicLong now = new AtomicLong(1_000L);
        RiskControlCooldown cooldown = new RiskControlCooldown(now::get);
        final AtomicInteger upstreamCalls = new AtomicInteger(0);
        final AtomicInteger mode = new AtomicInteger(0); // 0=412, 1=-352, 2=v_voucher, 3=ok

        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new RiskControlInterceptor(cooldown))
                .addInterceptor(chain -> {
                    upstreamCalls.incrementAndGet();
                    Request req = chain.request();
                    int m = mode.get();
                    if (m == 0) {
                        return new Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                                .code(412).message("Precondition Failed")
                                .header("Retry-After", "20")
                                .body(ResponseBody.create("<html>blocked</html>", MediaType.get("text/html")))
                                .build();
                    }
                    if (m == 1) {
                        return new Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                                .code(200).message("OK")
                                .body(ResponseBody.create("{\"code\":-352,\"message\":\"risk\"}", MediaType.get("application/json")))
                                .build();
                    }
                    if (m == 2) {
                        return new Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                                .code(200).message("OK")
                                .body(ResponseBody.create("{\"code\":0,\"data\":{\"v_voucher\":\"voucher_abc\"}}", MediaType.get("application/json")))
                                .build();
                    }
                    if (m == 4) {
                        return new Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                                .code(200).message("OK")
                                .body(ResponseBody.create("{\"code\":0,\"data\":{\"code\":-352}}", MediaType.get("application/json")))
                                .build();
                    }
                    if (m == 5) {
                        return new Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                                .code(200).message("OK")
                                .body(ResponseBody.create("{\"code\":0,\"v_voucher\":\"top_voucher\"}", MediaType.get("application/json")))
                                .build();
                    }
                    return new Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                            .code(200).message("OK")
                            .body(ResponseBody.create("{\"code\":0,\"data\":{}}", MediaType.get("application/json")))
                            .build();
                })
                .build();

        // 1. Exempt login & CDN URLs are never classified
        assertNull(RiskControlCooldown.classifyGroup(HttpUrl.get("https://passport.bilibili.com/x/passport-login/web/qrcode/poll")));
        assertNull(RiskControlCooldown.classifyGroup(HttpUrl.get("https://upos-sz-mirrorcos.bilivideo.com/test.m4s")));

        // 2. HTTP 412 with Retry-After=20 triggers search cooldown
        try {
            client.newCall(new Request.Builder().url("https://api.bilibili.com/x/web-interface/search/type?keyword=a").build()).execute();
            fail("Expected RiskControlException");
        } catch (RiskControlException e) {
            assertEquals(RiskControlCooldown.GROUP_SEARCH, e.getGroup());
            assertEquals(412, e.getHttpStatus());
            assertEquals(20L, e.getRemainingSeconds());
            assertTrue(e.isFreshTrigger());
        }
        assertEquals(1, upstreamCalls.get());

        // 3. Short-circuit after 10s does NOT hit upstream and does NOT extend cooldown
        now.addAndGet(10_000L);
        try {
            client.newCall(new Request.Builder().url("https://api.bilibili.com/x/web-interface/search/type?keyword=b").build()).execute();
            fail("Expected short-circuited RiskControlException");
        } catch (RiskControlException e) {
            assertFalse(e.isFreshTrigger());
            assertEquals(10L, e.getRemainingSeconds());
        }
        assertEquals(1, upstreamCalls.get());

        // 4. Different group (dynamic) is NOT blocked by search cooldown; test -352 there
        mode.set(1);
        try {
            client.newCall(new Request.Builder().url("https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/all").build()).execute();
            fail("Expected -352 RiskControlException");
        } catch (RiskControlException e) {
            assertEquals(RiskControlCooldown.GROUP_DYNAMIC, e.getGroup());
            assertEquals(-352, e.getBusinessCode());
        }
        assertEquals(2, upstreamCalls.get());

        // 5. After remaining 10s elapses, search single probe recovers cleanly
        now.addAndGet(11_000L);
        mode.set(3);
        try (Response ok = client.newCall(new Request.Builder().url("https://api.bilibili.com/x/web-interface/search/type?keyword=c").build()).execute()) {
            assertEquals(200, ok.code());
        }
        assertEquals(3, upstreamCalls.get());

        // 6. code=0 with non-empty v_voucher triggers cooldown on comments group
        mode.set(2);
        try {
            client.newCall(new Request.Builder().url("https://api.bilibili.com/x/v2/reply/wbi/main?oid=1").build()).execute();
            fail("Expected v_voucher RiskControlException");
        } catch (RiskControlException e) {
            assertEquals(RiskControlCooldown.GROUP_COMMENTS, e.getGroup());
        }

        // 7. A nested "code":-352 inside data must not trigger the cooldown
        now.addAndGet(200_000L);
        mode.set(4);
        try (Response nested = client.newCall(new Request.Builder()
                .url("https://api.bilibili.com/x/web-interface/search/type?keyword=nested").build()).execute()) {
            assertEquals(200, nested.code());
        }

        // 8. A non-empty top-level v_voucher does trigger it
        mode.set(5);
        try {
            client.newCall(new Request.Builder().url("https://api.bilibili.com/x/web-interface/search/type?keyword=voucher").build()).execute();
            fail("Expected top-level v_voucher RiskControlException");
        } catch (RiskControlException e) {
            assertEquals(RiskControlCooldown.GROUP_SEARCH, e.getGroup());
            assertEquals(-352, e.getBusinessCode());
        }
    }

    @Test
    public void stalePermitNeverClearsCooldownEstablishedByParallelRequest() {
        final AtomicLong now = new AtomicLong(1_000L);
        RiskControlCooldown cooldown = new RiskControlCooldown(now::get);

        // A and B are issued before either response, both on generation 0.
        RiskControlCooldown.AcquireResult a =
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_SEARCH);
        RiskControlCooldown.AcquireResult b =
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_SEARCH);
        assertTrue(a.allowed());
        assertTrue(b.allowed());
        assertEquals(0L, a.generation);
        assertEquals(0L, b.generation);

        // A upstream returns 412: cooldown starts and the generation moves on.
        cooldown.recordRiskControl(RiskControlCooldown.GROUP_SEARCH, 20L);
        // B later reports success with its stale generation 0 permit.
        cooldown.recordSuccess(b);

        now.addAndGet(1_000L);
        RiskControlCooldown.AcquireResult stillBlocked =
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_SEARCH);
        assertTrue("stale success must not clear A's cooldown", stillBlocked.blocked);
        assertEquals(19_000L, stillBlocked.retryAfterMs);

        // On expiry only one probe is admitted, and its success clears the state.
        now.addAndGet(19_000L);
        RiskControlCooldown.AcquireResult probe =
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_SEARCH);
        assertTrue(probe.allowed());
        assertTrue(probe.probe);
        assertEquals(1L, probe.generation);
        assertTrue(cooldown.checkAndAcquire(RiskControlCooldown.GROUP_SEARCH).blocked);

        cooldown.recordSuccess(probe);
        RiskControlCooldown.AcquireResult recovered =
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_SEARCH);
        assertTrue(recovered.allowed());
        assertFalse(recovered.blocked);
        assertFalse(recovered.probe);
        assertEquals(2L, recovered.generation);
    }

    @Test
    public void liveGroupsArePartitionedSoListBlockCannotStopPlayurlOrChat() {
        assertEquals(RiskControlCooldown.GROUP_LIVE_PLAYURL,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo?room_id=1")));
        assertEquals(RiskControlCooldown.GROUP_LIVE_PLAYURL,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.live.bilibili.com/room/v1/Room/playUrl?cid=1")));
        assertEquals(RiskControlCooldown.GROUP_LIVE_CHAT,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo?id=1")));
        assertEquals(RiskControlCooldown.GROUP_LIVE_LIST,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.live.bilibili.com/xlive/web-interface/v1/index/getList?platform=web")));

        final AtomicLong now = new AtomicLong(1_000L);
        RiskControlCooldown cooldown = new RiskControlCooldown(now::get);
        cooldown.recordRiskControl(RiskControlCooldown.GROUP_LIVE_LIST, 30L);

        assertTrue(cooldown.checkAndAcquire(RiskControlCooldown.GROUP_LIVE_LIST).blocked);
        assertFalse("live list 412 must not block room playurl",
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_LIVE_PLAYURL).blocked);
        assertFalse("live list 412 must not block danmaku token",
                cooldown.checkAndAcquire(RiskControlCooldown.GROUP_LIVE_CHAT).blocked);
    }

    @Test
    public void wbiEndpointsWithPlainFallbackAreExemptFromCooldown() {
        assertNull(RiskControlCooldown.classifyGroup(HttpUrl.get(
                "https://api.bilibili.com/x/player/wbi/playurl?bvid=BV1xx&cid=1")));
        assertNull(RiskControlCooldown.classifyGroup(HttpUrl.get(
                "https://api.bilibili.com/x/player/wbi/v2?bvid=BV1xx&cid=1")));
        assertEquals(RiskControlCooldown.GROUP_PLAYURL,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/x/player/playurl?bvid=BV1xx&cid=1")));
        assertEquals(RiskControlCooldown.GROUP_PLAYURL,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/pgc/player/web/playurl?ep_id=1")));
        assertEquals(RiskControlCooldown.GROUP_PLAYURL,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/pgc/player/web/v2/playurl?ep_id=1")));
        assertEquals(RiskControlCooldown.GROUP_PLAYER_META,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/x/player/v2?bvid=BV1xx&cid=1")));
        assertEquals(RiskControlCooldown.GROUP_PLAYER_META,
                RiskControlCooldown.classifyGroup(HttpUrl.get(
                        "https://api.bilibili.com/x/web-interface/view/conclusion/get?bvid=BV1xx")));
    }

    @Test
    public void danmakuMaskParserParsesSyntheticWebSvgAndMobAndFailsClosed() throws Exception {
        // Synthetic web SVG segment
        String svg = "<svg viewBox=\"0 0 100 100\"><path d=\"M0 0 L100 0 L100 50 L0 50 Z\"/></svg>";
        String dataUri = "data:image/svg+xml;base64," + Base64.encodeToString(svg.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        byte[] payload = dataUri.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream segRaw = new ByteArrayOutputStream();
        DataOutputStream segOut = new DataOutputStream(segRaw);
        segOut.writeInt(payload.length);
        segOut.writeLong(1500L);
        segOut.write(payload);
        segOut.flush();
        byte[] webContainer = buildMaskContainer(DanmakuMaskParser.FORMAT_WEB, 0L, gzip(segRaw.toByteArray()));

        DanmakuMaskParser.MaskHeader webHdr = DanmakuMaskParser.parseHeader(webContainer);
        assertNotNull(webHdr);
        assertTrue(webHdr.isWebSvg());
        List<DanmakuMaskParser.MaskFrame> webFrames = DanmakuMaskParser.decodeSegment(webContainer, webHdr, 0);
        assertEquals(1, webFrames.size());
        assertEquals(1500L, webFrames.get(0).timeMs);
        assertNotNull(webFrames.get(0).clipPath);

        // Synthetic mob 1bpp segment (8x2, top row all allowed)
        ByteArrayOutputStream mobRaw = new ByteArrayOutputStream();
        DataOutputStream mobOut = new DataOutputStream(mobRaw);
        mobOut.writeShort(8);
        mobOut.writeShort(2);
        mobOut.writeLong(2000L);
        mobOut.writeByte(0xFF);
        mobOut.writeByte(0x00);
        mobOut.flush();
        byte[] mobContainer = buildMaskContainer(DanmakuMaskParser.FORMAT_MOB, 0L, gzip(mobRaw.toByteArray()));
        DanmakuMaskParser.MaskHeader mobHdr = DanmakuMaskParser.parseHeader(mobContainer);
        assertNotNull(mobHdr);
        assertFalse(mobHdr.isWebSvg());
        List<DanmakuMaskParser.MaskFrame> mobFrames = DanmakuMaskParser.decodeSegment(mobContainer, mobHdr, 0);
        assertEquals(1, mobFrames.size());
        assertEquals(2000L, mobFrames.get(0).timeMs);

        // Malformed magic fails closed
        assertNull(DanmakuMaskParser.parseHeader("BAD!".getBytes(StandardCharsets.UTF_8)));

        // Preferences default OFF & container toggles cleanly
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            assertFalse(DanmakuMaskPreferences.isEnabled(activity));
            MaskedDanmakuContainer container = new MaskedDanmakuContainer(activity);
            assertFalse(container.isMaskActive());
            container.setMaskFrame(webFrames.get(0), new RectF(0, 0, 1280, 720));
            assertTrue(container.isMaskActive());
            container.clearMask();
            assertFalse(container.isMaskActive());
        }
    }

    private static byte[] gzip(byte[] raw) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(raw);
        }
        return out.toByteArray();
    }

    private static byte[] buildMaskContainer(int format, long startMs, byte[] gzSegment) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(out);
        dos.writeBytes("MASK");
        dos.writeInt(1);
        dos.writeInt(format);
        dos.writeInt(1); // 1 segment
        dos.writeLong(startMs);
        dos.writeLong(32L); // header 16 + 1*16 index
        dos.write(gzSegment);
        dos.flush();
        return out.toByteArray();
    }
}
