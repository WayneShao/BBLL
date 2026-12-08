package com.xx.blbl.playback.media3;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.ParsableByteArray;
import androidx.media3.container.NalUnitUtil;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.extractor.DefaultExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.HevcConfig;
import androidx.media3.extractor.PositionHolder;
import androidx.media3.extractor.SeekMap;
import androidx.media3.extractor.TrackOutput;
import androidx.media3.extractor.mp4.FragmentedMp4Extractor;
import androidx.media3.extractor.text.SubtitleParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class HevcInitSanitizerTest {

    // Minimal valid single-layer H.265 VPS NALU (nal_unit_type = 32 -> 0x40 0x01):
    // vps_max_layers_minus1 = 0 => NalUnitUtil.parseH265VpsNalUnit returns layerInfos.isEmpty() == true.
    private static byte[] buildSingleLayerVpsNalu() {
        BitWriter w = new BitWriter();
        // 2-byte HEVC NAL header: forbidden(0) + type(32 = 100000) + layerId(000000) + tidPlus1(001)
        w.writeBits(0, 1);
        w.writeBits(32, 6);
        w.writeBits(0, 6);
        w.writeBits(1, 3);
        // vps_video_parameter_set_id(4) = 0
        w.writeBits(0, 4);
        // vps_base_layer_internal_flag(1) = 1, vps_base_layer_available_flag(1) = 1
        w.writeBits(1, 1);
        w.writeBits(1, 1);
        // vps_max_layers_minus1(6) = 0 -> single layer!
        w.writeBits(0, 6);
        // vps_max_sub_layers_minus1(3) = 0
        w.writeBits(0, 3);
        // vps_temporal_id_nesting_flag(1) = 1, vps_reserved_0xffff_16bits(16) = 0xFFFF
        w.writeBits(1, 1);
        w.writeBits(0xFFFF, 16);
        // profile_tier_level(profilePresentFlag=1, maxNumSubLayersMinus1=0) = 12 bytes (96 bits)
        w.writeBits(0, 2); // general_profile_space
        w.writeBits(0, 1); // general_tier_flag
        w.writeBits(1, 5); // general_profile_idc = Main
        w.writeBits(0x60000000, 32); // general_profile_compatibility_flags
        w.writeBits(0x9000, 16); // constraint flags hi
        w.writeBits(0, 32); // constraint flags lo
        w.writeBits(120, 8); // general_level_idc = 4.0
        // vps_sub_layer_ordering_info_present_flag(1) = 0
        w.writeBits(0, 1);
        // for i = maxSubLayersMinus1..maxSubLayersMinus1: 3 x ue(0) = 1, 1, 1
        w.writeUe(0);
        w.writeUe(0);
        w.writeUe(0);
        // vps_max_layer_id(6) = 0
        w.writeBits(0, 6);
        // vps_num_layer_sets_minus1 = ue(0)
        w.writeUe(0);
        // vps_timing_info_present_flag(1) = 0, vps_extension_flag(1) = 0
        w.writeBits(0, 1);
        w.writeBits(0, 1);
        // RBSP trailing bits
        w.writeBits(1, 1);
        w.alignZero();
        return w.toByteArray();
    }

    // Minimal valid single-layer H.265 SPS NALU (nal_unit_type = 33 -> 0x42 0x01), 1920x1080 Main profile.
    private static byte[] buildSpsNalu() {
        BitWriter w = new BitWriter();
        w.writeBits(0, 1);
        w.writeBits(33, 6);
        w.writeBits(0, 6);
        w.writeBits(1, 3);
        w.writeBits(0, 4); // sps_video_parameter_set_id
        w.writeBits(0, 3); // sps_max_sub_layers_minus1
        w.writeBits(1, 1); // sps_temporal_id_nesting_flag
        // profile_tier_level (12 bytes)
        w.writeBits(0, 2);
        w.writeBits(0, 1);
        w.writeBits(1, 5);
        w.writeBits(0x60000000, 32);
        w.writeBits(0x9000, 16);
        w.writeBits(0, 32);
        w.writeBits(120, 8);
        w.writeUe(0); // sps_seq_parameter_set_id
        w.writeUe(1); // chroma_format_idc = 4:2:0
        w.writeUe(1920); // pic_width_in_luma_samples
        w.writeUe(1080); // pic_height_in_luma_samples
        w.writeBits(0, 1); // conformance_window_flag
        w.writeUe(0); // bit_depth_luma_minus8
        w.writeUe(0); // bit_depth_chroma_minus8
        w.writeUe(4); // log2_max_pic_order_cnt_lsb_minus4
        w.writeBits(0, 1); // sps_sub_layer_ordering_info_present_flag
        w.writeUe(1); // max_dec_pic_buffering_minus1
        w.writeUe(0); // max_num_reorder_pics
        w.writeUe(0); // max_latency_increase_plus1
        w.writeUe(0); // log2_min_luma_coding_block_size_minus3
        w.writeUe(3); // log2_diff_max_min_luma_coding_block_size
        w.writeUe(0); // log2_min_luma_transform_block_size_minus2
        w.writeUe(3); // log2_diff_max_min_luma_transform_block_size
        w.writeUe(0); // max_transform_hierarchy_depth_inter
        w.writeUe(0); // max_transform_hierarchy_depth_intra
        w.writeBits(0, 1); // scaling_list_enabled_flag
        w.writeBits(0, 1); // amp_enabled_flag
        w.writeBits(0, 1); // sample_adaptive_offset_enabled_flag
        w.writeBits(0, 1); // pcm_enabled_flag
        w.writeUe(0); // num_short_term_ref_pic_sets
        w.writeBits(0, 1); // long_term_ref_pics_present_flag
        w.writeBits(0, 1); // sps_temporal_mvp_enabled_flag
        w.writeBits(0, 1); // strong_intra_smoothing_enabled_flag
        w.writeBits(0, 1); // vui_parameters_present_flag
        w.writeBits(0, 1); // sps_extension_present_flag
        w.writeBits(1, 1); // RBSP stop bit
        w.alignZero();
        return w.toByteArray();
    }

    private static byte[] buildPpsNalu() {
        // Minimal H.265 PPS NALU (nal_unit_type = 34 -> 0x44 0x01)
        return new byte[] { 0x44, 0x01, (byte) 0xC1, 0x72, (byte) 0xB4, 0x62, 0x40 };
    }

    // H.265 PREFIX_SEI (nal_unit_type = 39 -> 0x4E 0x01) containing payloadType = 176
    // (3D Reference Displays Information SEI) that NalUnitUtil.parseH265Sei3dRefDisplayInfo parses as non-null.
    private static byte[] build3dRefDisplayPrefixSeiNalu() {
        BitWriter payload = new BitWriter();
        payload.writeUe(0); // prec_ref_display_width
        payload.writeBits(0, 1); // ref_viewing_distance_flag = 0
        payload.writeUe(0); // num_ref_displays_minus1 = 0
        // i = 0:
        payload.writeUe(0); // left_view_id[0]
        payload.writeUe(1); // right_view_id[0]
        payload.writeBits(1, 6); // exponent_ref_display_width[0] = 1 (not 0 and not 63)
        // mantissa bits: Math.max(0, exponent - 30 + prec) -> 0 bits for exp=1,prec=0;
        // plus ref_display_width_flag/shift flags + padding bytes so payloadSize is well-formed
        payload.writeBits(0, 1); // num_sample_shift_plus512_present_flag = 0
        payload.writeBits(0, 1); // three_dimensional_reference_displays_extension_flag = 0
        payload.alignZero();
        byte[] msg = payload.toByteArray();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // 2-byte HEVC NAL header: type = 39 (0x4E, 0x01)
        out.write(0x4E);
        out.write(0x01);
        // payloadType = 176
        out.write(176);
        // payloadSize
        out.write(msg.length);
        out.write(msg, 0, msg.length);
        // RBSP trailing stop bit
        out.write(0x80);
        return out.toByteArray();
    }

    // Ordinary non-3D PREFIX_SEI (payloadType = 5, user_data_unregistered)
    private static byte[] buildOrdinaryUserDataPrefixSeiNalu() {
        return new byte[] {
            0x4E, 0x01, 0x05, 0x04, 0x11, 0x22, 0x33, 0x44, (byte) 0x80
        };
    }

    private static byte[] buildHvccPayload(byte[] vps, byte[] sps, byte[] pps, byte[] seiNalu) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // 22-byte HEVCDecoderConfigurationRecord header
        out.write(1); // configurationVersion
        out.write(0x01); // general_profile_idc = 1
        out.write(new byte[] { 0x60, 0x00, 0x00, 0x00 }, 0, 4);
        out.write(new byte[] { (byte) 0x90, 0x00, 0x00, 0x00, 0x00, 0x00 }, 0, 6);
        out.write(120); // general_level_idc
        out.write(0xF0); out.write(0x00); // min_spatial_segmentation_idc
        out.write(0xFC); // parallelismType
        out.write(0xFD); // chromaFormat
        out.write(0xF8); // bitDepthLumaMinus8
        out.write(0xF8); // bitDepthChromaMinus8
        out.write(0x00); out.write(0x00); // avgFrameRate
        out.write(0x0F); // lengthSizeMinusOne = 3
        out.write(seiNalu != null ? 4 : 3); // numOfArrays

        writeHvccArray(out, 0xA0, vps); // completeness=1, type=32
        writeHvccArray(out, 0xA1, sps); // completeness=1, type=33
        writeHvccArray(out, 0xA2, pps); // completeness=1, type=34
        if (seiNalu != null) {
            writeHvccArray(out, 0xA7, seiNalu); // completeness=1, type=39 (0x80 | 39 = 0xA7)
        }
        return out.toByteArray();
    }

    private static void writeHvccArray(ByteArrayOutputStream out, int arrayHeader, byte[] nalu) {
        out.write(arrayHeader & 0xFF);
        out.write(0);
        out.write(1); // numNalus = 1
        out.write((nalu.length >>> 8) & 0xFF);
        out.write(nalu.length & 0xFF);
        out.write(nalu, 0, nalu.length);
    }

    private static byte[] buildMinimalFmp4Init(byte[] hvccPayload) {
        byte[] ftyp = box("ftyp", concat(
                ascii("isom"), int32(0x200), ascii("isom"), ascii("iso5"), ascii("hev1")));

        // Minimal mvhd (v0, 100 bytes payload)
        byte[] mvhdPayload = new byte[100];
        putInt32(mvhdPayload, 12, 1000); // timescale = 1000
        putInt32(mvhdPayload, 16, 33000); // duration = 33s
        putInt32(mvhdPayload, 20, 0x00010000); // rate 1.0
        mvhdPayload[24] = 0x01; // volume 1.0
        putInt32(mvhdPayload, 36, 0x00010000); // matrix
        putInt32(mvhdPayload, 52, 0x00010000);
        putInt32(mvhdPayload, 68, 0x40000000);
        putInt32(mvhdPayload, 96, 2); // next_track_id
        byte[] mvhd = box("mvhd", mvhdPayload);

        // Minimal tkhd (v0, 84 bytes payload)
        byte[] tkhdPayload = new byte[84];
        tkhdPayload[3] = 3; // flags enabled|in_movie
        putInt32(tkhdPayload, 12, 1); // track_id = 1
        putInt32(tkhdPayload, 20, 33000); // duration
        putInt32(tkhdPayload, 40, 0x00010000); // matrix
        putInt32(tkhdPayload, 56, 0x00010000);
        putInt32(tkhdPayload, 72, 0x40000000);
        putInt32(tkhdPayload, 76, 1920 << 16);
        putInt32(tkhdPayload, 80, 1080 << 16);
        byte[] tkhd = box("tkhd", tkhdPayload);

        // mdhd (v0, 24 bytes payload)
        byte[] mdhdPayload = new byte[24];
        putInt32(mdhdPayload, 12, 16000); // timescale
        putInt32(mdhdPayload, 16, 16000 * 33);
        byte[] mdhd = box("mdhd", mdhdPayload);

        // hdlr (vide)
        byte[] hdlr = box("hdlr", concat(
                new byte[8], ascii("vide"), new byte[12], new byte[] { 'V', 'i', 'd', 0 }));

        // hvc1 sample entry: 78 fixed bytes + hvcC child box
        byte[] visualFixed = new byte[78];
        visualFixed[7] = 1; // data_reference_index = 1
        visualFixed[24] = (byte) (1920 >> 8); visualFixed[25] = (byte) (1920 & 0xFF);
        visualFixed[26] = (byte) (1080 >> 8); visualFixed[27] = (byte) (1080 & 0xFF);
        putInt32(visualFixed, 28, 0x00480000);
        putInt32(visualFixed, 32, 0x00480000);
        visualFixed[41] = 1; // frame_count = 1
        visualFixed[75] = 0x18; // depth = 24
        visualFixed[76] = (byte) 0xFF; visualFixed[77] = (byte) 0xFF;

        byte[] hvccBox = box("hvcC", hvccPayload);
        byte[] hvc1Box = box("hvc1", concat(visualFixed, hvccBox));
        byte[] stsd = box("stsd", concat(new byte[4], int32(1), hvc1Box));
        byte[] stts = box("stts", new byte[8]);
        byte[] stsc = box("stsc", new byte[8]);
        byte[] stsz = box("stsz", new byte[12]);
        byte[] stco = box("stco", new byte[8]);
        byte[] stbl = box("stbl", concat(stsd, stts, stsc, stsz, stco));
        byte[] minf = box("minf", stbl);
        byte[] mdia = box("mdia", concat(mdhd, hdlr, minf));
        byte[] trak = box("trak", concat(tkhd, mdia));

        // mvex -> trex so FragmentedMp4Extractor accepts fragmented stream cleanly
        byte[] trexPayload = new byte[24];
        putInt32(trexPayload, 4, 1); // track_id = 1
        putInt32(trexPayload, 8, 1); // default_sample_description_index = 1
        byte[] mvex = box("mvex", box("trex", trexPayload));

        byte[] moov = box("moov", concat(mvhd, trak, mvex));
        return concat(ftyp, moov);
    }

    @Test
    public void reproducesMedia3CrashAndSanitizesHvccWithoutChangingCsd0OrLength() throws Exception {
        byte[] vps = buildSingleLayerVpsNalu();
        byte[] sps = buildSpsNalu();
        byte[] pps = buildPpsNalu();
        byte[] sei3d = build3dRefDisplayPrefixSeiNalu();

        // Confirm preconditions match Media3 1.5.1 crash state:
        NalUnitUtil.H265VpsData vpsData = NalUnitUtil.parseH265VpsNalUnit(vps, 0, vps.length);
        assertNotNull(vpsData);
        assertTrue("Single-layer VPS must have empty layerInfos", vpsData.layerInfos.isEmpty());
        assertNotNull("3D ref display SEI must parse non-null",
                NalUnitUtil.parseH265Sei3dRefDisplayInfo(sei3d, 0, sei3d.length));

        byte[] unsanitizedHvcc = buildHvccPayload(vps, sps, pps, sei3d);
        byte[] unsanitizedInit = buildMinimalFmp4Init(unsanitizedHvcc);

        // 1. Prove unsanitized payload crashes Media3 HevcConfig.parse AND FragmentedMp4Extractor!
        try {
            HevcConfig.parse(new ParsableByteArray(unsanitizedHvcc.clone()));
            fail("Expected Media3 HevcConfig.parse to throw IndexOutOfBoundsException");
        } catch (IndexOutOfBoundsException expected) {
            // Exact production crash in HevcConfig.parseImpl:250
        }
        try {
            extractTrackFormat(unsanitizedInit);
            fail("Expected FragmentedMp4Extractor to throw IndexOutOfBoundsException on unsanitized init");
        } catch (IndexOutOfBoundsException expected) {
            // Exact production crash in FragmentedMp4Extractor -> BoxParser -> HevcConfig
        }

        // 2. Sanitize in-place and verify identical byte length, identical csd-0, and clean parse!
        byte[] sanitizedInit = unsanitizedInit.clone();
        int patched = HevcInitSanitizer.sanitizeInPlace(sanitizedInit, 0, sanitizedInit.length);
        assertEquals(1, patched);
        assertEquals(unsanitizedInit.length, sanitizedInit.length);

        Format extracted = extractTrackFormat(sanitizedInit);
        assertNotNull(extracted);
        assertEquals(MimeTypes.VIDEO_H265, extracted.sampleMimeType);
        assertEquals(1920, extracted.width);
        assertEquals(1080, extracted.height);
        assertEquals(1, extracted.initializationData.size());

        // Verify csd-0 is bit-for-bit identical to startCode + VPS + SPS + PPS + SEI!
        byte[] expectedCsd0 = concat(
                NalUnitUtil.NAL_START_CODE, vps,
                NalUnitUtil.NAL_START_CODE, sps,
                NalUnitUtil.NAL_START_CODE, pps,
                NalUnitUtil.NAL_START_CODE, sei3d);
        assertArrayEquals(expectedCsd0, extracted.initializationData.get(0));
    }

    @Test
    public void dataSourceSanitizesChunkedByteZeroReadsAndContinuesSeamlessly() throws Exception {
        byte[] initMp4 = buildMinimalFmp4Init(buildHvccPayload(
                buildSingleLayerVpsNalu(), buildSpsNalu(), buildPpsNalu(), build3dRefDisplayPrefixSeiNalu()));
        byte[] trailingPayload = new byte[2048];
        for (int i = 0; i < trailingPayload.length; i++) {
            trailingPayload[i] = (byte) ((i * 31 + 7) & 0xFF);
        }
        byte[] fullStream = concat(initMp4, trailingPayload);

        // Upstream returns tiny 13-byte chunks to stress buffering across box headers and moov body
        DataSource.Factory upstream = () -> new ChunkedMemoryDataSource(fullStream, 13);
        HevcSanitizingDataSourceFactory factory = new HevcSanitizingDataSourceFactory(upstream);

        // A. Full read from position 0
        DataSource ds = factory.createDataSource();
        long opened = ds.open(new DataSpec(Uri.parse("https://upos.bilivideo.com/v.m4s")));
        assertEquals(fullStream.length, opened);
        byte[] actualFull = readAll(ds);
        ds.close();

        assertEquals(fullStream.length, actualFull.length);
        // Trailing media bytes after moov must be untouched
        assertArrayEquals(trailingPayload,
                Arrays.copyOfRange(actualFull, initMp4.length, actualFull.length));
        // Init prefix must now parse cleanly in FragmentedMp4Extractor
        Format extracted = extractTrackFormat(Arrays.copyOfRange(actualFull, 0, initMp4.length));
        assertNotNull(extracted);
        assertEquals(MimeTypes.VIDEO_H265, extracted.sampleMimeType);

        // B. Bounded init-only range request (position 0, length = initMp4.length)
        DataSource dsBounded = factory.createDataSource();
        long boundedOpened = dsBounded.open(new DataSpec.Builder()
                .setUri(Uri.parse("https://upos.bilivideo.com/v.m4s"))
                .setPosition(0)
                .setLength(initMp4.length)
                .build());
        assertEquals(initMp4.length, boundedOpened);
        byte[] actualBounded = readAll(dsBounded);
        dsBounded.close();
        assertEquals(initMp4.length, actualBounded.length);
        assertNotNull(extractTrackFormat(actualBounded));

        // C. Position > 0 read must pass through completely untouched
        DataSource dsMid = factory.createDataSource();
        dsMid.open(new DataSpec.Builder()
                .setUri(Uri.parse("https://upos.bilivideo.com/v.m4s"))
                .setPosition(initMp4.length)
                .setLength(512)
                .build());
        byte[] actualMid = readAll(dsMid);
        dsMid.close();
        assertArrayEquals(Arrays.copyOfRange(trailingPayload, 0, 512), actualMid);
    }

    @Test
    public void leavesOrdinarySeiAndNonMp4StreamsUntouched() throws Exception {
        // 1. Ordinary PREFIX_SEI (payloadType = 5, user_data_unregistered) -> 0 patches
        byte[] normalHvcc = buildHvccPayload(
                buildSingleLayerVpsNalu(), buildSpsNalu(), buildPpsNalu(), buildOrdinaryUserDataPrefixSeiNalu());
        byte[] normalInit = buildMinimalFmp4Init(normalHvcc);
        byte[] normalCopy = normalInit.clone();
        assertEquals(0, HevcInitSanitizer.sanitizeInPlace(normalCopy, 0, normalCopy.length));
        assertArrayEquals(normalInit, normalCopy);

        // 2. Non-MP4 FLV stream passes through byte-for-byte via DataSource
        byte[] flv = new byte[] { 'F', 'L', 'V', 1, 5, 0, 0, 0, 9, 0, 0, 0, 0, 1, 2, 3 };
        HevcSanitizingDataSourceFactory factory =
                new HevcSanitizingDataSourceFactory(() -> new ChunkedMemoryDataSource(flv, 5));
        DataSource ds = factory.createDataSource();
        ds.open(new DataSpec(Uri.parse("https://live.bilivideo.com/live.flv")));
        byte[] out = readAll(ds);
        ds.close();
        assertArrayEquals(flv, out);
        assertFalse(HevcInitSanitizer.probeTopLevel(flv, flv.length, 4096).status
                == HevcInitSanitizer.TopLevelProbe.MOOV_READY);
    }

    private static Format extractTrackFormat(byte[] initBytes) throws IOException {
        FragmentedMp4Extractor extractor = new FragmentedMp4Extractor(
                SubtitleParser.Factory.UNSUPPORTED,
                FragmentedMp4Extractor.FLAG_EMIT_RAW_SUBTITLE_DATA);
        final AtomicReference<Format> captured = new AtomicReference<>();
        extractor.init(new ExtractorOutput() {
            @Override
            public TrackOutput track(int id, int type) {
                return new TrackOutput() {
                    @Override
                    public void format(Format format) {
                        captured.set(format);
                    }

                    @Override
                    public int sampleData(androidx.media3.common.DataReader input, int length,
                            boolean allowEndOfInput, int sampleDataPart) {
                        return C.RESULT_END_OF_INPUT;
                    }

                    @Override
                    public void sampleData(ParsableByteArray data, int length, int sampleDataPart) {
                        data.skipBytes(length);
                    }

                    @Override
                    public void sampleMetadata(long timeUs, int flags, int size, int offset,
                            CryptoData cryptoData) {}
                };
            }

            @Override
            public void endTracks() {}

            @Override
            public void seekMap(SeekMap seekMap) {}
        });

        DataSource ds = new ChunkedMemoryDataSource(initBytes, initBytes.length);
        ds.open(new DataSpec(Uri.parse("memory://init.mp4")));
        DefaultExtractorInput input = new DefaultExtractorInput(ds, 0, initBytes.length);
        PositionHolder holder = new PositionHolder();
        int guard = 0;
        while (guard++ < 32) {
            int res = extractor.read(input, holder);
            if (res == androidx.media3.extractor.Extractor.RESULT_END_OF_INPUT || captured.get() != null) {
                break;
            }
        }
        ds.close();
        return captured.get();
    }

    private static byte[] readAll(DataSource ds) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[97];
        while (true) {
            int n = ds.read(buf, 0, buf.length);
            if (n == C.RESULT_END_OF_INPUT) {
                break;
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static final class ChunkedMemoryDataSource extends BaseDataSource {
        private final byte[] data;
        private final int maxChunk;
        private Uri uri;
        private int pos;
        private int remaining;

        ChunkedMemoryDataSource(byte[] data, int maxChunk) {
            super(false);
            this.data = data;
            this.maxChunk = Math.max(1, maxChunk);
        }

        @Override
        public long open(DataSpec dataSpec) {
            this.uri = dataSpec.uri;
            this.pos = (int) Math.min(dataSpec.position, data.length);
            int avail = data.length - this.pos;
            this.remaining = dataSpec.length == C.LENGTH_UNSET
                    ? avail
                    : (int) Math.min(avail, dataSpec.length);
            return this.remaining;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            if (length == 0) {
                return 0;
            }
            if (remaining <= 0) {
                return C.RESULT_END_OF_INPUT;
            }
            int toRead = Math.min(Math.min(length, remaining), maxChunk);
            System.arraycopy(data, pos, buffer, offset, toRead);
            pos += toRead;
            remaining -= toRead;
            return toRead;
        }

            @Override
        public Uri getUri() {
            return uri;
        }

        @Override
        public void close() {
            uri = null;
        }
    }

    private static final class BitWriter {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int currentByte;
        private int bitsInByte;

        void writeBits(int value, int count) {
            for (int i = count - 1; i >= 0; i--) {
                currentByte = (currentByte << 1) | ((value >>> i) & 1);
                bitsInByte++;
                if (bitsInByte == 8) {
                    out.write(currentByte);
                    currentByte = 0;
                    bitsInByte = 0;
                }
            }
        }

        void writeUe(int codeNum) {
            int val = codeNum + 1;
            int bits = 32 - Integer.numberOfLeadingZeros(val);
            writeBits(0, bits - 1);
            writeBits(val, bits);
        }

        void alignZero() {
            if (bitsInByte > 0) {
                currentByte <<= (8 - bitsInByte);
                out.write(currentByte);
                currentByte = 0;
                bitsInByte = 0;
            }
        }

        byte[] toByteArray() {
            return out.toByteArray();
        }
    }

    private static byte[] box(String type, byte[] payload) {
        byte[] out = new byte[8 + payload.length];
        putInt32(out, 0, out.length);
        byte[] t = ascii(type);
        System.arraycopy(t, 0, out, 4, 4);
        System.arraycopy(payload, 0, out, 8, payload.length);
        return out;
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] int32(int v) {
        byte[] b = new byte[4];
        putInt32(b, 0, v);
        return b;
    }

    private static void putInt32(byte[] dst, int offset, int v) {
        dst[offset] = (byte) (v >>> 24);
        dst[offset + 1] = (byte) (v >>> 16);
        dst[offset + 2] = (byte) (v >>> 8);
        dst[offset + 3] = (byte) v;
    }

    private static byte[] concat(byte[]... parts) {
        int total = 0;
        for (byte[] p : parts) {
            total += p.length;
        }
        byte[] out = new byte[total];
        int off = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, off, p.length);
            off += p.length;
        }
        return out;
    }
}
