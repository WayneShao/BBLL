package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.HttpUtil;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * OkHttp-backed {@link HttpDataSource} using a shared connection pool so
 * video/audio DASH requests reuse TLS sessions and HTTP/2 connections.
 */
@UnstableApi
public final class OkHttpHttpDataSource extends BaseDataSource implements HttpDataSource {

    private static volatile OkHttpClient sharedClient;

    private final Call.Factory callFactory;
    private final RequestProperties defaultRequestProperties;
    private final RequestProperties requestProperties = new RequestProperties();

    @Nullable
    private DataSpec dataSpec;
    @Nullable
    private Call activeCall;
    @Nullable
    private Response response;
    @Nullable
    private InputStream responseByteStream;
    private boolean opened;
    private long bytesToRead;
    private long bytesRead;

    public static OkHttpClient sharedClient() {
        OkHttpClient local = sharedClient;
        if (local == null) {
            synchronized (OkHttpHttpDataSource.class) {
                local = sharedClient;
                if (local == null) {
                    local = new OkHttpClient.Builder()
                            .connectionPool(new ConnectionPool(8, 5, TimeUnit.MINUTES))
                            .connectTimeout(6, TimeUnit.SECONDS)
                            .readTimeout(15, TimeUnit.SECONDS)
                            .followRedirects(true)
                            .followSslRedirects(true)
                            .build();
                    sharedClient = local;
                }
            }
        }
        return local;
    }

    public static final class Factory implements HttpDataSource.Factory {
        private final Call.Factory callFactory;
        private final RequestProperties defaultRequestProperties = new RequestProperties();

        public Factory(Call.Factory callFactory) {
            this.callFactory = callFactory;
        }

        @Override
        public Factory setDefaultRequestProperties(Map<String, String> defaultRequestProperties) {
            this.defaultRequestProperties.clearAndSet(defaultRequestProperties);
            return this;
        }

        @Override
        public OkHttpHttpDataSource createDataSource() {
            return new OkHttpHttpDataSource(callFactory, defaultRequestProperties);
        }
    }

    private OkHttpHttpDataSource(Call.Factory callFactory, RequestProperties defaultRequestProperties) {
        super(/* isNetwork= */ true);
        this.callFactory = callFactory;
        this.defaultRequestProperties = defaultRequestProperties;
    }

    @Override
    @Nullable
    public Uri getUri() {
        if (response != null) {
            return Uri.parse(response.request().url().toString());
        }
        return dataSpec != null ? dataSpec.uri : null;
    }

    @Override
    public int getResponseCode() {
        return response == null ? -1 : response.code();
    }

    @Override
    public Map<String, List<String>> getResponseHeaders() {
        return response == null ? Collections.emptyMap() : response.headers().toMultimap();
    }

    @Override
    public void setRequestProperty(String name, String value) {
        requestProperties.set(name, value);
    }

    @Override
    public void clearRequestProperty(String name) {
        requestProperties.remove(name);
    }

    @Override
    public void clearAllRequestProperties() {
        requestProperties.clear();
    }

