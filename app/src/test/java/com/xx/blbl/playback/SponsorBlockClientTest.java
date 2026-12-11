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
    public void deadMirrorFailsOverAndAll404IsCached() throws Exception {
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
    public void requestCarriesCidAndValidEmptyArrayIsCached() throws Exception {
        final List<HttpUrl> requests = Collections.synchronizedList(new ArrayList<HttpUrl>());
        SponsorBlockClient.setClientForTesting(client(chain -> {
            requests.add(chain.request().url());
            return json(chain.request(), 200, "[]");
        }));

        assertTrue(fetch("BV1xx411c7mD", 123L, "https://custom.example").isEmpty());
        assertEquals(1, requests.size());
        assertEquals("123", requests.get(0).queryParameter("cid"));
        assertEquals("BV1xx411c7mD", requests.get(0).queryParameter("videoID"));

        int before = requests.size();
        assertTrue(fetch("BV1xx411c7mD", 123L, "https://custom.example").isEmpty());
        assertEquals("a valid empty array is an authoritative answer and is cached",
                before, requests.size());
    }

    @Test
    public void malformedJsonIsNotCachedAsAnEmptyAnswer() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setClientForTesting(client(chain -> {
            hosts.add(chain.request().url().host());
            return json(chain.request(), 200, "<html>not json</html>");
        }));

        assertTrue(fetch("BVbadJson", 321L, "https://custom.example").isEmpty());
        assertEquals(1, hosts.size());

        int before = hosts.size();
        assertTrue(fetch("BVbadJson", 321L, "https://custom.example").isEmpty());
        assertEquals("malformed JSON must never be cached as []",
                before + 1, hosts.size());
    }

    @Test
    public void single404KeepsProbingOtherMirrorsAndUsesLaterAnswer() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example", "https://mirror-two.example"));
        SponsorBlockClient.setClientForTesting(client(chain -> {
            String host = chain.request().url().host();
            hosts.add(host);
            if ("mirror-one.example".equals(host)) {
                return json(chain.request(), 404, "");
            }
            return json(chain.request(), 200, SEGMENTS_JSON);
        }));

        List<SkipSegment> result = fetch("BV1xx411c7mD", 123L, "");
        assertEquals(1, result.size());
        assertEquals(SkipSegment.Kind.SPONSOR, result.get(0).kind);
        assertEquals(Arrays.asList("mirror-one.example", "mirror-two.example"), hosts);
        assertEquals("https://mirror-two.example",
                SponsorBlockClient.preferredServerForTesting());
    }

    @Test
    public void serverErrorsAndBadJsonFailOverToNextMirror() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example",
                "https://mirror-two.example",
                "https://mirror-three.example"));
        SponsorBlockClient.setClientForTesting(client(chain -> {
            String host = chain.request().url().host();
            hosts.add(host);
            if ("mirror-one.example".equals(host)) {
                return json(chain.request(), 503, "unavailable");
            }
            if ("mirror-two.example".equals(host)) {
                return json(chain.request(), 200, "{\"unexpected\":\"object\"}");
            }
            return json(chain.request(), 200, SEGMENTS_JSON);
        }));

        List<SkipSegment> result = fetch("BV1xx411c7mD", 123L, "");
        assertEquals(1, result.size());
        assertEquals(Arrays.asList(
                "mirror-one.example", "mirror-two.example", "mirror-three.example"), hosts);
        assertEquals("https://mirror-three.example",
                SponsorBlockClient.preferredServerForTesting());
    }

    @Test
    public void allMirrors404IsCachedAsNoSegments() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example", "https://mirror-two.example"));
        SponsorBlockClient.setClientForTesting(client(chain -> {
            hosts.add(chain.request().url().host());
            return json(chain.request(), 404, "");
        }));

        assertTrue(fetch("BV404Only", 123L, "").isEmpty());
        assertEquals(Arrays.asList("mirror-one.example", "mirror-two.example"), hosts);
        assertEquals("https://mirror-two.example",
                SponsorBlockClient.preferredServerForTesting());

        int before = hosts.size();
        assertTrue(fetch("BV404Only", 123L, "").isEmpty());
        assertEquals("all-404 answer is cached", before, hosts.size());
    }

    @Test
    public void customServer404IsTerminalAndCached() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setMirrorsForTesting(
                Collections.singletonList("https://mirror-one.example"));
        SponsorBlockClient.setClientForTesting(client(chain -> {
            hosts.add(chain.request().url().host());
            return json(chain.request(), 404, "");
        }));

        assertTrue(fetch("BVcustom404", 123L, "https://custom.example").isEmpty());
        assertEquals(Collections.singletonList("custom.example"), hosts);

        int before = hosts.size();
        assertTrue(fetch("BVcustom404", 123L, "https://custom.example").isEmpty());
        assertEquals("custom-server 404 is cached", before, hosts.size());
    }

    @Test
    public void badJsonMakesAnOtherwiseAll404RoundUncacheable() throws Exception {
        final List<String> hosts = Collections.synchronizedList(new ArrayList<String>());
        SponsorBlockClient.setMirrorsForTesting(Arrays.asList(
                "https://mirror-one.example", "https://mirror-two.example"));
        SponsorBlockClient.setClientForTesting(client(chain -> {
            String host = chain.request().url().host();
            hosts.add(host);
            if ("mirror-one.example".equals(host)) {
                return json(chain.request(), 404, "");
            }
            return json(chain.request(), 200, "[\"truncated\"");
        }));

        assertTrue(fetch("BVmixedPayload", 789L, "").isEmpty());
        assertEquals(Arrays.asList("mirror-one.example", "mirror-two.example"), hosts);
        assertEquals("an untrustworthy round must not change the preference",
                "", SponsorBlockClient.preferredServerForTesting());

        int before = hosts.size();
        assertTrue(fetch("BVmixedPayload", 789L, "").isEmpty());
        assertEquals("a 404 plus junk JSON must not be cached as no segments",
                before + 2, hosts.size());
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
