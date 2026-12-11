package com.xx.blbl.player.skip;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.xx.blbl.playback.skip.SkipSegment;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Isolated, credential-free client for the multi-mirror 「小电视空降助手」
 * (BilibiliSponsorBlock compatible) skip-segment API.
 *
 * <p>Uses its own {@link OkHttpClient} with no cookie jar so Bilibili session
 * cookies can never leave the device for a third-party host. A user-configured
 * server URL is queried exclusively ({@code <base>/api/skipSegments}) and never
 * mixed with the built-in mirrors. In the default multi-mirror mode a single
 * 404 only means that one mirror has no segments, so the remaining mirrors are
 * still probed; a custom single server answers 404 terminally. Malformed or
 * truncated JSON, non-array JSON, HTTP 5xx and network failures fail over but
 * are never cached as an empty answer. Only a valid JSON array (including
 * {@code []}) or a definitive 404 is cached. The last mirror that answered
 * becomes the preferred one for later calls; failed calls never change the
 * preference.</p>
 *
 * <p>Answers are cached in a small bounded LRU keyed by the selected server
 * mode, the video BV and the CID.</p>
 */
public final class SponsorBlockClient {

    public interface Listener {
        void onSegments(List<SkipSegment> segments);
    }

    /** Cancellable handle for an in-flight request chain. */
    public interface RequestHandle {
        void cancel();

        boolean isCanceled();
    }

    /** Built-in mirrors, in priority order. */
    public static final List<String> DEFAULT_MIRRORS = Collections.unmodifiableList(Arrays.asList(
            "https://bsb.prts.cc",
            "https://bsb.mugendaimewtype.com",
            "https://bsb.nkbe.top"));

    private static final String SEGMENTS_PATH = "/api/skipSegments";
    private static final String CATEGORIES_JSON =
            "[\"sponsor\",\"intro\",\"outro\",\"selfpromo\",\"interaction\"]";
    private static final int MAX_CACHE_ENTRIES = 64;

    private static volatile OkHttpClient client = defaultClient();
    private static volatile List<String> mirrors = DEFAULT_MIRRORS;
    /** Last server that answered; {@code ""} means "no preference yet". */
    private static volatile String preferredServer = "";

