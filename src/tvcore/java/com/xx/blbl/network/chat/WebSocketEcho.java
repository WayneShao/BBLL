package com.xx.blbl.network.chat;

import android.util.Log;
import com.google.gson.Gson;
import com.xx.blbl.model.dm.DmModel;
import com.xx.blbl.model.live.ChatAuthModel;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

/**
 * Live room chat client: performs the Bilibili WebSocket handshake, sends the
 * auth packet, keeps the connection alive with op-2 heartbeats and forwards
 * {@code DANMU_MSG} notifications as {@link DmModel} values.
 *
 * <p>Only public OkHttp 4.12 API is used ({@link OkHttpClient},
 * {@link Request}, {@link WebSocket}, {@link WebSocketListener}); frames are
 * decoded by {@link DanmakuCodec} and JSON by {@link DanmakuParser}.</p>
 */
public final class WebSocketEcho extends WebSocketListener {

    /** Receives decoded live danmaku. Called on the OkHttp reader thread. */
    public interface OnDanmakuListener {
        void onDanmaku(DmModel dmModel);
    }

    /**
     * Timer used for heartbeats. Kept as a seam so the socket logic can be
     * exercised without a real Android looper.
     */
    interface HeartbeatScheduler {
        void schedule(Runnable task, long delayMillis);

        void cancel(Runnable task);
    }

    private static final String TAG = "WebSocketEcho";

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/116.0.0.0 Safari/537.36";
    private static final String ORIGIN = "https://live.bilibili.com";

    /** Protocol heartbeat payload; the server expects this exact literal. */
    private static final String HEARTBEAT_PAYLOAD = "[object Object]";

    private static final long HEARTBEAT_INTERVAL_MILLIS = 30_000L;
    private static final long HEARTBEAT_INITIAL_DELAY_MILLIS = 100L;

    private final OkHttpClient client;
    private final HeartbeatScheduler scheduler;
    private final Gson gson = new Gson();
    private final DanmakuParser parser = new DanmakuParser();
    private final AtomicBoolean released = new AtomicBoolean();
    private final AtomicBoolean heartbeatRunning = new AtomicBoolean();
    private final Runnable heartbeatTask = new Runnable() {
        @Override
        public void run() {
            sendHeartbeat();
        }
    };

    /**
     * Package-private so offline checks can attach a recording socket; the
     * application always goes through {@link #build}.
     */
    volatile WebSocket webSocket;

    private volatile OnDanmakuListener listener;

    private String token = "";
    private long roomId;
    private long userId;

    WebSocketEcho(OkHttpClient client, HeartbeatScheduler scheduler) {
        this.client = client;
        this.scheduler = scheduler;
    }

    /**
     * Opens a chat connection.
     *
     * @param url     room WebSocket URL, typically {@code wss://...}
     * @param token   token from {@code getDanmuInfo}
     * @param roomId  live room id
     * @param userId  current user id, {@code 0} when signed out
     */
    public static WebSocketEcho build(String url, String token, Long roomId, Long userId) {
        WebSocketEcho echo = new WebSocketEcho(newChatClient(), new AndroidHeartbeatScheduler());
        echo.connect(url, token, roomId == null ? 0L : roomId, userId == null ? 0L : userId);
        return echo;
    }

    private static OkHttpClient newChatClient() {
        return new OkHttpClient.Builder()
                // A live socket is idle between heartbeats; no read timeout.
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(true)
                .build();
    }

    private void connect(String url, String token, long roomId, long userId) {
        configure(token, roomId, userId);

        Request request = new Request.Builder()
                .url(toHttpUrl(url))
                .header("User-Agent", USER_AGENT)
                .header("Origin", ORIGIN)
                .build();

        WebSocket socket = client.newWebSocket(request, this);
        this.webSocket = socket;
        if (released.get()) {
            socket.close(1000, "Goodbye");
        }
    }

    /** Records the auth parameters used by the op-7 packet. */
    void configure(String token, long roomId, long userId) {
        this.token = token == null ? "" : token;
        this.roomId = roomId;
        this.userId = userId;
    }

