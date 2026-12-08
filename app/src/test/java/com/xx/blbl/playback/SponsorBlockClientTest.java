package com.xx.blbl.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.xx.blbl.player.skip.SponsorBlockClient;
import com.xx.blbl.playback.skip.SkipSegment;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Mirror failover, custom-server exclusivity and bounded caching for the
 * 「小电视空降助手」 client. Exercises the real asynchronous call chain against
 * an in-process {@link Interceptor} so no socket is ever opened.
 */
public class SponsorBlockClientTest {

    private static final String SEGMENTS_JSON =
            "[{\"videoID\":\"BV1xx411c7mD\",\"cid\":\"123\",\"category\":\"sponsor\","
                    + "\"actionType\":\"skip\",\"segment\":[1.0,5.0],\"UUID\":\"u-1\"}]";

    @Before
    public void setUp() {
        SponsorBlockClient.resetForTesting();
    }

    @After
    public void tearDown() {
        SponsorBlockClient.resetForTesting();
    }

    @Test
    public void normalizeServerUrlAcceptsAndRejects() {
        assertNull("null is an invalid value", SponsorBlockClient.normalizeServerUrl(null));
        assertEquals("", SponsorBlockClient.normalizeServerUrl(""));
        assertEquals("", SponsorBlockClient.normalizeServerUrl("   "));

        assertEquals("https://bsb.example",
                SponsorBlockClient.normalizeServerUrl(" https://bsb.example/// "));
        assertEquals("http://1.2.3.4:8080/sub",
                SponsorBlockClient.normalizeServerUrl("http://1.2.3.4:8080/sub"));

        assertNull(SponsorBlockClient.normalizeServerUrl("ftp://bsb.example"));
        assertNull(SponsorBlockClient.normalizeServerUrl("bsb.example"));
        assertNull(SponsorBlockClient.normalizeServerUrl("https://bs b.example"));
        assertNull(SponsorBlockClient.normalizeServerUrl("https://bsb.example\\path"));
        assertNull(SponsorBlockClient.normalizeServerUrl("https://user@bsb.example"));
        assertNull(SponsorBlockClient.normalizeServerUrl("https://bsb.example?x=1"));
        assertNull(SponsorBlockClient.normalizeServerUrl("https://bsb.example#frag"));
        assertNull(SponsorBlockClient.normalizeServerUrl("https://"));
    }

    @Test
    public void customServerIsQueriedExclusivelyAndAnswersAreCached() throws Exception {
        final List<HttpUrl> requests = Collections.synchronizedList(new ArrayList<HttpUrl>());
        SponsorBlockClient.setClientForTesting(client(chain -> {
            HttpUrl url = chain.request().url();
            requests.add(url);
            if (!"custom.example".equals(url.host())) {
                throw new IOException("built-in mirror must not be contacted for a custom server");
            }
            return json(chain.request(), 200, SEGMENTS_JSON);
        }));
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example", "https://mirror-two.example"));

        List<SkipSegment> first = fetch("BV1xx411c7mD", 123L, "https://custom.example/");
        assertEquals(1, first.size());
        assertEquals(SkipSegment.Kind.SPONSOR, first.get(0).kind);

        assertEquals(1, requests.size());
        HttpUrl sent = requests.get(0);
        assertEquals("custom.example", sent.host());
        assertEquals("/api/skipSegments", sent.encodedPath());
        assertEquals("BV1xx411c7mD", sent.queryParameter("videoID"));

        int before = requests.size();
        List<SkipSegment> second = fetch("BV1xx411c7mD", 123L, "https://custom.example");
        assertEquals(1, second.size());
        assertEquals("cache hit must not hit the network", before, requests.size());
    }

    @Test
    public void deadMirrorFailsOverAnd404IsTerminalAndCached() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example", "https://mirror-two.example"));
        SponsorBlockClient.setClientForTesting(client(chain -> {
            String host = chain.request().url().host();
            hosts.add(host);
            if ("mirror-one.example".equals(host)) {
                throw new IOException("simulated timeout");
            }
            return json(chain.request(), 404, "");
        }));

        List<SkipSegment> result = fetch("BV1xx411c7mD", 123L, "");
        assertTrue(result.isEmpty());
        assertEquals(Arrays.asList("mirror-one.example", "mirror-two.example"), hosts);
        assertEquals("https://mirror-two.example",
                SponsorBlockClient.preferredServerForTesting());

        int before = hosts.size();
        List<SkipSegment> cached = fetch("BV1xx411c7mD", 123L, "");
        assertTrue(cached.isEmpty());
        assertEquals("a cached 404 must not hit the network", before, hosts.size());
    }

    @Test
    public void allMirrorsFailingLeavesPreviousPreferenceIntact() throws Exception {
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example", "https://mirror-two.example"));
        SponsorBlockClient.setClientForTesting(
                client(chain -> json(chain.request(), 200, SEGMENTS_JSON)));

        assertEquals(1, fetch("BV1xx411c7mD", 123L, "").size());
        assertEquals("https://mirror-one.example",
                SponsorBlockClient.preferredServerForTesting());

        SponsorBlockClient.setClientForTesting(client(chain -> {
            throw new IOException("every mirror is down");
        }));

        assertTrue(fetch("BVsecond", 456L, "").isEmpty());
        assertEquals("failed calls must not change the preference",
                "https://mirror-one.example", SponsorBlockClient.preferredServerForTesting());
    }

    // ---- helpers ----------------------------------------------------------

    private static OkHttpClient client(Interceptor interceptor) {
        return new OkHttpClient.Builder()
                .addInterceptor(interceptor)
                .retryOnConnectionFailure(false)
                .build();
    }

    private static Response json(okhttp3.Request request, int code, String body) {
        ResponseBody responseBody = ResponseBody.create(
                body == null ? "" : body, MediaType.get("application/json"));
        return new Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(code == 200 || code == 404 ? "OK" : "ERR")
                .body(responseBody)
                .build();
    }

    private static List<SkipSegment> fetch(String bvid, long cid, String serverUrl)
            throws InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<List<SkipSegment>> answer = new AtomicReference<>();
        SponsorBlockClient.fetch(bvid, cid, serverUrl, segments -> {
            answer.set(segments);
            latch.countDown();
        });
        assertTrue("callback timed out", latch.await(5, TimeUnit.SECONDS));
        return answer.get();
    }
}
