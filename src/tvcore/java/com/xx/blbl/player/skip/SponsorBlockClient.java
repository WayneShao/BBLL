package com.xx.blbl.player.skip;

import com.xx.blbl.BuildConfig;
import com.xx.blbl.playback.skip.SkipSegment;
import com.xx.blbl.player.skip.SkipSegmentParser;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Isolated, credential-free client for BilibiliSponsorBlock ({@code bsbsb.top}).
 *
 * <p>Uses its own {@link OkHttpClient} with no cookie jar so Bilibili session
 * cookies can never leave the device for a third-party host. Failures and 404
 * responses resolve silently as empty segment lists.</p>
 */
public final class SponsorBlockClient {

    public interface Listener {
        void onSegments(List<SkipSegment> segments);
    }

    private static final String ENDPOINT = "https://bsbsb.top/api/skipSegments";
    private static final String CATEGORIES_JSON =
            "[\"sponsor\",\"intro\",\"outro\",\"selfpromo\",\"interaction\"]";

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build();

    private SponsorBlockClient() {
    }

    public static Call fetch(String bvid, long cid, Listener listener) {
        if (bvid == null || bvid.trim().isEmpty() || listener == null) {
            if (listener != null) {
                listener.onSegments(Collections.emptyList());
            }
            return null;
        }
        HttpUrl base = HttpUrl.parse(ENDPOINT);
        if (base == null) {
            listener.onSegments(Collections.emptyList());
            return null;
        }
        HttpUrl.Builder urlBuilder = base.newBuilder()
                .addQueryParameter("videoID", bvid.trim())
                .addQueryParameter("categories", CATEGORIES_JSON);
        if (cid > 0L) {
            urlBuilder.addQueryParameter("cid", String.valueOf(cid));
        }
        Request request = new Request.Builder()
                .url(urlBuilder.build())
                .header("origin", "https://www.bilibili.com")
                .header("x-ext-version", "bbll-" + BuildConfig.VERSION_NAME)
                .get()
                .build();
        Call call = CLIENT.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                if (!c.isCanceled()) {
                    listener.onSegments(Collections.emptyList());
                }
            }

            @Override
            public void onResponse(Call c, Response response) {
                try (Response res = response) {
                    if (c.isCanceled()) {
                        return;
                    }
                    if (!res.isSuccessful()) {
                        listener.onSegments(Collections.emptyList());
                        return;
                    }
                    ResponseBody body = res.body();
                    String text = body != null ? body.string() : "";
                    listener.onSegments(SkipSegmentParser.fromSponsorBlockJson(text, cid));
                } catch (Exception ignored) {
                    if (!c.isCanceled()) {
                        listener.onSegments(Collections.emptyList());
                    }
                }
            }
        });
        return call;
    }
}
