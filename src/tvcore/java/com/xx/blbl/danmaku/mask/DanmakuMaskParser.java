package com.xx.blbl.danmaku.mask;

import android.graphics.Matrix;
import android.graphics.Path;
import android.util.Base64;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * Bounded, fail-closed parser for Bilibili {@code MASK} v1 danmaku portrait
 * mask containers (gzip-compressed web SVG and mob 1bpp segments).
 *
 * <p>Never invokes XML DTD/entity resolution or WebView. SVG frames are parsed
 * strictly via a bounded {@code viewBox} + {@code <path d="...">} command
 * subset; any malformed or over-budget input fails closed to {@code null}.</p>
 */
public final class DanmakuMaskParser {

    public static final int FORMAT_MOB = 0;
    public static final int FORMAT_WEB = 0x02000000;

    private static final int MAX_SEGMENTS = 256;
    private static final int MAX_SEGMENT_DECOMPRESSED_BYTES = 4 * 1024 * 1024;
    private static final int MAX_FRAMES_PER_SEGMENT = 400;
    private static final int MAX_PATH_COMMANDS = 4096;

    private static final Pattern VIEWBOX_PATTERN = Pattern.compile(
            "viewBox\\s*=\\s*\"([0-9.+\\-eE\\s,]+)\"");
    private static final Pattern PATH_D_PATTERN = Pattern.compile(
            "<path\\b[^>]*\\bd\\s*=\\s*\"([^\"]+)\"");
    private static final Pattern NUMBER_PATTERN = Pattern.compile(
            "[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

    public static final class SegmentIndex {
        public final long startTimeMs;
        public final long offset;
        public final long endOffset;

        public SegmentIndex(long startTimeMs, long offset, long endOffset) {
            this.startTimeMs = startTimeMs;
            this.offset = offset;
            this.endOffset = endOffset;
        }
    }

    public static final class MaskHeader {
        public final int version;
        public final int formatFlags;
        public final List<SegmentIndex> segments;

        public MaskHeader(int version, int formatFlags, List<SegmentIndex> segments) {
            this.version = version;
            this.formatFlags = formatFlags;
            this.segments = segments;
        }

        public boolean isWebSvg() {
            return formatFlags == FORMAT_WEB;
        }
    }

    public static final class MaskFrame {
        public final long timeMs;
        public final float sourceWidth;
        public final float sourceHeight;
        public final Path clipPath;
        /**
         * True for an explicitly empty frame (e.g. an all-zero mob bitmap). Such a
         * frame still carries its {@code timeMs} so the controller can replace the
         * previous non-empty mask instead of keeping it on screen.
         */
        public final boolean isEmpty;

        public MaskFrame(long timeMs, float sourceWidth, float sourceHeight, Path clipPath) {
            this(timeMs, sourceWidth, sourceHeight, clipPath, clipPath == null);
        }

        public MaskFrame(long timeMs, float sourceWidth, float sourceHeight, Path clipPath,
                boolean isEmpty) {
            this.timeMs = timeMs;
            this.sourceWidth = sourceWidth;
            this.sourceHeight = sourceHeight;
            this.clipPath = clipPath;
            this.isEmpty = isEmpty;
        }
    }

    private DanmakuMaskParser() {
    }

    public static MaskHeader parseHeader(byte[] data) {
        if (data == null || data.length < 16) return null;
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            byte b0 = in.readByte(), b1 = in.readByte(), b2 = in.readByte(), b3 = in.readByte();
            if (b0 != 'M' || b1 != 'A' || b2 != 'S' || b3 != 'K') {
                return null;
            }
            int version = in.readInt();
            int format = in.readInt();
            int segCount = in.readInt();
            if (version != 1 || segCount <= 0 || segCount > MAX_SEGMENTS) {
                return null;
            }
            if (format != FORMAT_MOB && format != FORMAT_WEB) {
                return null;
            }
            long indexEnd = 16L + segCount * 16L;
            if (indexEnd > data.length) {
                return null;
            }
            long[] starts = new long[segCount];
            long[] offsets = new long[segCount];
            for (int i = 0; i < segCount; i++) {
                starts[i] = in.readLong();
                offsets[i] = in.readLong();
                if (offsets[i] < indexEnd || offsets[i] > data.length) {
                    return null;
                }
                if (i > 0 && offsets[i] < offsets[i - 1]) {
                    return null;
                }
            }
            List<SegmentIndex> segs = new ArrayList<>(segCount);
            for (int i = 0; i < segCount; i++) {
                long end = (i + 1 < segCount) ? offsets[i + 1] : data.length;
                segs.add(new SegmentIndex(starts[i], offsets[i], end));
            }
            return new MaskHeader(version, format, segs);
        } catch (Exception e) {
            return null;
        }
    }

