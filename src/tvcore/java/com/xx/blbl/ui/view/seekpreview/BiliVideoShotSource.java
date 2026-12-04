package com.xx.blbl.ui.view.seekpreview;

import com.xx.blbl.network.ApiService;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.VideoShotResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * {@link VideoShotSource} backed by the public Bilibili endpoints.
 *
 * <p>It deliberately does not reuse {@code NetworkManager}: previews are
 * anonymous, so this client carries no cookie jar, no auth interceptor and no
 * shared cache. Both the JSON call and the sprite downloads are HTTPS-only,
 * and failures are reported without the URL so logs cannot leak query data.</p>
 */
public final class BiliVideoShotSource implements VideoShotSource {

    private static final String BASE_URL = "https://api.bilibili.com/";
    private static final int TIMEOUT_SECONDS = 10;
    private static final int MAX_PAYLOAD_BYTES = 8 * 1024 * 1024;
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 12) BBLL/1.5.4";

    private final ApiService api;
    private final OkHttpClient client;

    /** The JSON/pvdata call of {@link #loadInfo}, cancellable from the UI thread. */
    private volatile retrofit2.Call<BaseResponse<VideoShotResponse>> apiCall;
    /** The sprite download of {@link #loadPage}, cancellable from the UI thread. */
    private volatile okhttp3.Call httpCall;
    /**
     * Bumped by {@link #cancel()}. A call that started under an older value is
     * stale and must not chain another download, even when the transport has
     * nothing left to abort (the window between the JSON call and pvdata).
     */
    private volatile long cancelEpoch;
    /** Set by {@link #close()}: this source never starts another download. */
    private volatile boolean closed;

    public BiliVideoShotSource() {
        this(defaultClient());
    }

    BiliVideoShotSource(OkHttpClient client) {
        if (client == null) {
            throw new NullPointerException("client");
        }
        this.client = client;
        this.api = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);
    }

    @Override
    public VideoShotInfo loadInfo(long aid, String bvid, long cid) throws IOException {
        long epoch = this.cancelEpoch;
        if (this.closed) {
            throw new IOException("video-shot source closed");
        }
        retrofit2.Call<BaseResponse<VideoShotResponse>> call = this.api
                .getVideoShot(Long.valueOf(aid),
                        bvid == null || bvid.isEmpty() ? null : bvid,
                        Long.valueOf(cid),
                        1);
        this.apiCall = call;
        Response<BaseResponse<VideoShotResponse>> response;
        try {
            response = call.execute();
        } finally {
            if (this.apiCall == call) {
                this.apiCall = null;
            }
        }
        if (!response.isSuccessful()) {
            throw new IOException("video-shot HTTP " + response.code());
        }
        BaseResponse<VideoShotResponse> body = response.body();
        if (body == null || body.getCode() != 0) {
            throw new IOException("video-shot request rejected");
        }
        VideoShotResponse data = body.getData();
        if (data == null) {
            throw new IOException("video-shot response without data");
        }
        String pvdataUrl = VideoShotInfo.httpsUrl(data.getPvdata());
        if (pvdataUrl == null) {
            throw new IOException("video-shot response without pvdata");
        }
        // Between the JSON call and this download no Call is left to abort, so
        // a cancel/close that landed in that window must stop the chain here.
        if (this.closed || this.cancelEpoch != epoch) {
            throw new IOException("video-shot request cancelled");
        }
        byte[] pvdata = loadPage(pvdataUrl, epoch);
        VideoShotInfo info = VideoShotInfo.from(data, pvdata);
        if (info == null) {
            throw new IOException("video-shot payload incomplete");
        }
        return info;
    }

    @Override
    public byte[] loadPage(String url) throws IOException {
        return loadPage(url, this.cancelEpoch);
    }

    /**
     * Downloads one resource unless {@code epoch} is already stale.
     *
     * <p>{@code loadInfo} passes the epoch it started with, so a cancel that
     * lands between the JSON answer and this call still stops the download.</p>
     */
    byte[] loadPage(String url, long epoch) throws IOException {
        if (this.closed) {
            throw new IOException("video-shot source closed");
        }
        HttpUrl parsed = HttpUrl.parse(url);
        if (parsed == null || !"https".equals(parsed.scheme())) {
            throw new IOException("refusing a non-https video-shot resource");
        }
        Request request = new Request.Builder()
                .url(parsed)
                .header("User-Agent", USER_AGENT)
                .build();
        okhttp3.Call call = this.client.newCall(request);
        this.httpCall = call;
        if (this.closed || this.cancelEpoch != epoch) {
            // The cancel may have run just before httpCall was visible to it.
            call.cancel();
            throw new IOException("video-shot resource cancelled");
        }
        try (okhttp3.Response response = call.execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("video-shot resource HTTP " + response.code());
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new IOException("video-shot resource without body");
            }
            int declared = (int) Math.min(body.contentLength(), MAX_PAYLOAD_BYTES + 1L);
            if (body.contentLength() > MAX_PAYLOAD_BYTES) {
                throw new IOException("video-shot resource too large");
            }
            try (InputStream input = body.byteStream()) {
                int initialSize = declared > 0 ? declared : 8192;
                ByteArrayOutputStream output = new ByteArrayOutputStream(initialSize);
                byte[] buffer = new byte[8192];
                int total = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_PAYLOAD_BYTES) {
                        throw new IOException("video-shot resource too large");
                    }
                    output.write(buffer, 0, read);
                }
                return output.toByteArray();
            }
        } finally {
            if (this.httpCall == call) {
                this.httpCall = null;
            }
        }
    }

    @Override
    public void cancel() {
        // Every call is abortable from any thread: cancelling the JSON call
        // also closes an in-flight pvdata download it started. The epoch bump
        // covers the moment when no Call exists to abort.
        this.cancelEpoch++;
        retrofit2.Call<BaseResponse<VideoShotResponse>> api = this.apiCall;
        if (api != null) {
            api.cancel();
        }
        okhttp3.Call http = this.httpCall;
        if (http != null) {
            http.cancel();
        }
    }

    @Override
    public void close() {
        this.closed = true;
        cancel();
        this.client.dispatcher().executorService().shutdown();
        this.client.connectionPool().evictAll();
    }

    private static OkHttpClient defaultClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();
    }
}
