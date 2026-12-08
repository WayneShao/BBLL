package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * {@link DataSource.Factory} wrapper that inspects only the ISO BMFF {@code moov}
 * initialization prefix of byte-0 reads and runs {@link HevcInitSanitizer} in-place.
 *
 * <p>Reads starting at {@code dataSpec.position > 0} bypass buffering completely with
 * zero allocation or copy overhead. Non-MP4 streams and streams whose {@code moov}
 * appears after {@code mdat}/{@code moof} or exceeds {@link #MAX_INIT_BUFFER_BYTES}
 * stop buffering immediately after inspecting the leading box header.</p>
 */
@UnstableApi
public final class HevcSanitizingDataSourceFactory implements DataSource.Factory {

    static final int MAX_INIT_BUFFER_BYTES = 512 * 1024;
    private static final int INITIAL_BUFFER_BYTES = 4096;

    private final DataSource.Factory upstreamFactory;
    private final int maxInitBufferBytes;

    public HevcSanitizingDataSourceFactory(DataSource.Factory upstreamFactory) {
        this(upstreamFactory, MAX_INIT_BUFFER_BYTES);
    }

    HevcSanitizingDataSourceFactory(DataSource.Factory upstreamFactory, int maxInitBufferBytes) {
        if (upstreamFactory == null) {
            throw new IllegalArgumentException("upstreamFactory must not be null");
        }
        if (maxInitBufferBytes < 16) {
            throw new IllegalArgumentException("maxInitBufferBytes must be >= 16");
        }
        this.upstreamFactory = upstreamFactory;
        this.maxInitBufferBytes = maxInitBufferBytes;
    }

    @Override
    public DataSource createDataSource() {
        return new HevcSanitizingDataSource(upstreamFactory.createDataSource(), maxInitBufferBytes);
    }

    private static final class HevcSanitizingDataSource implements DataSource {
        private final DataSource upstream;
        private final int maxInitBufferBytes;

        @Nullable private byte[] prefixBuffer;
        private int prefixLength;
        private int prefixPos;
        private boolean upstreamEof;
        private boolean upstreamOpened;

        HevcSanitizingDataSource(DataSource upstream, int maxInitBufferBytes) {
            this.upstream = upstream;
            this.maxInitBufferBytes = maxInitBufferBytes;
        }

        @Override
        public void addTransferListener(TransferListener transferListener) {
            upstream.addTransferListener(transferListener);
        }

        @Override
        public long open(DataSpec dataSpec) throws IOException {
            resetBufferState();
            long length = upstream.open(dataSpec);
            upstreamOpened = true;
            if (dataSpec.position != 0L) {
                return length;
            }
            try {
                bufferAndSanitizeInitPrefix(dataSpec.length);
            } catch (IOException | RuntimeException e) {
                closeQuietly();
                throw e;
            }
            return length;
        }

        private void bufferAndSanitizeInitPrefix(long requestedLength) throws IOException {
            int hardCap = maxInitBufferBytes;
            if (requestedLength != C.LENGTH_UNSET && requestedLength >= 0L && requestedLength < hardCap) {
                hardCap = (int) requestedLength;
            }
            if (hardCap < 8) {
                return;
            }

            byte[] buf = new byte[Math.min(INITIAL_BUFFER_BYTES, hardCap)];
            int len = 0;
            int desiredLimit = Math.min(INITIAL_BUFFER_BYTES, hardCap);

            while (len < hardCap) {
                if (len >= buf.length) {
                    int nextCap = Math.min(hardCap, Math.max(desiredLimit, buf.length * 2));
                    if (nextCap <= buf.length) {
                        break;
                    }
                    buf = Arrays.copyOf(buf, nextCap);
                }
                int targetEnd = Math.min(buf.length, Math.max(desiredLimit, Math.min(hardCap, len + 1024)));
                int toRead = targetEnd - len;
                if (toRead <= 0) {
                    break;
                }
                int read = upstream.read(buf, len, toRead);
                if (read == C.RESULT_END_OF_INPUT) {
                    upstreamEof = true;
                    break;
                }
                if (read == 0) {
                    continue;
                }
                len += read;

                HevcInitSanitizer.TopLevelProbe probe =
                        HevcInitSanitizer.probeTopLevel(buf, len, hardCap);
                if (probe.status == HevcInitSanitizer.TopLevelProbe.MOOV_READY) {
                    HevcInitSanitizer.sanitizeMoovInPlace(buf, probe.moovStart, probe.moovEnd);
                    break;
                }
                if (probe.status == HevcInitSanitizer.TopLevelProbe.GIVE_UP) {
                    break;
                }
                desiredLimit = Math.min(hardCap, Math.max(desiredLimit, probe.desiredBufferLimit));
            }

            if (len > 0) {
                this.prefixBuffer = buf;
                this.prefixLength = len;
                this.prefixPos = 0;
            }
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (length == 0) {
                return 0;
            }
            if (prefixBuffer != null && prefixPos < prefixLength) {
                int toCopy = Math.min(length, prefixLength - prefixPos);
                System.arraycopy(prefixBuffer, prefixPos, buffer, offset, toCopy);
                prefixPos += toCopy;
                if (prefixPos >= prefixLength) {
                    prefixBuffer = null;
                    prefixLength = 0;
                    prefixPos = 0;
                }
                return toCopy;
            }
            if (upstreamEof) {
                return C.RESULT_END_OF_INPUT;
            }
            return upstream.read(buffer, offset, length);
        }

        @Nullable
        @Override
        public Uri getUri() {
            return upstream.getUri();
        }

        @Override
        public Map<String, List<String>> getResponseHeaders() {
            Map<String, List<String>> headers = upstream.getResponseHeaders();
            return headers != null ? headers : Collections.<String, List<String>>emptyMap();
        }

        @Override
        public void close() throws IOException {
            resetBufferState();
            if (upstreamOpened) {
                upstreamOpened = false;
                upstream.close();
            }
        }

        private void closeQuietly() {
            resetBufferState();
            if (upstreamOpened) {
                upstreamOpened = false;
                try {
                    upstream.close();
                } catch (IOException ignored) {
                    // Preserve primary open exception.
                }
            }
        }

        private void resetBufferState() {
            prefixBuffer = null;
            prefixLength = 0;
            prefixPos = 0;
            upstreamEof = false;
        }
    }
}