    public static List<MaskFrame> decodeSegment(byte[] container, MaskHeader header, int segmentIndex) {
        if (container == null || header == null
                || segmentIndex < 0 || segmentIndex >= header.segments.size()) {
            return Collections.emptyList();
        }
        SegmentIndex seg = header.segments.get(segmentIndex);
        int start = (int) seg.offset;
        int len = (int) (seg.endOffset - seg.offset);
        if (start < 0 || len <= 2 || start + len > container.length) {
            return Collections.emptyList();
        }
        byte[] raw = gunzipBounded(container, start, len, MAX_SEGMENT_DECOMPRESSED_BYTES);
        if (raw == null || raw.length == 0) {
            return Collections.emptyList();
        }
        return header.isWebSvg() ? parseWebSegment(raw) : parseMobSegment(raw);
    }

    private static byte[] gunzipBounded(byte[] data, int offset, int len, int maxBytes) {
        // Check gzip magic 1f 8b
        if (len < 2 || (data[offset] & 0xFF) != 0x1F || (data[offset + 1] & 0xFF) != 0x8B) {
            return null;
        }
        try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(data, offset, len));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = gis.read(buf)) >= 0) {
                total += n;
                if (total > maxBytes) {
                    return null;
                }
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private static List<MaskFrame> parseWebSegment(byte[] raw) {
        List<MaskFrame> frames = new ArrayList<>();
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
            while (in.available() >= 12 && frames.size() < MAX_FRAMES_PER_SEGMENT) {
                int payloadLen = in.readInt();
                long timeMs = in.readLong();
                if (payloadLen <= 0 || payloadLen > in.available()) {
                    break;
                }
                byte[] payload = new byte[payloadLen];
                in.readFully(payload);
                String text = new String(payload, StandardCharsets.UTF_8);
                MaskFrame frame = parseSvgDataUri(timeMs, text);
                if (frame != null) {
                    frames.add(frame);
                }
            }
        } catch (Exception ignored) {
        }
        return frames;
    }

    private static MaskFrame parseSvgDataUri(long timeMs, String dataUri) {
        String svg = dataUri;
        int comma = dataUri.indexOf(',');
        if (dataUri.startsWith("data:image/svg+xml;base64,") && comma > 0) {
            try {
                byte[] decoded = Base64.decode(dataUri.substring(comma + 1), Base64.DEFAULT);
                svg = new String(decoded, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        if (svg.isEmpty()) return null;
        float minX = 0f;
        float minY = 0f;
        float vw = 1280f;
        float vh = 720f;
        Matcher vb = VIEWBOX_PATTERN.matcher(svg);
        if (vb.find()) {
            String[] nums = vb.group(1).trim().split("[\\s,]+");
            // A present but malformed viewBox must fail closed instead of silently
            // falling back to an unrelated 1280x720 origin.
            if (nums.length != 4) return null;
            try {
                minX = Float.parseFloat(nums[0]);
                minY = Float.parseFloat(nums[1]);
                vw = Float.parseFloat(nums[2]);
                vh = Float.parseFloat(nums[3]);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (!(vw > 0f) || !(vh > 0f)
                || Float.isNaN(vw) || Float.isInfinite(vw)
                || Float.isNaN(vh) || Float.isInfinite(vh)
                || Float.isNaN(minX) || Float.isInfinite(minX)
                || Float.isNaN(minY) || Float.isInfinite(minY)) {
            return null;
        }

        Path path = new Path();
        Matcher pm = PATH_D_PATTERN.matcher(svg);
        boolean anyPath = false;
        while (pm.find()) {
            if (appendSvgPathData(path, pm.group(1))) {
                anyPath = true;
            }
        }
        if (!anyPath) return null;
        if (minX != 0f || minY != 0f) {
            // Normalise the viewBox origin before the renderer scales the path to
            // the real video rect. The viewBox width/height stay the source size
            // used for that later scale, so no extra scaling is needed here.
            Matrix normalise = new Matrix();
            normalise.setTranslate(-minX, -minY);
            path.transform(normalise);
        }
        return new MaskFrame(timeMs, vw, vh, path);
    }

    /**
     * Parses a bounded safe subset of SVG path commands (M/L/H/V/C/Q/Z). The
     * scanner is strict: it never uses {@code find()} to skip gaps, so an
     * unsupported command, a missing parameter or any stray fragment rejects the
     * whole path instead of mis-binding numbers to the wrong command.
     */
    static boolean appendSvgPathData(Path path, String d) {
        if (path == null || d == null || d.isEmpty()) return false;
        int len = d.length();
        int idx = 0;
        char cmd = 0;
        float cx = 0f, cy = 0f, sx = 0f, sy = 0f;
        int ops = 0;
        boolean sawCommand = false;
        boolean cmdNeedsParams = false;
        boolean cmdHasParams = false;
        float[] params = new float[6];
        Matcher number = NUMBER_PATTERN.matcher(d);

        while (true) {
            idx = skipPathSeparators(d, idx);
            if (idx >= len) break;
            char c = d.charAt(idx);
            if (isPathCommand(c)) {
                if (cmdNeedsParams && !cmdHasParams) return false;
                cmd = c;
                idx++;
                sawCommand = true;
                cmdNeedsParams = cmd != 'Z' && cmd != 'z';
                cmdHasParams = false;
                if (!cmdNeedsParams) {
                    if (ops >= MAX_PATH_COMMANDS) return false;
                    path.close();
                    cx = sx;
                    cy = sy;
                    ops++;
                }
                continue;
            }
            if (cmd == 0 || !cmdNeedsParams) return false;

            int need;
            switch (cmd) {
                case 'M': case 'm': case 'L': case 'l':
                    need = 2;
                    break;
                case 'H': case 'h': case 'V': case 'v':
                    need = 1;
                    break;
                case 'C': case 'c':
                    need = 6;
                    break;
                case 'Q': case 'q':
                    need = 4;
                    break;
                default:
                    return false;
            }
            if (ops >= MAX_PATH_COMMANDS) return false;
            int after = readPathNumbers(number, d, idx, params, need);
            if (after < 0) return false;
            idx = after;
            cmdHasParams = true;

            switch (cmd) {
                case 'M':
                    cx = params[0];
                    cy = params[1];
                    path.moveTo(cx, cy);
                    sx = cx;
                    sy = cy;
                    cmd = 'L'; // Further coordinate pairs are implicit line-to.
                    ops++;
                    break;
                case 'm':
                    cx += params[0];
                    cy += params[1];
                    path.moveTo(cx, cy);
                    sx = cx;
                    sy = cy;
                    cmd = 'l';
                    ops++;
                    break;
                case 'L':
                    cx = params[0];
                    cy = params[1];
                    path.lineTo(cx, cy);
                    ops++;
                    break;
                case 'l':
                    cx += params[0];
                    cy += params[1];
                    path.lineTo(cx, cy);
                    ops++;
                    break;
                case 'H':
                    cx = params[0];
                    path.lineTo(cx, cy);
                    ops++;
                    break;
                case 'h':
                    cx += params[0];
                    path.lineTo(cx, cy);
                    ops++;
                    break;
                case 'V':
                    cy = params[0];
                    path.lineTo(cx, cy);
                    ops++;
                    break;
                case 'v':
                    cy += params[0];
                    path.lineTo(cx, cy);
                    ops++;
                    break;
                case 'C':
                    cx = params[4];
                    cy = params[5];
                    path.cubicTo(params[0], params[1], params[2], params[3], cx, cy);
                    ops++;
                    break;
                case 'c': {
                    float x1 = cx + params[0];
                    float y1 = cy + params[1];
                    float x2 = cx + params[2];
                    float y2 = cy + params[3];
                    cx += params[4];
                    cy += params[5];
                    path.cubicTo(x1, y1, x2, y2, cx, cy);
                    ops++;
                    break;
                }
                case 'Q':
                    cx = params[2];
                    cy = params[3];
                    path.quadTo(params[0], params[1], cx, cy);
                    ops++;
                    break;
                case 'q': {
                    float x1 = cx + params[0];
                    float y1 = cy + params[1];
                    cx += params[2];
                    cy += params[3];
                    path.quadTo(x1, y1, cx, cy);
                    ops++;
                    break;
                }
                default:
                    return false;
            }
        }
        if (cmdNeedsParams && !cmdHasParams) return false;
        return sawCommand && ops > 0;
    }

    private static boolean isPathCommand(char c) {
        switch (c) {
            case 'M': case 'm':
            case 'L': case 'l':
            case 'H': case 'h':
            case 'V': case 'v':
            case 'C': case 'c':
            case 'Q': case 'q':
            case 'Z': case 'z':
                return true;
            default:
                return false;
        }
    }

    private static int skipPathSeparators(String d, int index) {
        int i = index;
        while (i < d.length()) {
            char c = d.charAt(i);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f' || c == ',') {
                i++;
            } else {
                break;
            }
        }
        return i;
    }

    /**
     * Reads exactly {@code count} numbers starting at {@code index}. Returns the
     * index after the last number, or {@code -1} when the input is not a complete
     * numeric group, so callers reject the path instead of skipping ahead.
     */
    private static int readPathNumbers(Matcher number, String d, int index,
            float[] out, int count) {
        int i = index;
        for (int k = 0; k < count; k++) {
            i = skipPathSeparators(d, i);
            number.region(i, d.length());
            if (!number.lookingAt()) return -1;
            float value;
            try {
                value = Float.parseFloat(number.group());
            } catch (NumberFormatException e) {
                return -1;
            }
            if (Float.isNaN(value) || Float.isInfinite(value)) return -1;
            out[k] = value;
            i = number.end();
        }
        return i;
    }

    /**
     * Parses mob 1bpp bitmap frames into horizontal run-length {@link Path}
     * rectangles (coarse-sampled if large so Canvas clipPath stays fast).
     */
    private static List<MaskFrame> parseMobSegment(byte[] raw) {
        List<MaskFrame> frames = new ArrayList<>();
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
            while (in.available() >= 12 && frames.size() < MAX_FRAMES_PER_SEGMENT) {
                int w = in.readUnsignedShort();
                int h = in.readUnsignedShort();
                long timeMs = in.readLong();
                if (w <= 0 || h <= 0 || w > 640 || h > 640) {
                    break;
                }
                int bitBytes = (w * h + 7) / 8;
                if (bitBytes > in.available()) {
                    break;
                }
                byte[] bits = new byte[bitBytes];
                in.readFully(bits);
                Path path = mobBitsToPath(bits, w, h);
                // An all-zero bitmap is a real, explicitly empty frame: keeping it
                // lets the controller drop the previous mask at this timestamp.
                frames.add(new MaskFrame(timeMs, w, h, path));
            }
        } catch (Exception ignored) {
        }
        return frames;
    }

    private static Path mobBitsToPath(byte[] bits, int w, int h) {
        int stepY = h > 90 ? 2 : 1;
        Path path = new Path();
        int rects = 0;
        for (int y = 0; y < h && rects < MAX_PATH_COMMANDS; y += stepY) {
            int runStart = -1;
            int rowEndY = Math.min(h, y + stepY);
            for (int x = 0; x <= w; x++) {
                boolean allowed = false;
                if (x < w) {
                    int bitIdx = y * w + x;
                    int byteVal = bits[bitIdx >>> 3] & 0xFF;
                    int mask = 1 << (7 - (bitIdx & 7));
                    allowed = (byteVal & mask) != 0;
                }
                if (allowed && runStart < 0) {
                    runStart = x;
                } else if (!allowed && runStart >= 0) {
                    path.addRect(runStart, y, x, rowEndY, Path.Direction.CW);
                    rects++;
                    runStart = -1;
                }
            }
        }
        return rects > 0 ? path : null;
    }
}
