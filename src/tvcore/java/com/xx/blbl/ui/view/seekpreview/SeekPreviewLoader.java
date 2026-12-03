package com.xx.blbl.ui.view.seekpreview;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapRegionDecoder;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;

/**
 * Loads seek preview thumbnails on one background thread.
 *
 * <p>Design constraints:</p>
 * <ul>
 *     <li>one worker and one HTTP call at a time, so scrubbing never opens a
 *     second decoder or a burst of parallel downloads;</li>
 *     <li>only the newest target survives: a pending demand is replaced, and a
 *     result is posted only when its generation/sequence is still current;</li>
 *     <li>each page is downloaded once and each decoded tile is cached under a
 *     byte budget, so dragging inside one page stays local;</li>
 *     <li>a media change cleans all state and bumps the generation, so a late
 *     page from the previous episode can never surface.</li>
 * </ul>
 */
public final class SeekPreviewLoader {

    public interface Listener {
        void onPreviewLoaded(Bitmap bitmap, int seconds);

        void onPreviewUnavailable(int seconds);
    }

    private static final long DEFAULT_CACHE_BYTES = 4L * 1024 * 1024;
    private static final int MAX_TILE_WIDTH = 320;
    private static final int MAX_TILE_HEIGHT = 180;
    /** Hard cap for either decoded tile side, whatever the sprite aspect is. */
    private static final int MAX_DECODED_TILE_SIDE = 640;
    /** A tile that collapses below this on a side is not a usable preview. */
    private static final int MIN_DECODED_TILE_SIDE = 8;

    private final Object lock = new Object();
    private final SeekPreviewPolicy policy = new SeekPreviewPolicy();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final VideoShotSource source;
    private final ByteBudgetCache<String, Bitmap> cache;

    private Listener listener;
    private Media media;
    private VideoShotInfo info;
    private boolean infoFailed;
    private String pageUrl;
    private byte[] pageBytes;
    private SeekPreviewRequest pending;
    /**
     * Incremented whenever the request in flight stops being wanted (media
     * change, scrub stop, teardown). A network answer that carries an older
     * token is discarded without touching caches or reporting a failure.
     */
    private long networkToken;
    private boolean quit;
    private Thread worker;

    public SeekPreviewLoader(VideoShotSource source) {
        this(source, DEFAULT_CACHE_BYTES);
    }

    SeekPreviewLoader(VideoShotSource source, long cacheBytes) {
        if (source == null) {
            throw new NullPointerException("source");
        }
        this.source = source;
        this.cache = new ByteBudgetCache<>(cacheBytes, new ByteBudgetCache.SizeOf<Bitmap>() {
            @Override
            public int sizeOf(Bitmap value) {
                return value.getByteCount();
            }
        });
    }

    public void setListener(Listener listener) {
        synchronized (this.lock) {
            this.listener = listener;
        }
    }

    /** Whether a video part is currently bound, i.e. scrubbing should ask for previews. */
    public boolean hasMedia() {
        synchronized (this.lock) {
            return this.media != null && !this.quit;
        }
    }

    /** Whether this loader is already bound to exactly this video part. */
    public boolean isSameMedia(long aid, String bvid, long cid) {
        String normalizedBvid = bvid == null || bvid.isEmpty() ? null : bvid;
        synchronized (this.lock) {
            return this.media != null
                    && this.media.matches(aid, normalizedBvid, cid)
                    && !this.quit;
        }
    }

    /**
     * Binds the preview to one video part. Repeated calls for the same part
     * (quality changes re-run the play-info path) keep the cache.
     */
    public void setMedia(long aid, String bvid, long cid) {
        String normalizedBvid = bvid == null || bvid.isEmpty() ? null : bvid;
        synchronized (this.lock) {
            if (this.quit) {
                return;
            }
            if (this.media != null && this.media.matches(aid, normalizedBvid, cid)) {
                return;
            }
            this.policy.newGeneration();
            this.networkToken++;
            this.media = new Media(aid, normalizedBvid, cid);
            resetMediaStateLocked();
        }
        // Outside the lock: abort the previous part's JSON/page download so the
        // single worker cannot stay blocked on an episode that left the screen.
        this.source.cancel();
        ensureWorker();
    }

