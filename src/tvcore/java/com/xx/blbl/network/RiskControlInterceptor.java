package com.xx.blbl.network;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.util.Locale;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * OkHttp application interceptor enforcing {@link RiskControlCooldown}.
 *
 * <p>Peeks at most 8 KiB of JSON responses to detect a top-level
 * {@code -352}/{@code -412}/{@code -509}/{@code -799} code or a non-empty
 * {@code v_voucher} (top-level, under {@code data}, under {@code result}, or in
 * {@code result.video_info}) without consuming normal streams or logging
 * cookies/bodies. The sample is parsed as JSON instead of pattern-matched, so a
 * nested {@code "code":-352} inside a payload object can never trip the
 * cooldown.</p>
 */
public final class RiskControlInterceptor implements Interceptor {

    private static final long PEEK_LIMIT_BYTES = 8192L;

    private final RiskControlCooldown cooldown;

    public RiskControlInterceptor(RiskControlCooldown cooldown) {
        this.cooldown = cooldown;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String group = RiskControlCooldown.classifyGroup(request.url());
        if (group == null) {
            return chain.proceed(request);
        }
        RiskControlCooldown.AcquireResult permit = cooldown.checkAndAcquire(group);
        if (permit.blocked) {
            throw new RiskControlException(group, 429, -352,
                    Math.max(1L, (permit.retryAfterMs + 999L) / 1000L), false);
        }

        Response response;
        try {
            response = chain.proceed(request);
        } catch (IOException e) {
            cooldown.recordTransportFailure(permit);
            throw e;
        }

        int httpCode = response.code();
        if (httpCode == 412 || httpCode == 429) {
            long retryAfter = parseRetryAfter(response.header("Retry-After"));
            response.close();
            long sec = cooldown.recordRiskControl(group, retryAfter);
            throw new RiskControlException(group, httpCode,
                    httpCode == 429 ? -509 : -412, sec, true);
        }

        if (httpCode == 200 && isJsonResponse(response)) {
            try {
                ResponseBody peek = response.peekBody(PEEK_LIMIT_BYTES);
                String sample = peek.string();
                int bizCode = detectBlockedBusinessCode(sample);
                if (bizCode != 0) {
                    long retryAfter = parseRetryAfter(response.header("Retry-After"));
                    response.close();
                    long sec = cooldown.recordRiskControl(group, retryAfter);
                    throw new RiskControlException(group, 200, bizCode, sec, true);
                }
            } catch (RiskControlException rce) {
                throw rce;
            } catch (Exception ignored) {
                // Never break normal responses if peek fails
            }
        }

        cooldown.recordSuccess(permit);
        return response;
    }

    private static boolean isJsonResponse(Response response) {
        ResponseBody body = response.body();
        if (body == null) return false;
        MediaType mt = body.contentType();
        if (mt == null) return false;
        String sub = mt.subtype().toLowerCase(Locale.US);
        return sub.contains("json");
    }

    /**
     * Reads only top-level fields from the sampled body. A truncated or
     * non-JSON sample is treated as harmless (no trigger) so that a large or
     * broken payload cannot start a cooldown by accident.
     */
    static int detectBlockedBusinessCode(String sample) {
        if (sample == null || sample.isEmpty()) return 0;
        Integer topLevelCode = null;
        boolean voucher = false;
        try {
            JsonReader reader = new JsonReader(new StringReader(sample));
            reader.setLenient(true);
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if ("code".equals(name)) {
                    topLevelCode = readIntOrNull(reader);
                } else if ("v_voucher".equals(name)) {
                    if (isNonEmptyString(reader)) {
                        voucher = true;
                    }
                } else if ("data".equals(name)) {
                    if (scanVoucherObject(reader, false)) {
                        voucher = true;
                    }
                } else if ("result".equals(name)) {
                    if (scanVoucherObject(reader, true)) {
                        voucher = true;
                    }
                } else {
                    reader.skipValue();
                }
            }
            reader.endObject();
        } catch (Exception truncatedOrMalformed) {
            return 0;
        }
        if (topLevelCode != null) {
            int code = topLevelCode;
            if (code == -352 || code == -412 || code == -509 || code == -799) {
                return code;
            }
        }
        if (voucher) {
            return -352;
        }
        return 0;
    }

    /**
     * Looks only for a challenge voucher inside a single nested envelope object.
     * Nested business codes stay ignored, matching the existing data contract.
     */
    private static boolean scanVoucherObject(JsonReader reader, boolean includeVideoInfo) throws IOException {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue();
            return false;
        }
        boolean voucher = false;
        reader.beginObject();
        while (reader.hasNext()) {
            String nested = reader.nextName();
            if ("v_voucher".equals(nested)) {
                if (isNonEmptyString(reader)) {
                    voucher = true;
                }
            } else if (includeVideoInfo && "video_info".equals(nested)
                    && reader.peek() == JsonToken.BEGIN_OBJECT) {
                reader.beginObject();
                while (reader.hasNext()) {
                    String infoName = reader.nextName();
                    if ("v_voucher".equals(infoName)) {
                        if (isNonEmptyString(reader)) {
                            voucher = true;
                        }
                    } else {
                        reader.skipValue();
                    }
                }
                reader.endObject();
            } else {
                reader.skipValue();
            }
        }
        reader.endObject();
        return voucher;
    }

    private static Integer readIntOrNull(JsonReader reader) throws IOException {
        JsonToken token = reader.peek();
        if (token == JsonToken.NUMBER) {
            long value = reader.nextLong();
            if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
                return (int) value;
            }
            return null;
        }
        if (token == JsonToken.NULL) {
            reader.nextNull();
            return null;
        }
        reader.skipValue();
        return null;
    }

    private static boolean isNonEmptyString(JsonReader reader) throws IOException {
        JsonToken token = reader.peek();
        if (token != JsonToken.STRING) {
            if (token != JsonToken.NULL) {
                reader.skipValue();
            } else {
                reader.nextNull();
            }
            return false;
        }
        String value = reader.nextString();
        return value != null && !value.trim().isEmpty();
    }

    private static long parseRetryAfter(String header) {
        if (header == null || header.trim().isEmpty()) return 0L;
        try {
            return Long.parseLong(header.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
