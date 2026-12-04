package com.xx.blbl.network;

import java.io.IOException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * OkHttp application interceptor enforcing {@link RiskControlCooldown}.
 *
 * <p>Peeks at most 8 KiB of JSON responses to detect top-level {@code -352}/
 * {@code -412} or non-empty {@code v_voucher} without consuming normal streams
 * or logging cookies/bodies.</p>
 */
public final class RiskControlInterceptor implements Interceptor {

    private static final long PEEK_LIMIT_BYTES = 8192L;
    private static final Pattern CODE_PATTERN = Pattern.compile("\"code\"\\s*:\\s*(-?\\d+)");
    private static final Pattern VOUCHER_PATTERN = Pattern.compile("\"v_voucher\"\\s*:\\s*\"([^\"]+)\"");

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
        long remaining = cooldown.checkBeforeRequest(group);
        if (remaining > 0L) {
            throw new RiskControlException(group, 429, -352, remaining, false);
        }

        Response response;
        try {
            response = chain.proceed(request);
        } catch (IOException e) {
            cooldown.recordTransportError(group);
            throw e;
        }

        int httpCode = response.code();
        if (httpCode == 412) {
            long retryAfter = parseRetryAfter(response.header("Retry-After"));
            response.close();
            long sec = cooldown.recordBlocked(group, retryAfter);
            throw new RiskControlException(group, 412, -412, sec, true);
        }

        if (httpCode == 200 && isJsonResponse(response)) {
            try {
                ResponseBody peek = response.peekBody(PEEK_LIMIT_BYTES);
                String sample = peek.string();
                int bizCode = detectBlockedBusinessCode(sample);
                if (bizCode != 0) {
                    long retryAfter = parseRetryAfter(response.header("Retry-After"));
                    response.close();
                    long sec = cooldown.recordBlocked(group, retryAfter);
                    throw new RiskControlException(group, 200, bizCode, sec, true);
                }
            } catch (RiskControlException rce) {
                throw rce;
            } catch (Exception ignored) {
                // Never break normal responses if peek fails
            }
        }

        cooldown.recordSuccess(group);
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

    static int detectBlockedBusinessCode(String sample) {
        if (sample == null || sample.isEmpty()) return 0;
        Matcher cm = CODE_PATTERN.matcher(sample);
        if (!cm.find()) return 0;
        int code;
        try {
            code = Integer.parseInt(cm.group(1));
        } catch (NumberFormatException e) {
            return 0;
        }
        if (code == -352 || code == -412) {
            return code;
        }
        if (code == 0) {
            Matcher vm = VOUCHER_PATTERN.matcher(sample);
            if (vm.find() && !vm.group(1).trim().isEmpty()) {
                return -352;
            }
        }
        return 0;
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