    /** Drops the current media and every queued or cached result. */
    public void clearMedia() {
        synchronized (this.lock) {
            this.policy.newGeneration();
            this.networkToken++;
            this.media = null;
            resetMediaStateLocked();
        }
        this.source.cancel();
    }

    /** Requests the preview closest to {@code seconds}; replaces any pending one. */
    public void request(int seconds) {
        if (seconds < 0) {
            return;
        }
        synchronized (this.lock) {
            if (this.media == null || this.quit) {
                return;
            }
            this.pending = this.policy.request(seconds);
            this.lock.notifyAll();
        }
        ensureWorker();
    }

    /**
     * Drops queued work without touching the caches and aborts the download in
     * flight: the user stopped scrubbing, so nothing is waiting for that page.
     *
     * <p>The token bump also invalidates main-thread answers that were already
     * posted but not yet run, so a stop followed by a new drag to the same
     * second cannot replay the previous answer.</p>
     */
    public void cancelPending() {
        synchronized (this.lock) {
            this.pending = null;
            this.networkToken++;
        }
        this.source.cancel();
    }

    /**
     * Stops the worker for good: queued work and the download in flight are
     * aborted, and the transport is closed so a released view leaves no second
     * loader (or socket) behind. A later preview needs a new loader.
     */
    public void shutdown() {
        Thread toJoin;
        synchronized (this.lock) {
            this.quit = true;
            this.networkToken++;
            this.pending = null;
            toJoin = this.worker;
            this.worker = null;
            this.lock.notifyAll();
        }
        this.source.cancel();
        if (toJoin != null && toJoin != Thread.currentThread()) {
            toJoin.interrupt();
        }
        this.source.close();
    }

    private void resetMediaStateLocked() {
        this.info = null;
        this.infoFailed = false;
        this.pageUrl = null;
        this.pageBytes = null;
        this.pending = null;
        this.cache.clear();
    }

    private void ensureWorker() {
        synchronized (this.lock) {
            if (this.worker != null || this.quit) {
                return;
            }
            Thread thread = new Thread(this::runWorker, "bbll-seek-preview");
            thread.setDaemon(true);
            this.worker = thread;
            thread.start();
        }
    }

    private void runWorker() {
        Thread self = Thread.currentThread();
        while (true) {
            SeekPreviewRequest request;
            synchronized (this.lock) {
                while (!this.quit && this.pending == null) {
                    if (this.worker != self) {
                        // shutdown() replaced or dropped this worker.
                        return;
                    }
                    try {
                        this.lock.wait();
                    } catch (InterruptedException error) {
                        if (this.quit) {
                            return;
                        }
                    }
                }
                if (this.quit || this.worker != self) {
                    return;
                }
                request = this.pending;
                this.pending = null;
            }
            try {
                process(request);
            } catch (RuntimeException error) {
                postUnavailable(request);
            }
        }
    }

