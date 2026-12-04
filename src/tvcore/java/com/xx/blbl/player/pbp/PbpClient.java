package com.xx.blbl.player.pbp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xx.blbl.playback.pbp.PbpCurve;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSource;

/**
 * Isolated loader for Bilibili's PBP ("high energy") curve.
 *
 * <p>The request goes to the fixed HTTPS data host with a browser user agent
 * and a video referer. It uses its own {@link OkHttpClient} with no cookie jar
 * and no WBI signing, so account cookies never leave the device for this call
 * and a missing ticket cannot silently change the URL. Only the module whose
 * name is exactly {@code pbp} is read; {@code modules[0]}, {@code script_src}
 * and any script payload are ignored.</p>
 */
public final class PbpClient {

    public interface Listener {
        /** Receives the curve, or {@code null} when the payload is unusable. */
        void onCurve(PbpCurve curve);
    }

    private static final String ENDPOINT = "https://bvc.bilivideo.com/pbp/data";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";
    private static final String REFERER_PREFIX = "https://www.bilibili.com/video/";
    private static final double DEFAULT_STEP_SEC = 1.0;

    /** Hard cap on the response sample; a PBP payload is far smaller in practice. */
    private static final long MAX_BODY_BYTES = 1024L * 1024L;

    /** Refuse absurd {@code events.default} arrays before allocating a double[]. */
    private static final int MAX_DEFAULT_SAMPLES = 50_000;

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build();

    private PbpClient() {
    }

    /**
     * Starts the request. The returned call can be cancelled when the player
     * page goes away; the listener then receives nothing.
     */
    public static Call fetch(long aid, long cid, String bvid, long durationMs,
            int maxBuckets, Listener listener) {
        if (listener == null) {
            return null;
        }
        String videoId = bvid == null ? "" : bvid.trim();
        if (cid <= 0L || videoId.isEmpty()) {
            listener.onCurve(null);
            return null;
        }
        HttpUrl url = buildHttpUrl(aid, cid, videoId);
        if (url == null) {
            listener.onCurve(null);
            return null;
        }
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", REFERER_PREFIX + videoId)
                .header("Accept", "application/json, text/plain, */*")
                .get()
                .build();
        Call call = CLIENT.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call failed, IOException e) {
                if (!failed.isCanceled()) {
                    listener.onCurve(null);
                }
            }

            @Override
            public void onResponse(Call finished, Response response) {
                try (Response res = response) {
                    if (finished.isCanceled()) {
                        return;
                    }
                    if (!res.isSuccessful()) {
                        listener.onCurve(null);
                        return;
                    }
                    ResponseBody body = res.body();
                    String text = readBodyCapped(body);
                    if (text == null) {
                        listener.onCurve(null);
                        return;
                    }
                    listener.onCurve(parseJson(text, durationMs, maxBuckets));
                } catch (Exception ignored) {
                    if (!finished.isCanceled()) {
                        listener.onCurve(null);
                    }
                }
            }
        });
        return call;
    }

    /**
     * Reads the body incrementally and stops once {@link #MAX_BODY_BYTES} is
     * exceeded, instead of buffering an unbounded {@code body.string()}.
     *
     * @return the decoded text, or {@code null} when the body is too large
     */
    private static String readBodyCapped(ResponseBody body) throws IOException {
        if (body == null) {
            return "";
        }
        BufferedSource source = body.source();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        long total = 0L;
        int read;
        while ((read = source.read(chunk, 0, chunk.length)) != -1) {
            total += read;
            if (total > MAX_BODY_BYTES) {
                return null;
            }
            out.write(chunk, 0, read);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Fixed HTTPS URL, exposed for tests and for logging without secrets. */
    public static String buildUrl(long aid, long cid, String bvid) {
        HttpUrl url = buildHttpUrl(aid, cid, bvid == null ? "" : bvid.trim());
        return url == null ? null : url.toString();
    }

    private static HttpUrl buildHttpUrl(long aid, long cid, String bvid) {
        if (cid <= 0L || bvid == null || bvid.isEmpty()) {
            return null;
        }
        HttpUrl base = HttpUrl.parse(ENDPOINT);
        if (base == null) {
            return null;
        }
        return base.newBuilder()
                .addQueryParameter("aid", String.valueOf(Math.max(0L, aid)))
                .addQueryParameter("cid", String.valueOf(cid))
                .addQueryParameter("bvid", bvid)
                .addQueryParameter("r", "loader")
                .build();
    }

    /**
     * Parses a completed payload without touching the network. Returns
     * {@code null} for every malformed, empty or non-PBP response.
     */
    public static PbpCurve parseJson(String json, long durationMs, int maxBuckets) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (parsed == null || !parsed.isJsonObject()) {
                return null;
            }
            JsonArray modules = findModules(parsed.getAsJsonObject());
            if (modules == null) {
                return null;
            }
            for (JsonElement element : modules) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject module = element.getAsJsonObject();
                if (!"pbp".equals(optString(module, "name", ""))) {
                    continue;
                }
                JsonObject params = asObject(module.get("params"));
                JsonObject data = params == null ? null : asObject(params.get("data"));
                if (data == null) {
                    continue;
                }
                JsonObject events = asObject(data.get("events"));
                if (events == null) {
                    continue;
                }
                JsonArray defaults = asArray(events.get("default"));
                if (defaults == null || defaults.size() < 2
                        || defaults.size() > MAX_DEFAULT_SAMPLES) {
                    continue;
                }
                double[] samples = new double[defaults.size()];
                boolean numeric = true;
                for (int i = 0; i < defaults.size(); i++) {
                    JsonElement value = defaults.get(i);
                    if (value == null || !value.isJsonPrimitive()
                            || !value.getAsJsonPrimitive().isNumber()) {
                        numeric = false;
                        break;
                    }
                    samples[i] = value.getAsDouble();
                }
                if (!numeric) {
                    continue;
                }
                double stepSec = optDouble(data, "step_sec",
                        optDouble(params, "step_sec",
                                optDouble(events, "step_sec", DEFAULT_STEP_SEC)));
                return PbpCurve.fromEvents(samples, stepSec, durationMs, maxBuckets);
            }
            return null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static JsonArray findModules(JsonObject root) {
        JsonArray modules = asArray(root.get("modules"));
        if (modules != null) {
            return modules;
        }
        // Some deployments nest the module list under `data`; the selection
        // rule stays the same (name == "pbp"), never the first element.
        JsonObject data = asObject(root.get("data"));
        return data == null ? null : asArray(data.get("modules"));
    }

    private static JsonObject asObject(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonArray asArray(JsonElement element) {
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
    }

    private static String optString(JsonObject object, String key, String fallback) {
        if (object == null || !object.has(key)) {
            return fallback;
        }
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsString();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static double optDouble(JsonObject object, String key, double fallback) {
        if (object == null || !object.has(key)) {
            return fallback;
        }
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsDouble();
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
