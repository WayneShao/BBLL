package com.xx.blbl.playback.media3;

import androidx.annotation.Nullable;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.container.NalUnitUtil;

/**
 * In-place sanitizer for ISO BMFF HEVC {@code hvcC}/{@code lhvC} boxes that
 * trigger a Media3 {@code HevcConfig.parseImpl} {@link IndexOutOfBoundsException}.
 *
 * <p>In Media3 1.5.1–1.11.1, {@code HevcConfig.parseImpl} parses {@code nal_unit_type == 32}
 * (VPS) into {@code vpsData} and then, when encountering {@code nal_unit_type == 39}
 * ({@code PREFIX_SEI}) containing a 3D Reference Displays Information SEI
 * ({@code payloadType == 176}), unconditionally reads {@code vpsData.layerInfos.get(0).viewId}.
 * Single-layer HEVC streams whose VPS produces an empty {@code layerInfos} list crash
 * {@code FragmentedMp4Extractor} with {@code ExoPlaybackException: Source error}.</p>
 *
 * <p>Because {@code HevcConfig.parseImpl} never copies the {@code hvcC} array header byte
 * into {@code initializationData} ({@code csd-0}), changing only the offending array's
 * 6-bit {@code nal_unit_type} field from {@code 39} ({@code PREFIX_SEI}) to {@code 40}
 * ({@code SUFFIX_SEI}) avoids the buggy 3D-SEI branch while keeping the exact MP4 byte length,
 * box sizes, {@code sidx}/chunk offsets, and {@code csd-0} payload passed to {@code MediaCodec}
 * bit-for-bit identical. Genuine multi-layer MV-HEVC streams ({@code !layerInfos.isEmpty()})
 * are left untouched.</p>
 */
@UnstableApi
public final class HevcInitSanitizer {

    private static final int TYPE_FTYP = 0x66747970; // "ftyp"
    private static final int TYPE_STYP = 0x73747970; // "styp"
    private static final int TYPE_MOOV = 0x6D6F6F76; // "moov"
    private static final int TYPE_TRAK = 0x7472616B; // "trak"
    private static final int TYPE_MDIA = 0x6D646961; // "mdia"
    private static final int TYPE_MINF = 0x6D696E66; // "minf"
    private static final int TYPE_STBL = 0x7374626C; // "stbl"
    private static final int TYPE_STSD = 0x73747364; // "stsd"
    private static final int TYPE_HVC1 = 0x68766331; // "hvc1"
    private static final int TYPE_HEV1 = 0x68657631; // "hev1"
    private static final int TYPE_DVH1 = 0x64766831; // "dvh1"
    private static final int TYPE_DVHE = 0x64766865; // "dvhe"
    private static final int TYPE_ENCV = 0x656E6376; // "encv"
    private static final int TYPE_HVCC = 0x68766343; // "hvcC"
    private static final int TYPE_LHVC = 0x6C687643; // "lhvC"
    private static final int TYPE_MOOF = 0x6D6F6F66; // "moof"
    private static final int TYPE_MDAT = 0x6D646174; // "mdat"
    private static final int TYPE_SIDX = 0x73696478; // "sidx"
    private static final int TYPE_FREE = 0x66726565; // "free"
    private static final int TYPE_SKIP = 0x736B6970; // "skip"
    private static final int TYPE_WIDE = 0x77696465; // "wide"
    private static final int TYPE_PDIN = 0x7064696E; // "pdin"
    private static final int TYPE_META = 0x6D657461; // "meta"

    private static final int NAL_UNIT_TYPE_VPS = 32;
    private static final int NAL_UNIT_TYPE_PREFIX_SEI = 39;
    private static final int NAL_UNIT_TYPE_SUFFIX_SEI = 40;
    private static final int VISUAL_SAMPLE_ENTRY_FIXED_BYTES = 78;

    private HevcInitSanitizer() {}

    static final class TopLevelProbe {
        static final int NEED_MORE = 0;
        static final int MOOV_READY = 1;
        static final int GIVE_UP = 2;

        final int status;
        final int moovStart;
        final int moovEnd;
        final int desiredBufferLimit;

        private TopLevelProbe(int status, int moovStart, int moovEnd, int desiredBufferLimit) {
            this.status = status;
            this.moovStart = moovStart;
            this.moovEnd = moovEnd;
            this.desiredBufferLimit = desiredBufferLimit;
        }