    private void process(SeekPreviewRequest request) {
        Media mediaSnapshot;
        VideoShotInfo infoSnapshot;
        boolean failed;
        long token;
        synchronized (this.lock) {
            if (this.quit || !this.policy.isCurrent(request)) {
                return;
            }
            mediaSnapshot = this.media;
            infoSnapshot = this.info;
            failed = this.infoFailed;
            token = this.networkToken;
        }
        if (mediaSnapshot == null) {
            postUnavailable(request);
            return;
        }
        if (infoSnapshot == null && failed) {
            postUnavailable(request);
            return;
        }
        if (infoSnapshot == null) {
            VideoShotInfo loaded;
            try {
                loaded = this.source.loadInfo(mediaSnapshot.aid, mediaSnapshot.bvid, mediaSnapshot.cid);
            } catch (IOException | RuntimeException error) {
                loaded = null;
            }
            if (loaded == null) {
                // An aborted call (episode/quality switch, scrub stop, teardown)
                // must not poison the media as "no previews available".
                if (!wanted(token, mediaSnapshot, request)) {
                    return;
                }
                synchronized (this.lock) {
                    if (this.policy.isCurrent(request) && this.media == mediaSnapshot) {
                        this.infoFailed = true;
                    }
                }
                postUnavailable(request);
                return;
            }
            if (!wanted(token, mediaSnapshot, request)) {
                return;
            }
            infoSnapshot = loaded;
            synchronized (this.lock) {
                if (this.quit || this.media != mediaSnapshot) {
                    return;
                }
                this.info = infoSnapshot;
                this.infoFailed = false;
            }
        }

        int index = infoSnapshot.timeline().indexAt(request.seconds());
        if (index < 0) {
            postUnavailable(request);
            return;
        }
        VideoShotGrid grid = infoSnapshot.grid();
        int page = grid.pageOf(index);
        int slot = grid.slotOf(index);
        String url = infoSnapshot.pageUrl(page);
        if (slot < 0 || url == null) {
            postUnavailable(request);
            return;
        }
        String cacheKey = url + '#' + slot;
        Bitmap bitmap;
        synchronized (this.lock) {
            bitmap = this.cache.get(cacheKey);
        }
        if (bitmap == null) {
            if (!wanted(token, mediaSnapshot, request)) {
                return;
            }
            byte[] bytes;
            synchronized (this.lock) {
                bytes = url.equals(this.pageUrl) ? this.pageBytes : null;
            }
            if (bytes == null) {
                try {
                    bytes = this.source.loadPage(url);
                } catch (IOException | RuntimeException error) {
                    if (wanted(token, mediaSnapshot, request)) {
                        postUnavailable(request);
                    }
                    return;
                }
                if (bytes == null) {
                    if (wanted(token, mediaSnapshot, request)) {
                        postUnavailable(request);
                    }
                    return;
                }
                synchronized (this.lock) {
                    if (this.media == mediaSnapshot) {
                        this.pageUrl = url;
                        this.pageBytes = bytes;
                    }
                }
            }
            if (!wanted(token, mediaSnapshot, request)) {
                return;
            }
            bitmap = decodeTile(bytes, grid, slot);
            if (bitmap == null) {
                postUnavailable(request);
                return;
            }
            synchronized (this.lock) {
                if (!this.quit && this.media == mediaSnapshot) {
                    this.cache.put(cacheKey, bitmap);
                }
            }
        }
        postLoaded(request, bitmap);
    }

    /** Whether the answer that just arrived belongs to a request still wanted. */
    private boolean wanted(long token, Media mediaSnapshot, SeekPreviewRequest request) {
        synchronized (this.lock) {
            return this.networkToken == token
                    && !this.quit
                    && this.media == mediaSnapshot
                    && this.policy.isCurrent(request);
        }
    }

    private void postLoaded(final SeekPreviewRequest request, final Bitmap bitmap) {
        final long token = tokenNow();
        this.mainHandler.post(new Runnable() {
            @Override
            public void run() {
                Listener current;
                synchronized (SeekPreviewLoader.this.lock) {
                    if (SeekPreviewLoader.this.quit
                            || SeekPreviewLoader.this.networkToken != token
                            || !SeekPreviewLoader.this.policy.isCurrent(request)) {
                        return;
                    }
                    current = SeekPreviewLoader.this.listener;
                }
                if (current != null) {
                    current.onPreviewLoaded(bitmap, request.seconds());
                }
            }
        });
    }

    private void postUnavailable(final SeekPreviewRequest request) {
        final long token = tokenNow();
        this.mainHandler.post(new Runnable() {
            @Override
            public void run() {
                Listener current;
                synchronized (SeekPreviewLoader.this.lock) {
                    if (SeekPreviewLoader.this.quit
                            || SeekPreviewLoader.this.networkToken != token
                            || !SeekPreviewLoader.this.policy.isCurrent(request)) {
                        return;
                    }
                    current = SeekPreviewLoader.this.listener;
                }
                if (current != null) {
                    current.onPreviewUnavailable(request.seconds());
                }
            }
        });
    }

