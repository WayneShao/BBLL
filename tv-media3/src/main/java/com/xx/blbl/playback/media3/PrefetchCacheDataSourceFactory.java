package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * {@link DataSource.Factory} that serves prefetched byte ranges from
 * {@link SkipPrefetchCache} with zero network latency on {@code open()}, then
 * lazily opens the upstream {@link DataSource} (e.g. {@link FallbackDataSourceFactory})
 * at the exact continuation byte offset once the cached slice is drained.
 *
 * <p>Requests that miss the cache delegate straight through to {@code upstream}
 * unchanged.</p>
 */
@UnstableApi
public final class PrefetchCacheDataSourceFactory implements DataSource.Factory {

    private final DataSource.Factory upstreamFactory;
    private final SkipPrefetchCache cache;
    private final String trackKey;

    public PrefetchCacheDataSourceFactory(
            DataSource.Factory upstreamFactory,
            SkipPrefetchCache cache,
            String trackKey) {
        this.upstreamFactory = upstreamFactory;
        this.cache = cache;
        this.trackKey = trackKey;
    }

    @Override
    public DataSource createDataSource() {
        return new PrefetchCacheDataSource(upstreamFactory.createDataSource(), cache, trackKey);
    }

    private static final class PrefetchCacheDataSource implements DataSource {
        private final DataSource upstream;
        private final SkipPrefetchCache cache;
        private final String trackKey;

        @Nullable private DataSpec openSpec;
        @Nullable private SkipPrefetchCache.Entry activeEntry;
        private boolean upstreamOpened;
        private long currentPosition;
        private long bytesRemaining;

        PrefetchCacheDataSource(DataSource upstream, SkipPrefetchCache cache, String trackKey) {
            this.upstream = upstream;
            this.cache = cache;
            this.trackKey = trackKey;
        }

        @Override
        public void addTransferListener(TransferListener transferListener) {
            upstream.addTransferListener(transferListener);
        }

        @Override
        public long open(DataSpec dataSpec) throws IOException {
            resetLocalState();
            this.openSpec = dataSpec;

            SkipPrefetchCache.Entry hit = null;
            if (dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET
                    && dataSpec.httpBody == null
                    && dataSpec.position >= 0L) {
                hit = cache.findMatch(trackKey, dataSpec.position);
            }

            if (hit == null) {
                long length = upstream.open(dataSpec);
                this.upstreamOpened = true;
                this.currentPosition = dataSpec.position;
                this.bytesRemaining = length;
                return length;
            }

            this.activeEntry = hit;
            this.currentPosition = dataSpec.position;
            if (dataSpec.length != C.LENGTH_UNSET) {
                long len = dataSpec.length;
                if (hit.totalResourceLength != C.LENGTH_UNSET) {
                    long avail = Math.max(0L, hit.totalResourceLength - dataSpec.position);
                    len = Math.min(len, avail);
                }
                this.bytesRemaining = len;
                return len;
            }
            if (hit.totalResourceLength != C.LENGTH_UNSET) {
                long avail = Math.max(0L, hit.totalResourceLength - dataSpec.position);
                this.bytesRemaining = avail;
                return avail;
            }
            this.bytesRemaining = C.LENGTH_UNSET;
            return C.LENGTH_UNSET;
        }

        @Override
        public int read(byte[] buffer, int offset, int readLength) throws IOException {
            if (readLength == 0) {
                return 0;
            }
            if (bytesRemaining == 0L) {
                return C.RESULT_END_OF_INPUT;
            }

            SkipPrefetchCache.Entry entry = this.activeEntry;
            if (entry != null) {
                long cacheEnd = entry.endByteExclusive();
                if (currentPosition < cacheEnd) {
                    int availInCache = (int) Math.min(cacheEnd - currentPosition, Integer.MAX_VALUE);
                    int toCopy = Math.min(readLength, availInCache);
                    if (bytesRemaining != C.LENGTH_UNSET) {
                        toCopy = (int) Math.min(toCopy, bytesRemaining);
                    }
                    if (toCopy <= 0) {
                        return C.RESULT_END_OF_INPUT;
                    }
                    int srcOffset = (int) (currentPosition - entry.startByte);
                    System.arraycopy(entry.data, srcOffset, buffer, offset, toCopy);
                    currentPosition += toCopy;
                    if (bytesRemaining != C.LENGTH_UNSET) {
                        bytesRemaining -= toCopy;
                    }
                    return toCopy;
                }
                // Cached slice exhausted — seamlessly transition to upstream continuation.
                this.activeEntry = null;
                if (bytesRemaining == 0L || openSpec == null) {
                    return C.RESULT_END_OF_INPUT;
                }
                long continuationLength = (openSpec.length != C.LENGTH_UNSET)
                        ? bytesRemaining
                        : C.LENGTH_UNSET;
                DataSpec continuation = openSpec.buildUpon()
                        .setPosition(currentPosition)
                        .setLength(continuationLength)
                        .build();
                long upstreamLength = upstream.open(continuation);
                this.upstreamOpened = true;
                if (upstreamLength == 0L) {
                    this.bytesRemaining = 0L;
                    return C.RESULT_END_OF_INPUT;
                }
                if (this.bytesRemaining == C.LENGTH_UNSET && upstreamLength != C.LENGTH_UNSET) {
                    this.bytesRemaining = upstreamLength;
                }
            }

            if (!upstreamOpened) {
                return C.RESULT_END_OF_INPUT;
            }
            int maxRead = readLength;
            if (bytesRemaining != C.LENGTH_UNSET) {
                maxRead = (int) Math.min(readLength, bytesRemaining);
            }
            if (maxRead <= 0) {
                return C.RESULT_END_OF_INPUT;
            }
            int bytesRead = upstream.read(buffer, offset, maxRead);
            if (bytesRead == C.RESULT_END_OF_INPUT) {
                this.bytesRemaining = 0L;
                return C.RESULT_END_OF_INPUT;
            }
            if (bytesRead > 0) {
                currentPosition += bytesRead;
                if (bytesRemaining != C.LENGTH_UNSET) {
                    bytesRemaining -= bytesRead;
                }
            }
            return bytesRead;
        }

        @Nullable
        @Override
        public Uri getUri() {
            if (upstreamOpened) {
                Uri uri = upstream.getUri();
                if (uri != null) {
                    return uri;
                }
            }
            return openSpec != null ? openSpec.uri : null;
        }

        @Override
        public Map<String, List<String>> getResponseHeaders() {
            if (upstreamOpened) {
                return upstream.getResponseHeaders();
            }
            return Collections.emptyMap();
        }

        @Override
        public void close() throws IOException {
            resetLocalState();
            if (upstreamOpened) {
                upstreamOpened = false;
                upstream.close();
            }
        }

        private void resetLocalState() {
            this.openSpec = null;
            this.activeEntry = null;
            this.currentPosition = 0L;
            this.bytesRemaining = 0L;
        }
    }
}