    private static final Map<String, List<SkipSegment>> CACHE =
            new LinkedHashMap<String, List<SkipSegment>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<SkipSegment>> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            };

    private static final RequestHandle DONE = new RequestHandle() {
        @Override
        public void cancel() {
        }

        @Override
        public boolean isCanceled() {
            return true;
        }
    };

    private SponsorBlockClient() {
    }

    private static OkHttpClient defaultClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build();
    }

    /**
     * Validates and normalizes a user-supplied server base URL.
     *
     * @return {@code ""} when the value means "use the built-in mirrors",
     *         the normalized base URL (no trailing slash) when valid, or
     *         {@code null} when the value must be rejected.
     */
    public static String normalizeServerUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return "";
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isWhitespace(c) || c == '\\') {
                return null;
            }
        }
        if (value.indexOf('@') >= 0 || value.indexOf('?') >= 0 || value.indexOf('#') >= 0) {
            return null;
        }
        String lower = value.toLowerCase(java.util.Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return null;
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        HttpUrl parsed = HttpUrl.parse(value);
        if (parsed == null || parsed.host() == null || parsed.host().isEmpty()) {
            return null;
        }
        return value;
    }

    /**
     * Fetches skip segments for a UGC video.
     *
     * @param serverUrl raw preference value; {@code null}/invalid values fall
     *                  back to the built-in mirrors.
     */
    public static RequestHandle fetch(String bvid, long cid, String serverUrl, Listener listener) {
        if (bvid == null || bvid.isEmpty() || cid <= 0L) {
            deliver(listener, Collections.<SkipSegment>emptyList());
            return DONE;
        }
        String normalized = normalizeServerUrl(serverUrl);
        if (normalized == null) {
            normalized = "";
        }
        String cacheKey = normalized + "|" + bvid + "|" + cid;
        List<SkipSegment> cached = cacheGet(cacheKey);
        if (cached != null) {
            deliver(listener, cached);
            return DONE;
        }
        List<String> hosts;
        if (normalized.isEmpty()) {
            hosts = orderedMirrors();
        } else {
            hosts = Collections.singletonList(normalized);
        }
        if (hosts.isEmpty()) {
            deliver(listener, Collections.<SkipSegment>emptyList());
            return DONE;
        }
        return new CallChain(bvid, cid, normalized.isEmpty(), cacheKey, hosts, listener).start();
    }

    /** Compatibility overload that always uses the built-in mirrors. */
    public static RequestHandle fetch(String bvid, long cid, Listener listener) {
        return fetch(bvid, cid, "", listener);
    }

    private static List<String> orderedMirrors() {
        List<String> base = new ArrayList<>(mirrors);
        if (base.isEmpty()) {
            return base;
        }
        String preferred = preferredServer;
        if (!preferred.isEmpty()) {
            int index = base.indexOf(preferred);
            if (index > 0) {
                base.add(0, base.remove(index));
            }
        }
        return base;
    }

    private static Request buildRequest(String base, String bvid, long cid) {
        HttpUrl url = HttpUrl.parse(base + SEGMENTS_PATH);
        if (url == null) {
            return null;
        }
        HttpUrl.Builder builder = url.newBuilder()
                .addQueryParameter("videoID", bvid)
                .addQueryParameter("categories", CATEGORIES_JSON);
        if (cid > 0L) {
            // Multi-P content shares one BV id; the CID pins the exact part.
            builder.addQueryParameter("cid", Long.toString(cid));
        }
        HttpUrl full = builder.build();
        return new Request.Builder()
                .url(full)
                .header("Accept", "application/json")
                .get()
                .build();
    }

    private static void deliver(Listener listener, List<SkipSegment> segments) {
        if (listener != null) {
            listener.onSegments(segments == null
                    ? Collections.<SkipSegment>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(segments)));
        }
    }

    private static synchronized List<SkipSegment> cacheGet(String key) {
        return CACHE.get(key);
    }

    private static synchronized void cachePut(String key, List<SkipSegment> segments) {
        CACHE.put(key, Collections.unmodifiableList(new ArrayList<>(segments)));
    }

    /** Drops every cached answer (used by settings changes and tests). */
    public static synchronized void clearCache() {
        CACHE.clear();
    }

    private static final class CallChain implements RequestHandle {

        private final String bvid;
        private final long cid;
        private final boolean useMirrors;
        private final String cacheKey;
        private final List<String> hosts;
        private final Listener listener;
        private final AtomicBoolean canceled = new AtomicBoolean(false);
        private final AtomicReference<Call> inFlight = new AtomicReference<>();
        private boolean sawNotFound;
        private boolean sawInvalidPayload;
        private String lastNotFoundHost;

        CallChain(String bvid, long cid, boolean useMirrors, String cacheKey,
                  List<String> hosts, Listener listener) {
            this.bvid = bvid;
            this.cid = cid;
            this.useMirrors = useMirrors;
            this.cacheKey = cacheKey;
            this.hosts = hosts;
            this.listener = listener;
        }

        RequestHandle start() {
            attempt(0);
            return this;
        }

        @Override
        public void cancel() {
            if (canceled.compareAndSet(false, true)) {
                Call call = inFlight.getAndSet(null);
                if (call != null) {
                    call.cancel();
                }
            }
        }

        @Override
        public boolean isCanceled() {
            return canceled.get();
        }

        private void attempt(int index) {
            if (isCanceled()) {
                return;
            }
            if (index >= hosts.size()) {
                finishExhausted();
                return;
            }
            Request request = buildRequest(hosts.get(index), bvid, cid);
            if (request == null) {
                // A malformed base URL can only come from configuration; treat
                // it like a transport failure and move on.
                attempt(index + 1);
                return;
            }
            Call call = client.newCall(request);
            inFlight.set(call);
            call.enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    if (isCanceled()) {
                        return;
                    }
                    attempt(index + 1);
                }

                @Override
                public void onResponse(Call call, Response response) {
                    if (isCanceled()) {
                        response.close();
                        return;
                    }
                    try {
                        int code = response.code();
                        if (code == 404) {
                            // One mirror may simply not carry this video. Keep
                            // probing the other mirrors instead of treating the
                            // first 404 as the final answer.
                            sawNotFound = true;
                            lastNotFoundHost = hosts.get(index);
                            attempt(index + 1);
                            return;
                        }
                        if (code < 200 || code >= 300) {
                            attempt(index + 1);
                            return;
                        }
                        ResponseBody body = response.body();
                        String text = body != null ? body.string() : "";
                        List<SkipSegment> segments = parseValidSegments(text, cid);
                        if (segments == null) {
                            // Bad/truncated/non-array JSON is a transport
                            // failure, not an authoritative empty answer.
                            sawInvalidPayload = true;
                            attempt(index + 1);
                            return;
                        }
                        answerSuccess(hosts.get(index), segments);
                    } catch (IOException | RuntimeException e) {
                        attempt(index + 1);
                    } finally {
                        response.close();
                    }
                }
            });
        }

        private void answerSuccess(String host, List<SkipSegment> segments) {
            if (isCanceled()) {
                return;
            }
            cachePut(cacheKey, segments);
            if (useMirrors) {
                preferredServer = host;
            }
            finish(segments);
        }

        /**
         * Terminal disposition when no mirror produced a valid JSON array.
         * A definitive 404 from at least one mirror means "no segments"; it is
         * cached unless a malformed 2xx response made the round untrustworthy.
         */
        private void finishExhausted() {
            if (isCanceled()) {
                return;
            }
            if (sawNotFound && !sawInvalidPayload) {
                cachePut(cacheKey, Collections.<SkipSegment>emptyList());
                if (useMirrors && lastNotFoundHost != null) {
                    preferredServer = lastNotFoundHost;
                }
            }
            finish(Collections.<SkipSegment>emptyList());
        }

        /**
         * Returns {@code null} when {@code text} is not a valid JSON array.
         * A valid (possibly empty) array is filtered by the shared parser so
         * the existing multi-P CID and time-slice validation is preserved.
         */
        private static List<SkipSegment> parseValidSegments(String text, long cid) {
            if (text == null) {
                return null;
            }
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            try {
                JsonElement root = JsonParser.parseString(trimmed);
                if (root == null || !root.isJsonArray()) {
                    return null;
                }
            } catch (RuntimeException e) {
                return null;
            }
            return SkipSegmentParser.fromSponsorBlockJson(trimmed, cid);
        }

        private void finish(List<SkipSegment> segments) {
            inFlight.set(null);
            deliver(listener, segments);
        }
    }

    // ---- test hooks -------------------------------------------------------

    /** Replaces the OkHttp client used for the next calls (tests only). */
    public static void setClientForTesting(OkHttpClient testClient) {
        client = testClient != null ? testClient : defaultClient();
    }

    /** Replaces the built-in mirror list (tests only). */
    public static void setMirrorsForTesting(List<String> testMirrors) {
        mirrors = (testMirrors == null || testMirrors.isEmpty())
                ? DEFAULT_MIRRORS
                : Collections.unmodifiableList(new ArrayList<>(testMirrors));
    }

    /** Server currently preferred for new calls (tests only). */
    public static String preferredServerForTesting() {
        return preferredServer;
    }

    /** Restores every piece of process-wide state (tests only). */
    public static void resetForTesting() {
        client = defaultClient();
        mirrors = DEFAULT_MIRRORS;
        preferredServer = "";
        clearCache();
    }
}