    /** Token a posted answer belongs to; see {@link #networkToken}. */
    private long tokenNow() {
        synchronized (this.lock) {
            return this.networkToken;
        }
    }

    /**
     * Decodes one sprite tile.
     *
     * <p>Sprite pages come from the network, so the decoded bitmap is bounded
     * on both axes: an ultra-wide or ultra-tall page cannot allocate a
     * full-size tile. With {@link #MAX_DECODED_TILE_SIDE} and RGB_565 the worst
     * case is about 800 KB per tile. A tile that shrinks below
     * {@link #MIN_DECODED_TILE_SIDE} after sampling is rejected instead of
     * being shown as a smear.</p>
     */
    static Bitmap decodeTile(byte[] bytes, VideoShotGrid grid, int slot) {
        if (bytes == null || grid == null || !grid.isValid() || slot < 0 || slot >= grid.tilesPerPage()) {
            return null;
        }
        BitmapRegionDecoder decoder = null;
        try {
            decoder = BitmapRegionDecoder.newInstance(bytes, 0, bytes.length, false);
            int width = decoder.getWidth();
            int height = decoder.getHeight();
            int tileWidth = width / grid.columns();
            int tileHeight = height / grid.rows();
            if (tileWidth <= 0 || tileHeight <= 0) {
                return null;
            }
            int column = grid.columnOf(slot);
            int row = grid.rowOf(slot);
            if (column < 0 || row < 0) {
                return null;
            }
            int sample = sampleFor(tileWidth, tileHeight);
            if (tileWidth / sample < MIN_DECODED_TILE_SIDE
                    || tileHeight / sample < MIN_DECODED_TILE_SIDE) {
                return null;
            }
            Rect region = new Rect(
                    column * tileWidth,
                    row * tileHeight,
                    (column + 1) * tileWidth,
                    (row + 1) * tileHeight);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            options.inSampleSize = sample;
            return decoder.decodeRegion(region, options);
        } catch (IOException | RuntimeException error) {
            return null;
        } finally {
            if (decoder != null) {
                decoder.recycle();
            }
        }
    }

    /**
     * Sample factor for one tile: preview-sized tiles are halved down towards
     * 320x180, and both sides are bounded by {@link #MAX_DECODED_TILE_SIDE} so
     * an ultra-wide or ultra-tall sprite page cannot allocate a huge bitmap.
     */
    static int sampleFor(int tileWidth, int tileHeight) {
        if (tileWidth <= 0 || tileHeight <= 0) {
            return 1;
        }
        return Math.max(sampleSize(tileWidth, tileHeight),
                boundedSampleSize(tileWidth, tileHeight));
    }

    /**
     * Keeps the decoded tile around a preview-sized result: sprites are
     * normally 160x90, and unusually large ones are halved instead of holding
     * a full-size bitmap per cache entry.
     */
    private static int sampleSize(int tileWidth, int tileHeight) {
        int sample = 1;
        while (tileWidth / (sample * 2) >= MAX_TILE_WIDTH
                && tileHeight / (sample * 2) >= MAX_TILE_HEIGHT) {
            sample *= 2;
        }
        return sample;
    }

    /**
     * Grows the sample factor until both sides fit {@link #MAX_DECODED_TILE_SIDE}.
     * Sprite grids are occasionally extreme (a panorama-like page or a strip),
     * and an aspect-ratio-only rule would leave one side unbounded.
     */
    private static int boundedSampleSize(int tileWidth, int tileHeight) {
        int sample = 1;
        while (tileWidth / sample > MAX_DECODED_TILE_SIDE
                || tileHeight / sample > MAX_DECODED_TILE_SIDE) {
            sample *= 2;
        }
        return sample;
    }

    private static final class Media {
        final long aid;
        final String bvid;
        final long cid;

        Media(long aid, String bvid, long cid) {
            this.aid = aid;
            this.bvid = bvid;
            this.cid = cid;
        }

        boolean matches(long otherAid, String otherBvid, long otherCid) {
            return this.aid == otherAid
                    && this.cid == otherCid
                    && (this.bvid == null ? otherBvid == null : this.bvid.equals(otherBvid));
        }
    }
}