    @Override
    public long open(DataSpec dataSpec) throws HttpDataSourceException {
        this.dataSpec = dataSpec;
        this.bytesRead = 0L;
        this.bytesToRead = 0L;
        transferInitializing(dataSpec);

        Request request = makeRequest(dataSpec);
        Response resp;
        ResponseBody body;
        try {
            Call call = callFactory.newCall(request);
            this.activeCall = call;
            resp = call.execute();
            this.response = resp;
            body = resp.body();
            this.responseByteStream = body != null ? body.byteStream() : null;
        } catch (IOException e) {
            throw HttpDataSourceException.createForIOException(e, dataSpec, HttpDataSourceException.TYPE_OPEN);
        }

        int code = resp.code();
        if (!resp.isSuccessful()) {
            if (code == 416) {
                long documentSize = HttpUtil.getDocumentSize(resp.header("Content-Range"));
                if (dataSpec.position == documentSize) {
                    opened = true;
                    transferStarted(dataSpec);
                    return dataSpec.length != C.LENGTH_UNSET ? dataSpec.length : 0L;
                }
            }
            byte[] errorBody = new byte[0];
            if (body != null) {
                try {
                    errorBody = body.bytes();
                } catch (IOException ignored) {
                    // Best effort.
                }
            }
            Map<String, List<String>> headers = resp.headers().toMultimap();
            closeConnectionQuietly();
            throw new InvalidResponseCodeException(
                    code, resp.message(), null, headers, dataSpec, errorBody);
        }

        long bytesToSkip = (code == 200 && dataSpec.position != 0L) ? dataSpec.position : 0L;
        if (dataSpec.length != C.LENGTH_UNSET) {
            bytesToRead = dataSpec.length;
        } else {
            long contentLength = body != null ? body.contentLength() : C.LENGTH_UNSET;
            bytesToRead = contentLength != C.LENGTH_UNSET ? (contentLength - bytesToSkip) : C.LENGTH_UNSET;
        }

        opened = true;
        transferStarted(dataSpec);

        try {
            skipFully(bytesToSkip, dataSpec);
        } catch (HttpDataSourceException e) {
            closeConnectionQuietly();
            throw e;
        }

        return bytesToRead;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws HttpDataSourceException {
        if (length == 0) {
            return 0;
        }
        try {
            if (bytesToRead != C.LENGTH_UNSET) {
                long remaining = bytesToRead - bytesRead;
                if (remaining == 0L) {
                    return C.RESULT_END_OF_INPUT;
                }
                length = (int) Math.min(length, remaining);
            }
            InputStream in = responseByteStream;
            if (in == null) {
                return C.RESULT_END_OF_INPUT;
            }
            int read = in.read(buffer, offset, length);
            if (read == -1) {
                return C.RESULT_END_OF_INPUT;
            }
            bytesRead += read;
            bytesTransferred(read);
            return read;
        } catch (IOException e) {
            throw HttpDataSourceException.createForIOException(
                    e, dataSpec, HttpDataSourceException.TYPE_READ);
        }
    }

    @Override
    public void close() {
        if (opened) {
            opened = false;
            transferEnded();
        }
        closeConnectionQuietly();
    }

    private Request makeRequest(DataSpec dataSpec) {
        Request.Builder builder = new Request.Builder().url(dataSpec.uri.toString());
        Map<String, String> headers = new HashMap<>();
        headers.putAll(defaultRequestProperties.getSnapshot());
        headers.putAll(requestProperties.getSnapshot());
        headers.putAll(dataSpec.httpRequestHeaders);
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            builder.header(entry.getKey(), entry.getValue());
        }
        String rangeHeader = HttpUtil.buildRangeRequestHeader(dataSpec.position, dataSpec.length);
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader);
        } else if (needsOpenRangeHeader(dataSpec.uri.toString(), dataSpec.position,
                dataSpec.length, findHeaderIgnoreCase(headers, "Range"))) {
            // Overseas Bilibili nodes (e.g. upos-sz-mirrorcosov.bilivideo.com)
            // answer a range-less full-body GET with HTTP 567, which Media3
            // surfaces as a source error. Media3 omits Range for the first VOD
            // packet (position 0, unknown length), so ask for the open range
            // explicitly; seeks, known-length reads and playlists keep
            // Media3's own headers.
            builder.header("Range", "bytes=0-");
        }
        if (!dataSpec.isFlagSet(DataSpec.FLAG_ALLOW_GZIP)) {
            builder.header("Accept-Encoding", "identity");
        }
        return builder.get().build();
    }

    /**
     * Whether an open {@code Range: bytes=0-} header must be synthesized for
     * this request.
     *
     * @param uriString       request URI, used to detect playlists
     * @param position        byte offset requested by Media3
     * @param length          byte count requested by Media3
     * @param rangeHeaderValue existing Range value, if any (case-insensitive match)
     */
    static boolean needsOpenRangeHeader(String uriString, long position, long length,
                                        @Nullable String rangeHeaderValue) {
        if (rangeHeaderValue != null) {
            return false;
        }
        if (position != 0L || length != C.LENGTH_UNSET) {
            return false;
        }
        return !isPlaylistUri(uriString);
    }

    /** HLS/DASH manifests are text playlists, never byte-range media. */
    static boolean isPlaylistUri(String uriString) {
        if (uriString == null) {
            return false;
        }
        int end = uriString.length();
        int query = uriString.indexOf('?');
        if (query >= 0) {
            end = query;
        }
        int fragment = uriString.indexOf('#');
        if (fragment >= 0 && fragment < end) {
            end = fragment;
        }
        String path = uriString.substring(0, end).toLowerCase(Locale.US);
        return path.endsWith(".m3u8") || path.endsWith(".mpd");
    }

    @Nullable
    private static String findHeaderIgnoreCase(Map<String, String> headers, String name) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (name.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private void skipFully(long bytesToSkip, DataSpec dataSpec) throws HttpDataSourceException {
        if (bytesToSkip == 0L) return;
        byte[] skipBuffer = new byte[4096];
        InputStream in = responseByteStream;
        while (bytesToSkip > 0L) {
            try {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedIOException();
                }
                int readLength = (int) Math.min(bytesToSkip, skipBuffer.length);
                int read = in != null ? in.read(skipBuffer, 0, readLength) : -1;
                if (read == -1) {
                    throw new HttpDataSourceException(
                            dataSpec,
                            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                            HttpDataSourceException.TYPE_OPEN);
                }
                bytesToSkip -= read;
                bytesTransferred(read);
            } catch (IOException e) {
                if (e instanceof HttpDataSourceException) {
                    throw (HttpDataSourceException) e;
                }
                throw HttpDataSourceException.createForIOException(
                        e, dataSpec, HttpDataSourceException.TYPE_OPEN);
            }
        }
    }

    private void closeConnectionQuietly() {
        Call call = activeCall;
        activeCall = null;
        if (call != null) {
            call.cancel();
        }
        Response resp = response;
        response = null;
        responseByteStream = null;
        if (resp != null) {
            try {
                resp.close();
            } catch (Throwable ignored) {
                // Best effort.
            }
        }
    }
}
