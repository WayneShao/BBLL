package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;
import com.xx.blbl.playback.diagnostics.AppFileLog;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@link DataSource.Factory} that fails over across an ordered list of
 * candidate mirror URLs when opening a stream fails (e.g. TLS timeout, 403,
 * slow dead mirror). Once a backup succeeds, subsequent range reads on the same
 * media source start directly on that mirror.
 */
@UnstableApi
public final class FallbackDataSourceFactory implements DataSource.Factory {

    /** Notified with the exact URL that {@code open()} succeeded on. */
    public interface OpenedUrlListener {
        void onUrlOpened(String url);
    }

    private final DataSource.Factory upstreamFactory;
    private final List<String> candidates;
    private final AtomicInteger preferredIndex = new AtomicInteger(0);
    private final OpenedUrlListener openedUrlListener;

    FallbackDataSourceFactory(DataSource.Factory upstreamFactory, List<String> candidates) {
        this(upstreamFactory, candidates, null);
    }

    FallbackDataSourceFactory(DataSource.Factory upstreamFactory, List<String> candidates,
            OpenedUrlListener openedUrlListener) {
        this.upstreamFactory = upstreamFactory;
        this.candidates = new ArrayList<>(candidates);
        this.openedUrlListener = openedUrlListener;
    }

    @Override
    public DataSource createDataSource() {
        return new FallbackDataSource(upstreamFactory.createDataSource(), candidates,
                preferredIndex, openedUrlListener);
    }

    private static final class FallbackDataSource implements DataSource {
        private final DataSource upstream;
        private final List<String> candidates;
        private final AtomicInteger preferredIndex;
        private final OpenedUrlListener openedUrlListener;
        private boolean opened;

        FallbackDataSource(DataSource upstream, List<String> candidates,
                AtomicInteger preferredIndex, OpenedUrlListener openedUrlListener) {
            this.upstream = upstream;
            this.candidates = candidates;
            this.preferredIndex = preferredIndex;
            this.openedUrlListener = openedUrlListener;
        }

        @Override
        public void addTransferListener(TransferListener transferListener) {
            upstream.addTransferListener(transferListener);
        }

        @Override
        public long open(DataSpec dataSpec) throws IOException {
            if (candidates.size() <= 1) {
                long len = upstream.open(dataSpec);
                opened = true;
                notifyOpened(candidates.isEmpty()
                        ? String.valueOf(dataSpec.uri) : candidates.get(0));
                return len;
            }
            int count = candidates.size();
            int start = Math.max(0, Math.min(preferredIndex.get(), count - 1));
            IOException lastError = null;
            for (int attempt = 0; attempt < count; attempt++) {
                int idx = (start + attempt) % count;
                String url = candidates.get(idx);
                DataSpec target = dataSpec.buildUpon().setUri(Uri.parse(url)).build();
                try {
                    long len = upstream.open(target);
                    opened = true;
                    notifyOpened(url);
                    if (idx != start) {
                        preferredIndex.set(idx);
                        AppFileLog.info("CDN", "FALLBACK_OK idx=" + idx
                                + " host=" + AppFileLog.hostOf(url));
                    }
                    return len;
                } catch (IOException e) {
                    lastError = e;
                    try {
                        upstream.close();
                    } catch (Throwable ignored) {
                        // Best effort before retry.
                    }
                    AppFileLog.warn("CDN", "OPEN_FAIL idx=" + idx
                            + " host=" + AppFileLog.hostOf(url)
                            + " err=" + e.getClass().getSimpleName()
                            + ":" + safeMsg(e));
                }
            }
            throw lastError != null ? lastError : new IOException("All candidate URLs failed");
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            return upstream.read(buffer, offset, length);
        }

        @Override
        @Nullable
        public Uri getUri() {
            return upstream.getUri();
        }

        @Override
        public Map<String, List<String>> getResponseHeaders() {
            return opened ? upstream.getResponseHeaders() : Collections.emptyMap();
        }

        @Override
        public void close() throws IOException {
            opened = false;
            upstream.close();
        }

        private void notifyOpened(String url) {
            if (this.openedUrlListener == null || url == null) {
                return;
            }
            try {
                this.openedUrlListener.onUrlOpened(url);
            } catch (RuntimeException ignored) {
                // Listener failures must never break playback.
            }
        }

        private static String safeMsg(Throwable t) {
            String msg = t.getMessage();
            if (msg == null) return "";
            int q = msg.indexOf('?');
            if (q >= 0) msg = msg.substring(0, q);
            return msg.length() > 80 ? msg.substring(0, 80) : msg;
        }
    }
}
