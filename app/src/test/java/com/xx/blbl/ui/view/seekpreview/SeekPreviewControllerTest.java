package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;

import androidx.media3.ui.DefaultTimeBar;

import com.xx.blbl.network.response.VideoShotResponse;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Behaviour tests for the seek-bar preview bubble.
 *
 * <p>These pin the parts that can regress silently on a TV:</p>
 * <ul>
 *   <li>the first scrub position shows a bubble at once (no waiting for the
 *   first move), placed above the bar instead of at the top-left corner;</li>
 *   <li>two quick remote fast-forwards show the second target, and the hide
 *   posted by the first one cannot swallow it;</li>
 *   <li>switching episode clears the previous picture and pending request
 *   synchronously, and the download of the old episode is really aborted (the
 *   worker returns without being released by the test);</li>
 *   <li>a different target second drops the previous frame immediately, even
 *   while its own page is still loading; the same second may keep it;</li>
 *   <li>a target without a picture falls back to its own time, clearing the
 *   previous target's frame, both for a real locally generated sprite tile and
 *   for a failing page download;</li>
 *   <li>stopping the scrub invalidates an answer that was already queued on the
 *   main thread, so a new drag to the same second cannot replay it;</li>
 *   <li>rebinding the same part (quality switch) keeps the loader state, so it
 *   does not refetch the sprite description;</li>
 *   <li>releasing the view (teardown) drops an in-flight result and lets the
 *   worker exit.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class SeekPreviewControllerTest {

    private static final String PAGE_A = "https://i0.hdslb.com/bfs/videoshot/a.png";
    private static final String PAGE_B = "https://i0.hdslb.com/bfs/videoshot/b.png";
    private static final String PAGE_C = "https://i0.hdslb.com/bfs/videoshot/c.png";

    private Application context;
    private FrameLayout host;
    private DefaultTimeBar bar;
    private FakeSource source;
    private SpriteSource spriteSource;
    private SeekPreviewController controller;

    @Before
    public void setUp() {
        this.context = RuntimeEnvironment.getApplication();
        this.host = new FrameLayout(this.context);
        this.host.layout(0, 0, 1280, 720);
        this.bar = new DefaultTimeBar(this.context, null);
        this.host.addView(this.bar);
        this.bar.measure(
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(40, View.MeasureSpec.EXACTLY));
        this.bar.layout(0, 640, 1000, 680);
    }

    @After
    public void tearDown() {
        if (this.controller != null) {
            this.controller.release();
        }
        if (this.source != null) {
            this.source.unblock();
        }
        if (this.spriteSource != null) {
            this.spriteSource.finish();
        }
    }

    private void createController(boolean blocking) {
        this.source = new FakeSource(blocking);
        this.controller = new SeekPreviewController(this.host, this.source);
    }

    @Test
    public void firstScrubPositionShowsBubbleAboveTheBarImmediately() {
        createController(false);
        controller.setMedia(1L, "BV1", 100L);

        controller.onScrubStart(bar, 12_000L, 60_000L);

        assertTrue(controller.isBubbleShown());
        assertEquals("0:12", controller.bubbleText());
        int top = controller.bubbleTop();
        // Above the bar (which starts at y=640), not pinned to the corner.
        assertTrue("top should sit above the time bar but inside the view: " + top,
                top > 0 && top < 640);
    }

    @Test
    public void unlaidOutBarKeepsTheBubbleHiddenInsteadOfCorneringIt() {
        createController(false);
        controller.setMedia(1L, "BV1", 100L);

        // A bar that was never measured has an empty drawing rect.
        DefaultTimeBar unmeasured = new DefaultTimeBar(this.context, null);
        this.host.addView(unmeasured);
        controller.onScrubStart(unmeasured, 10_000L, 60_000L);
        assertFalse(controller.isBubbleShown());

        // A bar outside the control view cannot be mapped and must not throw.
        DefaultTimeBar foreign = new DefaultTimeBar(this.context, null);
        controller.onScrubStart(foreign, 10_000L, 60_000L);
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void twoQuickFastForwardsKeepTheSecondPreview() {
        createController(false);
        controller.setMedia(1L, "BV1", 100L);

        controller.onScrubStart(bar, 10_000L, 60_000L);
        controller.onScrubMove(bar, 20_000L, 60_000L);
        controller.onScrubStop();
        // Second press arrives before the first hide has run.
        controller.onScrubStart(bar, 20_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(controller.isBubbleShown());
        assertEquals("0:20", controller.bubbleText());

        controller.onScrubMove(bar, 30_000L, 60_000L);
        assertEquals("0:30", controller.bubbleText());

        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void episodeSwitchClearsBubbleAndAbortsTheInFlightResult() throws Exception {
        createController(true);
        controller.setMedia(1L, "BV1", 100L);
        controller.onScrubStart(bar, 30_000L, 60_000L);
        assertTrue(controller.isBubbleShown());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertTrue("the worker should reach the sprite lookup",
                this.source.entered.await(2, TimeUnit.SECONDS));
        assertEquals(100L, this.source.lastCid());

        // New episode: the old picture and the queued request go away now.
        controller.setMedia(1L, "BV1", 200L);
        assertFalse(controller.isBubbleShown());
        // The blocked download of the old episode must be released by the
        // cancellation itself, not by the test unblocking it later.
        assertTrue("the cancelled lookup must return without unblock()",
                this.source.done.await(2, TimeUnit.SECONDS));
        assertTrue("the loader must cancel the transport, not just drop answers",
                this.source.cancelCalls.get() > 0);

        this.source.unblock();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse("a late page of the old episode must not resurface",
                controller.isBubbleShown());

        controller.onScrubStart(bar, 5_000L, 60_000L);
        assertTrue(controller.isBubbleShown());
        assertEquals("0:05", controller.bubbleText());
    }

    @Test
    public void localSpriteTileFallsBackToTheTargetTimeWhenTheNextPageFails() throws Exception {
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A, PAGE_B), spritePng(), PAGE_B);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(2L, "BV2", 300L);

        // First target: a real PNG page is downloaded and decoded into a tile.
        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertTrue("the loaded page must be drawn", awaitBubbleState(true, true));
        assertEquals("0:10", controller.bubbleText());

        // Second target lives on a page that fails: the old frame must go away
        // instead of standing in for a moment it does not show.
        controller.onScrubMove(bar, 20_000L, 60_000L);
        assertEquals("0:20", controller.bubbleText());
        assertTrue("the failed page must fall back to the time only",
                awaitBubbleState(true, false));

        assertTrue("the bubble stays as a time fallback", controller.isBubbleShown());
        assertFalse("the previous target's frame must be cleared",
                controller.isBubblePictureShown());
        assertEquals("0:20", controller.bubbleText());

        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void aDifferentTargetDropsTheOldPictureWhileItsPageIsStillLoading() throws Exception {
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A, PAGE_B), spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(4L, "BV4", 600L);

        // 0:10 is served by PAGE_A and draws a real frame.
        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertTrue("the first target must draw its picture", awaitBubbleState(true, true));

        // 0:20 lives on PAGE_B, which is held open by the test.
        CountDownLatch releasePage = new CountDownLatch(1);
        this.spriteSource.blockPage(PAGE_B, releasePage);
        controller.onScrubMove(bar, 20_000L, 60_000L);

        // Moving to a different second must drop the old frame at once: the
        // bubble may not show 0:10's picture under the new time.
        assertEquals("0:20", controller.bubbleText());
        assertFalse("the previous second's frame must go before its own tile arrives",
                controller.isBubblePictureShown());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertTrue("the worker must be waiting on the held page",
                this.spriteSource.awaitPageRequest());
        assertFalse("a loading page must not bring the old frame back",
                controller.isBubblePictureShown());

        releasePage.countDown();
        assertTrue("the held page still has to draw for its own second",
                awaitBubbleState(true, true));
        assertEquals("0:20", controller.bubbleText());

        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void scrubStopInvalidatesAnAnswerAlreadyQueuedForTheSameSecond() throws Exception {
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A), spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(6L, "BV6", 700L);

        controller.onScrubStart(bar, 10_000L, 60_000L);
        // Run only the coalescing delay, so the request reaches the worker but
        // nothing else is serviced yet.
        shadowOf(Looper.getMainLooper()).runOneTask();
        assertTrue("the worker's answer must be queued on the paused main looper",
                awaitQueuedMainTask());

        // Stop and immediately start dragging over the same second again. The
        // answer above is still queued and must not draw the old picture for
        // the new drag.
        controller.onScrubStop();
        controller.onScrubStart(bar, 10_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idle();

        assertFalse("a cancelled answer must not repaint the bubble",
                controller.isBubblePictureShown());
        assertTrue("the new bubble must stay on screen as a time fallback",
                controller.isBubbleShown());
        assertEquals("0:10", controller.bubbleText());
    }

    @Test
    public void leavingUgcForPgcOrLiveClearsTheRequestAndTheOldFrame() throws Exception {
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A, PAGE_A), spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(5L, "BV5", 500L);

        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertTrue("a normal UGC part must draw its picture", awaitBubbleState(true, true));
        int cancelsBefore = this.spriteSource.cancelCalls.get();

        // Play info now reports a PGC episode or a live room: u.Y() calls
        // clearSeekPreview() instead of binding another video's frames.
        controller.clearMedia();
        assertFalse("PGC or live must drop the UGC picture at once",
                controller.isBubbleShown());
        assertFalse(controller.isBubblePictureShown());
        assertTrue("the bound request must be cancelled, not merely ignored",
                this.spriteSource.cancelCalls.get() > cancelsBefore);

        // The bar keeps sending scrub callbacks, but nothing may be shown.
        controller.onScrubStart(bar, 30_000L, 60_000L);
        assertFalse("no preview without a bound UGC part", controller.isBubbleShown());
        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void loadedTileIsDroppedWhenTheBarLeftTheLayout() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A, PAGE_A), spritePng(), null, release);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(3L, "BV3", 400L);

        controller.onScrubStart(bar, 10_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertTrue(this.spriteSource.entered.await(2, TimeUnit.SECONDS));

        // The control view is being torn down while the page is in flight.
        this.host.removeView(this.bar);
        release.countDown();
        assertTrue("a tile without a laid-out bar must not be shown",
                awaitBubbleState(false, false));
        assertFalse(controller.isBubblePictureShown());
    }

    @Test
    public void rebindingTheSamePartKeepsTheLoaderState() throws Exception {
        createController(false);
        controller.setMedia(1L, "BV1", 100L);
        controller.onScrubStart(bar, 10_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertTrue(this.source.done.await(2, TimeUnit.SECONDS));
        shadowOf(Looper.getMainLooper()).idle();
        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();

        // Quality switch re-runs the play-info path with the same part.
        controller.setMedia(1L, "BV1", 100L);
        controller.onScrubStart(bar, 20_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals("the description must not be fetched again", 1, this.source.infoCalls.get());
        assertTrue(controller.isBubbleShown());
        assertEquals("0:20", controller.bubbleText());
    }

    @Test
    public void releaseWhileFetchingDropsTheResultAndStopsTheWorker() throws Exception {
        createController(true);
        controller.setMedia(1L, "BV1", 100L);
        controller.onScrubStart(bar, 40_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertTrue(this.source.entered.await(2, TimeUnit.SECONDS));

        controller.release();
        assertFalse(controller.isBubbleShown());
        assertTrue("teardown must abort the download in flight",
                this.source.done.await(2, TimeUnit.SECONDS));
        assertTrue("the worker thread must exit, leaving no second loader",
                this.source.awaitWorkerExit());

        this.source.unblock();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void missingFirstPageShowsOnlyItsTimeAndDoesNotShiftTheNextPage() throws Exception {
        this.spriteSource = new SpriteSource(
                spriteInfo(Arrays.asList(null, PAGE_B), 10, 20), spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(7L, "BV7", 800L);

        // The first target's page is missing: only its time may be shown.
        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertEquals("0:10", controller.bubbleText());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertFalse("a missing page must not bring back any picture",
                controller.isBubblePictureShown());
        assertEquals("a missing page must not download anything",
                0, this.spriteSource.pageRequests().size());

        // The next target must use page index 1, not the compacted index 0.
        controller.onScrubMove(bar, 20_000L, 60_000L);
        assertTrue("the later page must still draw", awaitBubbleState(true, true));
        assertEquals("0:20", controller.bubbleText());
        assertEquals(java.util.Collections.singletonList(PAGE_B),
                this.spriteSource.pageRequests());

        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void missingMiddlePageShowsOnlyItsTimeAndKeepsLaterPagesAtTheirIndex() throws Exception {
        this.spriteSource = new SpriteSource(
                spriteInfo(Arrays.asList(PAGE_A, null, PAGE_C), 10, 20, 30),
                spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(8L, "BV8", 900L);

        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertTrue("the first page must draw", awaitBubbleState(true, true));

        // The middle target has no page: time only, and no shifted download.
        controller.onScrubMove(bar, 20_000L, 60_000L);
        assertEquals("0:20", controller.bubbleText());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertFalse("the missing middle page must clear the old frame",
                controller.isBubblePictureShown());
        assertEquals("only the first page may have been fetched so far",
                java.util.Collections.singletonList(PAGE_A), this.spriteSource.pageRequests());

        // The third target still belongs to page index 2.
        controller.onScrubMove(bar, 30_000L, 60_000L);
        assertTrue("the page after the hole must still draw", awaitBubbleState(true, true));
        assertEquals("0:30", controller.bubbleText());
        assertEquals(Arrays.asList(PAGE_A, PAGE_C), this.spriteSource.pageRequests());

        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    @Test
    public void playerSuspendHidesTheBubbleAndDropsTheHeldAnswer() throws Exception {
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A), spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(9L, "BV9", 1_000L);

        CountDownLatch releasePage = new CountDownLatch(1);
        this.spriteSource.blockPage(PAGE_A, releasePage);
        controller.onScrubStart(bar, 10_000L, 60_000L);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertTrue("the worker must be holding the page",
                this.spriteSource.awaitPageRequest());
        assertTrue(controller.isBubbleShown());

        // The fragment goes to the background while the page is in flight.
        controller.onPlayerSuspended();
        assertFalse("a suspend must hide the bubble at once", controller.isBubbleShown());

        releasePage.countDown();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertFalse("a late page must not repaint after the suspend",
                controller.isBubbleShown());
        assertFalse(controller.isBubblePictureShown());
    }

    @Test
    public void scrubAfterThePlayerReturnsStillPreviewsTheBoundPart() throws Exception {
        this.spriteSource = new SpriteSource(spriteInfo(PAGE_A), spritePng(), null);
        this.controller = new SeekPreviewController(this.host, this.spriteSource);
        controller.setMedia(9L, "BV9", 1_000L);

        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertTrue(awaitBubbleState(true, true));
        controller.onPlayerSuspended();
        assertFalse(controller.isBubbleShown());

        // Back in the foreground with the same part: no rebind, no refetch.
        controller.onScrubStart(bar, 10_000L, 60_000L);
        assertTrue("the bound part must preview again after the resume",
                awaitBubbleState(true, true));
        assertEquals("0:10", controller.bubbleText());
        assertEquals("suspending must keep the cached description",
                1, this.spriteSource.infoCalls.get());

        controller.onScrubStop();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(controller.isBubbleShown());
    }

    /**
     * Drives the paused main looper until the bubble matches, so these tests
     * do not depend on how fast the worker thread reaches the decode step.
     */
    private boolean awaitBubbleState(boolean shown, boolean picture) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2000L;
        while (System.currentTimeMillis() < deadline) {
            // Advance the virtual clock so the coalescing delay also fires.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50));
            if (controller.isBubbleShown() == shown
                    && controller.isBubblePictureShown() == picture) {
                return true;
            }
            Thread.sleep(10L);
        }
        return false;
    }

    /** Waits until some runnable is queued but not yet executed on the main looper. */
    private boolean awaitQueuedMainTask() throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2000L;
        while (System.currentTimeMillis() < deadline) {
            if (!shadowOf(Looper.getMainLooper()).getNextScheduledTaskTime().isZero()) {
                return true;
            }
            Thread.sleep(5L);
        }
        return false;
    }

    /** Timeline 10s/20s, one tile per sprite page (1x1 grid). */
    private static VideoShotInfo spriteInfo(String... pageUrls) {
        return spriteInfo(Arrays.asList(pageUrls), 10, 20);
    }

    /** One tile per page, with the supplied timeline seconds after the origin. */
    private static VideoShotInfo spriteInfo(List<String> pageUrls, int... seconds) {
        VideoShotResponse response = new VideoShotResponse();
        response.setImg_x_len(1);
        response.setImg_y_len(1);
        response.setImg_x_size(160);
        response.setImg_y_size(90);
        response.setImage(new ArrayList<>(pageUrls));
        byte[] pvdata = new byte[(seconds.length + 1) * 2];
        for (int i = 0; i < seconds.length; i++) {
            pvdata[(i + 1) * 2] = (byte) (seconds[i] >> 8);
            pvdata[(i + 1) * 2 + 1] = (byte) seconds[i];
        }
        VideoShotInfo info = VideoShotInfo.from(response, pvdata);
        assertTrue("fixture must describe a usable sprite", info != null);
        return info;
    }

    /** Real PNG bytes, generated locally instead of fetched from the network. */
    private static byte[] spritePng() throws IOException {
        Bitmap page = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888);
        page.eraseColor(Color.RED);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!page.compress(Bitmap.CompressFormat.PNG, 100, output)) {
            throw new IOException("fixture PNG could not be encoded");
        }
        page.recycle();
        return output.toByteArray();
    }

    /**
     * Offline stand-in for the HTTPS sprite source.
     *
     * <p>Cancellation is modelled like OkHttp's: {@link #cancel()} aborts the
     * call that is in flight (here a blocked {@code loadInfo}), while a call
     * started afterwards proceeds normally.</p>
     */
    private static final class FakeSource implements VideoShotSource {

        private final Object gate = new Object();
        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch done = new CountDownLatch(1);
        private final AtomicInteger infoCalls = new AtomicInteger();
        private final AtomicInteger cancelCalls = new AtomicInteger();
        private final List<Long> cids = new CopyOnWriteArrayList<>();
        private final boolean blocking;

        private boolean released;
        private int cancelEpoch;
        private volatile Thread blockedThread;

        FakeSource(boolean blocking) {
            this.blocking = blocking;
        }

        void unblock() {
            synchronized (this.gate) {
                this.released = true;
                this.gate.notifyAll();
            }
        }

        long lastCid() {
            return this.cids.isEmpty() ? -1L : this.cids.get(this.cids.size() - 1);
        }

        boolean awaitWorkerExit() throws InterruptedException {
            Thread thread = this.blockedThread;
            if (thread == null) {
                return true;
            }
            thread.join(2000L);
            return !thread.isAlive();
        }

        @Override
        public VideoShotInfo loadInfo(long aid, String bvid, long cid) throws IOException {
            this.infoCalls.incrementAndGet();
            this.cids.add(cid);
            this.blockedThread = Thread.currentThread();
            // Read the epoch before signalling: a cancel that lands right after
            // entered.await() below must still be observed, otherwise the fake
            // would wait for a notification that already happened.
            int epoch;
            synchronized (this.gate) {
                epoch = this.cancelEpoch;
            }
            this.entered.countDown();
            try {
                synchronized (this.gate) {
                    while (this.blocking && !this.released && this.cancelEpoch == epoch) {
                        try {
                            this.gate.wait();
                        } catch (InterruptedException error) {
                            Thread.currentThread().interrupt();
                            throw new IOException(error);
                        }
                    }
                    if (this.blocking && !this.released && this.cancelEpoch != epoch) {
                        throw new IOException("cancelled");
                    }
                }
            } finally {
                this.done.countDown();
            }
            return null;
        }

        @Override
        public byte[] loadPage(String url) {
            return null;
        }

        @Override
        public void cancel() {
            this.cancelCalls.incrementAndGet();
            synchronized (this.gate) {
                this.cancelEpoch++;
                this.gate.notifyAll();
            }
        }

        @Override
        public void close() {
            cancel();
        }
    }

    /**
     * Source that serves a prepared {@link VideoShotInfo} and one real sprite
     * page; a configurable page fails like an unreachable host.
     */
    private static final class SpriteSource implements VideoShotSource {

        private final VideoShotInfo info;
        private final byte[] page;
        private final String failingUrl;
        private final CountDownLatch release;
        private final CountDownLatch entered = new CountDownLatch(1);
        private final AtomicInteger cancelCalls = new AtomicInteger();
        private final AtomicInteger infoCalls = new AtomicInteger();
        private final List<String> pageRequests = new CopyOnWriteArrayList<>();

        private volatile String blockedPageUrl;
        private volatile CountDownLatch pageEntered;
        private volatile CountDownLatch pageRelease;

        SpriteSource(VideoShotInfo info, byte[] page, String failingUrl) {
            this(info, page, failingUrl, null);
        }

        SpriteSource(VideoShotInfo info, byte[] page, String failingUrl, CountDownLatch release) {
            this.info = info;
            this.page = page;
            this.failingUrl = failingUrl;
            this.release = release;
        }

        /** Holds {@code url} inside {@code loadPage} until the returned latch is released. */
        void blockPage(String url, CountDownLatch releasePage) {
            this.pageRelease = releasePage;
            this.pageEntered = new CountDownLatch(1);
            this.blockedPageUrl = url;
        }

        boolean awaitPageRequest() throws InterruptedException {
            CountDownLatch entered = this.pageEntered;
            return entered != null && entered.await(2, TimeUnit.SECONDS);
        }

        /** Every URL the loader actually tried to download, in order. */
        List<String> pageRequests() {
            return new ArrayList<>(this.pageRequests);
        }

        /** Lets a blocked {@link #loadInfo} answer, so teardown cannot hang. */
        void finish() {
            if (this.release != null) {
                this.release.countDown();
            }
            CountDownLatch page = this.pageRelease;
            if (page != null) {
                page.countDown();
            }
        }

        @Override
        public VideoShotInfo loadInfo(long aid, String bvid, long cid) throws IOException {
            this.infoCalls.incrementAndGet();
            this.entered.countDown();
            if (this.release != null) {
                try {
                    if (!this.release.await(2, TimeUnit.SECONDS)) {
                        throw new IOException("timed out");
                    }
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IOException(error);
                }
            }
            return this.info;
        }

        @Override
        public byte[] loadPage(String url) throws IOException {
            this.pageRequests.add(url);
            if (url != null && url.equals(this.blockedPageUrl)) {
                CountDownLatch entered = this.pageEntered;
                if (entered != null) {
                    entered.countDown();
                }
                CountDownLatch page = this.pageRelease;
                if (page != null) {
                    try {
                        if (!page.await(2, TimeUnit.SECONDS)) {
                            throw new IOException("timed out");
                        }
                    } catch (InterruptedException error) {
                        Thread.currentThread().interrupt();
                        throw new IOException(error);
                    }
                }
            }
            if (url != null && url.equals(this.failingUrl)) {
                throw new IOException("page unavailable");
            }
            return this.page;
        }

        @Override
        public void cancel() {
            this.cancelCalls.incrementAndGet();
        }

        @Override
        public void close() {
            cancel();
        }
    }
}
