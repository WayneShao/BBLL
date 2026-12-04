package com.xx.blbl.playback;

import android.app.Application;
import android.graphics.RectF;
import android.util.Base64;
import com.xx.blbl.danmaku.mask.DanmakuMaskController;
import com.xx.blbl.danmaku.mask.DanmakuMaskParser;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Offline coverage for the danmaku portrait-mask parser and async controller. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class DanmakuMaskFixTest {

    // ------------------------------------------------------------------ URLs

    @Test
    public void malformedUrlsAreSilentlyDisabled() {
        DanmakuMaskController controller = new DanmakuMaskController();
        try {
            controller.load(null);
            controller.load("");
            controller.load("   ");
            controller.load("not a url");
            controller.load("http://example.com/mask.bin");
            controller.load("https://exa mple.com/mask.bin");
            controller.load("https://");
            controller.load("ftp://example.com/mask.bin");
            // No exception escaped and nothing was decoded.
            assertNull(controller.frameAt(0L));
        } finally {
            controller.release();
        }
    }

    @Test
    public void loadAfterReleaseDoesNotThrowRejectedExecution() {
        DanmakuMaskController controller = new DanmakuMaskController();
        controller.release();
        // A late view rebinding may still call load(); it must fail closed.
        controller.load("https://example.com/mask.bin");
        assertNull(controller.frameAt(10_000L));
        controller.release();
    }

    // --------------------------------------------------------------- async

    @Test
    public void frameAtNeverDecodesOnCallingThreadAndAsyncDecodeArrives() throws Exception {
        byte[] segment0 = gzip(webSegment(1_000L,
                "<svg viewBox=\"0 0 100 100\">"
                        + "<path d=\"M0 0 L100 0 L100 50 L0 50 Z\"/></svg>"));
        byte[] segment1 = gzip(webSegment(65_000L,
                "<svg viewBox=\"0 0 100 100\">"
                        + "<path d=\"M0 50 L100 50 L100 100 L0 100 Z\"/></svg>"));
        byte[] container = buildMaskContainer(DanmakuMaskParser.FORMAT_WEB,
                new long[]{0L, 60_000L},
                new byte[][]{segment0, segment1});
        DanmakuMaskParser.MaskHeader header = DanmakuMaskParser.parseHeader(container);
        assertNotNull(header);
        assertEquals(2, header.segments.size());

        DanmakuMaskController controller = new DanmakuMaskController();
        try {
            install(controller, container, header);
            // Segment 1 is not part of the eager segment-0 pre-decode, so the
            // first lookup must return immediately without blocking to decode.
            assertNull(controller.frameAt(70_000L));

            DanmakuMaskParser.MaskFrame frame = awaitFrame(controller, 70_000L);
            assertNotNull("background decode should eventually publish the frame", frame);
            assertEquals(65_000L, frame.timeMs);
            assertNotNull(frame.clipPath);
        } finally {
            controller.release();
        }
    }

    // --------------------------------------------------------------- parser

    @Test
    public void nonZeroViewBoxOriginIsTranslatedBeforeScaling() throws Exception {
        byte[] segment = gzip(webSegment(1_000L,
                "<svg viewBox=\"20 30 100 100\">"
                        + "<path d=\"M20 30 L80 30 L80 90 L20 90 Z\"/></svg>"));
        byte[] container = buildMaskContainer(DanmakuMaskParser.FORMAT_WEB,
                new long[]{0L}, new byte[][]{segment});
        DanmakuMaskParser.MaskHeader header = DanmakuMaskParser.parseHeader(container);
        assertNotNull(header);

        List<DanmakuMaskParser.MaskFrame> frames =
                DanmakuMaskParser.decodeSegment(container, header, 0);
        assertEquals(1, frames.size());
        DanmakuMaskParser.MaskFrame frame = frames.get(0);
        assertEquals(100f, frame.sourceWidth, 1e-4f);
        assertEquals(100f, frame.sourceHeight, 1e-4f);

        RectF bounds = new RectF();
        frame.clipPath.computeBounds(bounds, true);
        // The original 20..80 / 30..90 box must move to 0..60 / 0..60.
        assertEquals(0f, bounds.left, 1e-3f);
        assertEquals(0f, bounds.top, 1e-3f);
        assertEquals(60f, bounds.right, 1e-3f);
        assertEquals(60f, bounds.bottom, 1e-3f);
    }

    @Test
    public void unsupportedOrIncompleteSvgPathIsRejected() throws Exception {
        byte[] arcSegment = gzip(webSegment(1_000L,
                "<svg viewBox=\"0 0 100 100\">"
                        + "<path d=\"M0 0 A 5 5 0 0 0 10 10\"/></svg>"));
        byte[] container = buildMaskContainer(DanmakuMaskParser.FORMAT_WEB,
                new long[]{0L}, new byte[][]{arcSegment});
        DanmakuMaskParser.MaskHeader header = DanmakuMaskParser.parseHeader(container);
        assertNotNull(header);
        assertTrue(DanmakuMaskParser.decodeSegment(container, header, 0).isEmpty());

        byte[] truncatedSegment = gzip(webSegment(1_000L,
                "<svg viewBox=\"0 0 100 100\">"
                        + "<path d=\"M0 0 L10\"/></svg>"));
        byte[] truncatedContainer = buildMaskContainer(DanmakuMaskParser.FORMAT_WEB,
                new long[]{0L}, new byte[][]{truncatedSegment});
        DanmakuMaskParser.MaskHeader truncatedHeader =
                DanmakuMaskParser.parseHeader(truncatedContainer);
        assertNotNull(truncatedHeader);
        assertTrue(DanmakuMaskParser.decodeSegment(truncatedContainer, truncatedHeader, 0)
                .isEmpty());
    }

    @Test
    public void mobAllZeroFrameReplacesPreviousNonEmptyFrame() throws Exception {
        byte[] segment = gzip(mobSegment(
                new long[]{1_000L, 2_000L},
                new byte[][]{
                        // 8x2: top row allowed, bottom row not.
                        new byte[]{(byte) 0xFF, 0x00},
                        // 8x2: all zero -> explicit empty frame.
                        new byte[]{0x00, 0x00}
                }));
        byte[] container = buildMaskContainer(DanmakuMaskParser.FORMAT_MOB,
                new long[]{0L}, new byte[][]{segment});
        DanmakuMaskParser.MaskHeader header = DanmakuMaskParser.parseHeader(container);
        assertNotNull(header);

        List<DanmakuMaskParser.MaskFrame> frames =
                DanmakuMaskParser.decodeSegment(container, header, 0);
        assertEquals(2, frames.size());
        assertFalse(frames.get(0).isEmpty);
        assertNotNull(frames.get(0).clipPath);
        assertTrue(frames.get(1).isEmpty);
        assertNull(frames.get(1).clipPath);
        assertEquals(2_000L, frames.get(1).timeMs);

        DanmakuMaskController controller = new DanmakuMaskController();
        try {
            install(controller, container, header);
            DanmakuMaskParser.MaskFrame first = awaitFrame(controller, 1_000L);
            assertNotNull(first);
            assertFalse(first.isEmpty);

            DanmakuMaskParser.MaskFrame empty = controller.frameAt(2_000L);
            assertNotNull("the empty frame must replace the previous mask", empty);
            assertTrue(empty.isEmpty);
            assertNull(empty.clipPath);
            assertEquals(2_000L, empty.timeMs);
        } finally {
            controller.release();
        }
    }

    // -------------------------------------------------------------- helpers

    @SuppressWarnings("unchecked")
    private static void install(DanmakuMaskController controller, byte[] container,
            DanmakuMaskParser.MaskHeader header) throws Exception {
        Method install = DanmakuMaskController.class.getDeclaredMethod(
                "installContainerLocked", byte[].class, DanmakuMaskParser.MaskHeader.class);
        install.setAccessible(true);
        Object result = install.invoke(controller, container, header);
        assertEquals(Boolean.TRUE, result);
    }

    private static DanmakuMaskParser.MaskFrame awaitFrame(
            DanmakuMaskController controller, long positionMs) throws InterruptedException {
        DanmakuMaskParser.MaskFrame frame = null;
        for (int i = 0; i < 250 && frame == null; i++) {
            frame = controller.frameAt(positionMs);
            if (frame == null) {
                Thread.sleep(20L);
            }
        }
        return frame;
    }

    private static byte[] webSegment(long timeMs, String svg) throws IOException {
        String dataUri = "data:image/svg+xml;base64,"
                + Base64.encodeToString(svg.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        byte[] payload = dataUri.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        out.writeInt(payload.length);
        out.writeLong(timeMs);
        out.write(payload);
        out.flush();
        return raw.toByteArray();
    }

    private static byte[] mobSegment(long[] times, byte[][] frameBits) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        for (int i = 0; i < times.length; i++) {
            out.writeShort(8);
            out.writeShort(2);
            out.writeLong(times[i]);
            out.write(frameBits[i]);
        }
        out.flush();
        return raw.toByteArray();
    }

    private static byte[] gzip(byte[] raw) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(raw);
        }
        return out.toByteArray();
    }

    private static byte[] buildMaskContainer(int format, long[] starts, byte[][] gzSegments)
            throws IOException {
        int segCount = starts.length;
        long offset = 16L + segCount * 16L;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(out);
        dos.writeBytes("MASK");
        dos.writeInt(1);
        dos.writeInt(format);
        dos.writeInt(segCount);
        for (int i = 0; i < segCount; i++) {
            dos.writeLong(starts[i]);
            dos.writeLong(offset);
            offset += gzSegments[i].length;
        }
        for (byte[] gzSegment : gzSegments) {
            dos.write(gzSegment);
        }
        dos.flush();
        return out.toByteArray();
    }
}