        static TopLevelProbe needMore(int desiredBufferLimit) {
            return new TopLevelProbe(NEED_MORE, -1, -1, desiredBufferLimit);
        }

        static TopLevelProbe moovReady(int moovStart, int moovEnd) {
            return new TopLevelProbe(MOOV_READY, moovStart, moovEnd, moovEnd);
        }

        static TopLevelProbe giveUp() {
            return new TopLevelProbe(GIVE_UP, -1, -1, 0);
        }
    }

    /**
     * Probes top-level ISO BMFF boxes in {@code data[0..length)} to decide whether
     * {@code moov} is fully buffered, more bytes are needed, or buffering should stop.
     */
    static TopLevelProbe probeTopLevel(byte[] data, int length, int maxBufferBytes) {
        if (data == null || length < 0 || maxBufferBytes <= 0) {
            return TopLevelProbe.giveUp();
        }
        int pos = 0;
        while (true) {
            if (pos + 8 > length) {
                return TopLevelProbe.needMore(Math.min(maxBufferBytes, Math.max(pos + 8, 4096)));
            }
            long size32 = readUint32(data, pos);
            int type = readInt32(data, pos + 4);
            if (pos == 0 && !isKnownTopLevelBoxType(type)) {
                return TopLevelProbe.giveUp();
            }
            long boxSize;
            int headerSize;
            if (size32 == 1L) {
                if (pos + 16 > length) {
                    return TopLevelProbe.needMore(Math.min(maxBufferBytes, Math.max(pos + 16, 4096)));
                }
                boxSize = readInt64(data, pos + 8);
                headerSize = 16;
            } else if (size32 == 0L) {
                return TopLevelProbe.giveUp();
            } else {
                boxSize = size32;
                headerSize = 8;
            }
            if (boxSize < headerSize) {
                return TopLevelProbe.giveUp();
            }
            if (type == TYPE_MDAT || type == TYPE_MOOF) {
                return TopLevelProbe.giveUp();
            }
            long boxEndLong = pos + boxSize;
            if (boxEndLong > maxBufferBytes || boxEndLong > Integer.MAX_VALUE) {
                return TopLevelProbe.giveUp();
            }
            int boxEnd = (int) boxEndLong;
            if (type == TYPE_MOOV) {
                if (length >= boxEnd) {
                    return TopLevelProbe.moovReady(pos, boxEnd);
                }
                return TopLevelProbe.needMore(boxEnd);
            }
            pos = boxEnd;
            if (pos >= length) {
                if (pos + 8 > maxBufferBytes) {
                    return TopLevelProbe.giveUp();
                }
                return TopLevelProbe.needMore(Math.min(maxBufferBytes, Math.max(pos + 64, 4096)));
            }
        }
    }

    /**
     * Scans top-level ISO BMFF boxes within {@code data[offset .. offset + length)}
     * and sanitizes any {@code moov} box in-place.
     *
     * @return number of offending {@code hvcC}/{@code lhvC} SEI arrays patched
     */
    public static int sanitizeInPlace(byte[] data, int offset, int length) {
        if (data == null || offset < 0 || length < 8 || offset > data.length - length) {
            return 0;
        }
        int end = offset + length;
        int pos = offset;
        int patched = 0;
        while (pos + 8 <= end) {
            int boxEnd = readBoxEnd(data, pos, end);
            if (boxEnd <= pos) {
                break;
            }
            int type = readInt32(data, pos + 4);
            if (type == TYPE_MOOV) {
                patched += sanitizeMoovInPlace(data, pos, boxEnd);
            }
            pos = boxEnd;
        }
        return patched;
    }

    /**
     * Sanitizes a single complete {@code moov} box spanning {@code data[moovStart .. moovEnd)}.
     */
    static int sanitizeMoovInPlace(byte[] data, int moovStart, int moovEnd) {
        if (data == null || moovStart < 0 || moovEnd > data.length || moovStart + 8 > moovEnd) {
            return 0;
        }
        int payloadStart = boxPayloadStart(data, moovStart, moovEnd);
        if (payloadStart < 0) {
            return 0;
        }
        return scanContainer(data, payloadStart, moovEnd, TYPE_MOOV, 0);
    }

    /**
     * Directly sanitizes an {@code hvcC} or {@code lhvC} box payload (excluding the 8-byte box header).
     */
    public static int sanitizeHevcConfigPayloadInPlace(
            byte[] data, int payloadStart, int payloadEnd, boolean isLhvC) {
        if (data == null || payloadStart < 0 || payloadEnd > data.length || payloadStart >= payloadEnd) {
            return 0;
        }
        ConfigResult result = sanitizeHevcConfigInternal(data, payloadStart, payloadEnd, isLhvC, null);
        return result.patchedCount;
    }

