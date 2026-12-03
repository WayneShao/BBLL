package com.xx.blbl.network.chat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import org.brotli.dec.BrotliInputStream;

/**
 * Bilibili live chat WebSocket framing.
 *
 * <p>Every WebSocket binary message is a sequence of frames. A frame starts with
 * a 16 byte header, all integers big-endian:</p>
 *
 * <pre>
 *   0  int32   total length of the frame, header included
 *   4  int16   header length (16)
 *   6  int16   protocol version: 0/1 plain, 2 gzip or zlib, 3 Brotli
 *   8  int32   operation: 2 heartbeat, 3 heartbeat reply, 5 notification,
 *              7 auth, 8 auth reply
 *  12  int32   sequence
 * </pre>
 *
 * <p>Frames with protocol version 2 or 3 carry a compressed frame stream, so
 * decoding is recursive. A truncated or malformed frame is dropped together
 * with the rest of the message instead of throwing at the socket listener.</p>
 *
 * <p>Protocol version 2 is documented as zlib (deflate). Historic clients used
 * gzip, and the server still emits both, so the decoder sniffs the gzip magic
 * bytes and falls back to zlib. Brotli uses the published Google decoder
 * {@code org.brotli:dec:0.1.2} ({@code org.brotli.dec.BrotliInputStream},
 * Apache License 2.0).</p>
 */
final class DanmakuCodec {

    static final int HEADER_LENGTH = 16;

    static final int OP_HEARTBEAT = 2;
    static final int OP_HEARTBEAT_REPLY = 3;
    static final int OP_NOTIFICATION = 5;
    static final int OP_AUTH = 7;
    static final int OP_AUTH_REPLY = 8;

    /**
     * Plain JSON frames use protocol version 1, as the shipped client did for
     * its auth and heartbeat packets. The decoder treats anything other than 2
     * or 3 as plain, so historic version 0 frames still decode.
     */
    private static final int PROTOCOL_PLAIN = 1;
    private static final int PROTOCOL_GZIP = 2;
    private static final int PROTOCOL_BROTLI = 3;

    /** Guards against a compressed frame that expands into another frame stream forever. */
    private static final int MAX_DECODE_DEPTH = 4;

    /** Upper bound for one decompressed payload, so a corrupt frame cannot exhaust the heap. */
    private static final int MAX_PAYLOAD_BYTES = 8 * 1024 * 1024;

    private static final int SEQUENCE = 1;

    private static final byte[] GZIP_MAGIC = {(byte) 0x1f, (byte) 0x8b};

    private DanmakuCodec() {
    }

    /**
     * Packs a UTF-8 JSON payload into a plain frame.
     *
     * @param payload application payload such as the auth model JSON
     * @param operation frame operation, for example {@link #OP_AUTH}
     */
    static byte[] pack(String payload, int operation) {
        byte[] body = payload.getBytes(StandardCharsets.UTF_8);
        byte[] frame = new byte[HEADER_LENGTH + body.length];
        writeInt(frame, 0, frame.length);
        writeShort(frame, 4, HEADER_LENGTH);
        writeShort(frame, 6, PROTOCOL_PLAIN);
        writeInt(frame, 8, operation);
        writeInt(frame, 12, SEQUENCE);
        System.arraycopy(body, 0, frame, HEADER_LENGTH, body.length);
        return frame;
    }

    /**
     * Splits one WebSocket message into UTF-8 payload strings, decompressing
     * protocol 2 and 3 frames.
     *
     * <p>Returns an empty list for a null, empty, truncated or malformed
     * message. Frames decoded before the damage are kept.</p>
     */
    static List<String> unpack(byte[] message) {
        if (message == null || message.length < HEADER_LENGTH) {
            return Collections.emptyList();
        }
        List<String> payloads = new ArrayList<>();
        appendFrames(message, 0, payloads);
        return payloads;
    }

    private static void appendFrames(byte[] data, int depth, List<String> out) {
        if (depth > MAX_DECODE_DEPTH || data == null || data.length < HEADER_LENGTH) {
            return;
        }
        int offset = 0;
        while (offset + HEADER_LENGTH <= data.length) {
            int totalLength = readInt(data, offset);
            int headerLength = readShort(data, offset + 4);
            int protocol = readShort(data, offset + 6);

            if (totalLength < HEADER_LENGTH
                    || headerLength < HEADER_LENGTH
                    || headerLength > totalLength
                    || totalLength > data.length - offset) {
                // Truncated or corrupt: frame boundaries are lost from here on.
                return;
            }

            int bodyLength = totalLength - headerLength;
            byte[] body = new byte[bodyLength];
            System.arraycopy(data, offset + headerLength, body, 0, bodyLength);

            if (protocol == PROTOCOL_GZIP || protocol == PROTOCOL_BROTLI) {
                byte[] decoded = decompress(protocol, body);
                if (decoded == null) {
                    return;
                }
                if (looksLikeFrame(decoded)) {
                    appendFrames(decoded, depth + 1, out);
                } else {
                    out.add(new String(decoded, StandardCharsets.UTF_8));
                }
            } else {
                out.add(new String(body, StandardCharsets.UTF_8));
            }

            offset += totalLength;
        }
    }

    /**
     * A compressed body may contain a nested frame stream or a bare JSON
     * document. Only a plausible 16 byte header is treated as a frame stream.
     */
    private static boolean looksLikeFrame(byte[] data) {
        if (data.length < HEADER_LENGTH) {
            return false;
        }
        int totalLength = readInt(data, 0);
        int headerLength = readShort(data, 4);
        int protocol = readShort(data, 6);
        return headerLength >= HEADER_LENGTH
                && totalLength >= headerLength
                && totalLength <= data.length
                && protocol >= 0
                && protocol <= PROTOCOL_BROTLI;
    }

    private static byte[] decompress(int protocol, byte[] body) {
        try (InputStream input = openDecompressor(protocol, body)) {
            return readFully(input);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static InputStream openDecompressor(int protocol, byte[] body) throws IOException {
        ByteArrayInputStream source = new ByteArrayInputStream(body);
        if (protocol == PROTOCOL_BROTLI) {
            return new BrotliInputStream(source);
        }
        if (isGzip(body)) {
            return new GZIPInputStream(source);
        }
        return new InflaterInputStream(source);
    }

    private static boolean isGzip(byte[] body) {
        return body.length >= GZIP_MAGIC.length
                && body[0] == GZIP_MAGIC[0]
                && body[1] == GZIP_MAGIC[1];
    }

    private static byte[] readFully(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (output.size() + read > MAX_PAYLOAD_BYTES) {
                throw new IOException("decompressed danmaku payload exceeds " + MAX_PAYLOAD_BYTES + " bytes");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static int readShort(byte[] data, int offset) {
        return ((data[offset] & 0xff) << 8) | (data[offset + 1] & 0xff);
    }

    private static int readInt(byte[] data, int offset) {
        return ((data[offset] & 0xff) << 24)
                | ((data[offset + 1] & 0xff) << 16)
                | ((data[offset + 2] & 0xff) << 8)
                | (data[offset + 3] & 0xff);
    }

    private static void writeShort(byte[] data, int offset, int value) {
        data[offset] = (byte) (value >> 8);
        data[offset + 1] = (byte) value;
    }

    private static void writeInt(byte[] data, int offset, int value) {
        data[offset] = (byte) (value >> 24);
        data[offset + 1] = (byte) (value >> 16);
        data[offset + 2] = (byte) (value >> 8);
        data[offset + 3] = (byte) value;
    }
}
