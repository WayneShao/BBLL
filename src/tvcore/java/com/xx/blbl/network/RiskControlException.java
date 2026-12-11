package com.xx.blbl.network;

import java.io.IOException;

/** Structured exception thrown by {@link RiskControlInterceptor} on HTTP 412 / 429 or -352 / -412 / -509 / -799. */
public final class RiskControlException extends IOException {

    private final String group;
    private final int httpStatus;
    private final int businessCode;
    private final long remainingSeconds;
    private final boolean freshTrigger;

    public RiskControlException(String group, int httpStatus, int businessCode,
                                long remainingSeconds, boolean freshTrigger) {
        super("请求暂时受限，请在 " + Math.max(1L, remainingSeconds) + " 秒后重试");
        this.group = group;
        this.httpStatus = httpStatus;
        this.businessCode = businessCode;
        this.remainingSeconds = Math.max(1L, remainingSeconds);
        this.freshTrigger = freshTrigger;
    }

    public String getGroup() { return group; }
    public int getHttpStatus() { return httpStatus; }
    public int getBusinessCode() { return businessCode; }
    public long getRemainingSeconds() { return remainingSeconds; }
    public boolean isFreshTrigger() { return freshTrigger; }

    public String userMessage() {
        return "请求暂时受限，请在 " + remainingSeconds + " 秒后重试";
    }
}
