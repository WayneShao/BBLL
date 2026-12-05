package com.xx.blbl.playback.media3;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;

/**
 * Load error handling policy tailored for Bilibili's signed CDN streams.
 *
 * <p>Bilibili play URLs carry a signed {@code deadline} (typically 2 hours). Once
 * expired, every mirror returned in the same play-info batch rejects new HTTP
 * requests with 403/410. Retrying the exact same expired URLs through Media3's
 * default backoff (1s + 2s + 3s) cannot recover and only adds ~6 seconds of dead
 * stall before the upper layer can refresh the play URL. Failing fast on 401/403/410
 * lets the player immediately request fresh signed URLs and resume seamlessly.</p>
 */
@UnstableApi
public final class BbllLoadErrorHandlingPolicy extends DefaultLoadErrorHandlingPolicy {

    private static final int MAX_CAUSE_DEPTH = 8;

    public BbllLoadErrorHandlingPolicy() {
        super();
    }

    @Override
    public long getRetryDelayMsFor(LoadErrorInfo loadErrorInfo) {
        int statusCode = extractHttpResponseCode(loadErrorInfo != null ? loadErrorInfo.exception : null);
        if (isAuthOrExpiryHttpStatus(statusCode)) {
            return C.TIME_UNSET;
        }
        return super.getRetryDelayMsFor(loadErrorInfo);
    }

    /** Returns true for HTTP status codes indicating signed-URL expiration or auth rejection. */
    public static boolean isAuthOrExpiryHttpStatus(int statusCode) {
        return statusCode == 401 || statusCode == 403 || statusCode == 410;
    }

    /**
     * Walks the cause chain (bounded against cycles) and returns the first
     * {@link HttpDataSource.InvalidResponseCodeException} HTTP status code, or {@code -1}
     * when none is present.
     */
    public static int extractHttpResponseCode(@Nullable Throwable error) {
        Throwable cursor = error;
        for (int depth = 0; cursor != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if (cursor instanceof HttpDataSource.InvalidResponseCodeException) {
                return ((HttpDataSource.InvalidResponseCodeException) cursor).responseCode;
            }
            Throwable next = cursor.getCause();
            if (next == cursor) {
                break;
            }
            cursor = next;
        }
        return -1;
    }
}