    /** OkHttp only accepts http/https URLs for WebSocket upgrades. */
    static String toHttpUrl(String url) {
        if (url == null) {
            throw new IllegalArgumentException("url == null");
        }
        if (url.regionMatches(true, 0, "wss:", 0, 4)) {
            return "https:" + url.substring(4);
        }
        if (url.regionMatches(true, 0, "ws:", 0, 3)) {
            return "http:" + url.substring(3);
        }
        return url;
    }

    @Override
    public void onOpen(WebSocket webSocket, Response response) {
        this.webSocket = webSocket;
        if (released.get()) {
            webSocket.close(1000, "Goodbye");
            return;
        }
        ChatAuthModel auth = new ChatAuthModel();
        auth.setRoomid(roomId);
        auth.setUid(userId);
        auth.setKey(token);
        webSocket.send(ByteString.of(DanmakuCodec.pack(gson.toJson(auth), DanmakuCodec.OP_AUTH)));
    }

    @Override
    public void onMessage(WebSocket webSocket, ByteString bytes) {
        handlePayloads(DanmakuCodec.unpack(bytes.toByteArray()));
    }

    @Override
    public void onMessage(WebSocket webSocket, String text) {
        handlePayload(text);
    }

    @Override
    public void onClosing(WebSocket webSocket, int code, String reason) {
        cancelHeartbeat();
        webSocket.close(1000, null);
    }

    @Override
    public void onFailure(WebSocket webSocket, Throwable throwable, Response response) {
        cancelHeartbeat();
        Log.w(TAG, "live chat socket failed", throwable);
    }

    private void handlePayloads(List<String> payloads) {
        for (String payload : payloads) {
            handlePayload(payload);
        }
    }

    private void handlePayload(String payload) {
        if (released.get()) {
            return;
        }
        try {
            if (parser.isAuthReply(payload)) {
                startHeartbeat();
                return;
            }
            for (DmModel model : parser.parse(payload)) {
                dispatch(model);
            }
        } catch (RuntimeException e) {
            // A single malformed notification must not fail the socket.
            Log.w(TAG, "unreadable live chat payload", e);
        }
    }

    private void startHeartbeat() {
        if (heartbeatRunning.compareAndSet(false, true)) {
            scheduler.schedule(heartbeatTask, HEARTBEAT_INITIAL_DELAY_MILLIS);
        }
    }

    private void cancelHeartbeat() {
        heartbeatRunning.set(false);
        scheduler.cancel(heartbeatTask);
    }

    private void sendHeartbeat() {
        if (released.get() || !heartbeatRunning.get()) {
            return;
        }
        WebSocket socket = webSocket;
        if (socket == null) {
            heartbeatRunning.set(false);
            return;
        }
        byte[] frame = DanmakuCodec.pack(HEARTBEAT_PAYLOAD, DanmakuCodec.OP_HEARTBEAT);
        if (socket.send(ByteString.of(frame))) {
            scheduler.schedule(heartbeatTask, HEARTBEAT_INTERVAL_MILLIS);
        } else {
            // The socket is closing or its send queue is full; stop pinging.
            heartbeatRunning.set(false);
        }
    }

    private void dispatch(DmModel model) {
        OnDanmakuListener current = listener;
        if (current == null) {
            return;
        }
        try {
            current.onDanmaku(model);
        } catch (RuntimeException e) {
            Log.w(TAG, "danmaku listener failed", e);
        }
    }

    /** Sets the danmaku listener. */
    public void setOnDanmakuListener(OnDanmakuListener listener) {
        this.listener = listener;
    }

    /** Stops the heartbeat, closes the socket and releases the client. Idempotent. */
    public void release() {
        if (!released.compareAndSet(false, true)) {
            return;
        }
        cancelHeartbeat();
        listener = null;

        WebSocket socket = webSocket;
        webSocket = null;
        if (socket != null) {
            socket.close(1000, "Goodbye");
        }
        client.dispatcher().executorService().shutdown();
        client.connectionPool().evictAll();
    }
}