    private static int scanContainer(byte[] data, int start, int end, int containerType, int depth) {
        if (depth > 8 || start >= end) {
            return 0;
        }
        int pos = start;
        int patched = 0;
        while (pos + 8 <= end) {
            int boxEnd = readBoxEnd(data, pos, end);
            if (boxEnd <= pos) {
                break;
            }
            int type = readInt32(data, pos + 4);
            int payloadStart = boxPayloadStart(data, pos, boxEnd);
            if (payloadStart >= 0 && payloadStart < boxEnd) {
                if ((containerType == TYPE_MOOV && type == TYPE_TRAK)
                        || (containerType == TYPE_TRAK && type == TYPE_MDIA)
                        || (containerType == TYPE_MDIA && type == TYPE_MINF)
                        || (containerType == TYPE_MINF && type == TYPE_STBL)) {
                    patched += scanContainer(data, payloadStart, boxEnd, type, depth + 1);
                } else if (containerType == TYPE_STBL && type == TYPE_STSD) {
                    patched += scanStsd(data, payloadStart, boxEnd);
                }
            }
            pos = boxEnd;
        }
        return patched;
    }

    private static int scanStsd(byte[] data, int payloadStart, int boxEnd) {
        // FullBox: 4 bytes version/flags + 4 bytes entry_count
        int pos = payloadStart + 8;
        if (pos > boxEnd) {
            return 0;
        }
        int patched = 0;
        while (pos + 8 <= boxEnd) {
            int entryEnd = readBoxEnd(data, pos, boxEnd);
            if (entryEnd <= pos) {
                break;
            }
            int entryType = readInt32(data, pos + 4);
            if (isHevcSampleEntry(entryType)) {
                int entryPayload = boxPayloadStart(data, pos, entryEnd);
                if (entryPayload >= 0 && entryPayload + VISUAL_SAMPLE_ENTRY_FIXED_BYTES < entryEnd) {
                    patched += scanVisualSampleEntryChildren(
                            data, entryPayload + VISUAL_SAMPLE_ENTRY_FIXED_BYTES, entryEnd);
                }
            }
            pos = entryEnd;
        }
        return patched;
    }

    private static int scanVisualSampleEntryChildren(byte[] data, int start, int end) {
        int pos = start;
        int patched = 0;
        NalUnitUtil.H265VpsData entryVps = null;
        while (pos + 8 <= end) {
            int boxEnd = readBoxEnd(data, pos, end);
            if (boxEnd <= pos) {
                break;
            }
            int type = readInt32(data, pos + 4);
            int payloadStart = boxPayloadStart(data, pos, boxEnd);
            if (payloadStart >= 0 && payloadStart < boxEnd) {
                if (type == TYPE_HVCC) {
                    ConfigResult res = sanitizeHevcConfigInternal(data, payloadStart, boxEnd, false, null);
                    patched += res.patchedCount;
                    if (res.vpsData != null) {
                        entryVps = res.vpsData;
                    }
                } else if (type == TYPE_LHVC) {
                    ConfigResult res = sanitizeHevcConfigInternal(data, payloadStart, boxEnd, true, entryVps);
                    patched += res.patchedCount;
                }
            }
            pos = boxEnd;
        }
        return patched;
    }

    private static final class ConfigResult {
        final int patchedCount;
        @Nullable final NalUnitUtil.H265VpsData vpsData;

        ConfigResult(int patchedCount, @Nullable NalUnitUtil.H265VpsData vpsData) {
            this.patchedCount = patchedCount;
            this.vpsData = vpsData;
        }
    }

    private static ConfigResult sanitizeHevcConfigInternal(
            byte[] data,
            int payloadStart,
            int payloadEnd,
            boolean isLhvC,
            @Nullable NalUnitUtil.H265VpsData initialVps) {
        // Matches HevcConfig.parseImpl:
        // lhvC skips 4 bytes + 1 byte lengthSizeMinusOne -> numOfArrays at +5
        // hvcC skips 21 bytes + 1 byte lengthSizeMinusOne -> numOfArrays at +22
        int numArraysOffset = payloadStart + (isLhvC ? 5 : 22);
        if (numArraysOffset >= payloadEnd) {
            return new ConfigResult(0, initialVps);
        }
        int numberOfArrays = data[numArraysOffset] & 0xFF;
        int pos = numArraysOffset + 1;
        NalUnitUtil.H265VpsData vpsData = initialVps;
        int patched = 0;

        for (int i = 0; i < numberOfArrays; i++) {
            if (pos + 3 > payloadEnd) {
                break;
            }
            int arrayHeaderPos = pos;
            int arrayHeader = data[pos] & 0xFF;
            int nalUnitType = arrayHeader & 0x3F;
            int numberOfNalUnits = readUint16(data, pos + 1);
            pos += 3;

            for (int j = 0; j < numberOfNalUnits; j++) {
                if (pos + 2 > payloadEnd) {
                    return new ConfigResult(patched, vpsData);
                }
                int naluLen = readUint16(data, pos);
                pos += 2;
                if (pos + naluLen > payloadEnd) {
                    return new ConfigResult(patched, vpsData);
                }
                if (nalUnitType == NAL_UNIT_TYPE_VPS && j == 0) {
                    try {
                        vpsData = NalUnitUtil.parseH265VpsNalUnit(data, pos, pos + naluLen);
                    } catch (RuntimeException ignored) {
                        // Preserve previous vpsData if VPS is malformed.
                    }
                } else if (nalUnitType == NAL_UNIT_TYPE_PREFIX_SEI
                        && j == 0
                        && vpsData != null
                        && vpsData.layerInfos.isEmpty()) {
                    boolean triggersBug = false;
                    try {
                        triggersBug = NalUnitUtil.parseH265Sei3dRefDisplayInfo(
                                data, pos, pos + naluLen) != null;
                    } catch (RuntimeException ignored) {
                        triggersBug = false;
                    }
                    if (triggersBug) {
                        data[arrayHeaderPos] = (byte) ((arrayHeader & 0xC0) | NAL_UNIT_TYPE_SUFFIX_SEI);
                        patched++;
                    }
                }
                pos += naluLen;
            }
        }
        return new ConfigResult(patched, vpsData);
    }

    private static boolean isKnownTopLevelBoxType(int type) {
        return type == TYPE_FTYP
                || type == TYPE_STYP
                || type == TYPE_MOOV
                || type == TYPE_FREE
                || type == TYPE_SKIP
                || type == TYPE_WIDE
                || type == TYPE_PDIN
                || type == TYPE_META
                || type == TYPE_SIDX
                || type == TYPE_MOOF
                || type == TYPE_MDAT;
    }

    private static boolean isHevcSampleEntry(int type) {
        return type == TYPE_HVC1
                || type == TYPE_HEV1
                || type == TYPE_DVH1
                || type == TYPE_DVHE
                || type == TYPE_ENCV;
    }

    private static int readBoxEnd(byte[] data, int pos, int limit) {
        if (pos + 8 > limit) {
            return -1;
        }
        long size32 = readUint32(data, pos);
        long boxSize;
        int headerSize;
        if (size32 == 1L) {
            if (pos + 16 > limit) {
                return -1;
            }
            boxSize = readInt64(data, pos + 8);
            headerSize = 16;
        } else if (size32 == 0L) {
            return limit;
        } else {
            boxSize = size32;
            headerSize = 8;
        }
        if (boxSize < headerSize) {
            return -1;
        }
        long end = pos + boxSize;
        if (end > limit) {
            return -1;
        }
        return (int) end;
    }

    private static int boxPayloadStart(byte[] data, int pos, int boxEnd) {
        if (pos + 8 > boxEnd) {
            return -1;
        }
        long size32 = readUint32(data, pos);
        int headerSize = (size32 == 1L) ? 16 : 8;
        return (pos + headerSize <= boxEnd) ? (pos + headerSize) : -1;
    }

    private static int readUint16(byte[] data, int pos) {
        return ((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF);
    }

    private static int readInt32(byte[] data, int pos) {
        return ((data[pos] & 0xFF) << 24)
                | ((data[pos + 1] & 0xFF) << 16)
                | ((data[pos + 2] & 0xFF) << 8)
                | (data[pos + 3] & 0xFF);
    }

    private static long readUint32(byte[] data, int pos) {
        return readInt32(data, pos) & 0xFFFFFFFFL;
    }

    private static long readInt64(byte[] data, int pos) {
        return (((long) readInt32(data, pos)) << 32) | (readInt32(data, pos + 4) & 0xFFFFFFFFL);
    }
}
