package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.util.Objects;

/* JADX INFO: loaded from: classes.dex */
public final class BaseBaseResponse {

    @SerializedName("code")
    private int code;

    @SerializedName("message")
    private String message = "";

    public final int getCode() {
        return this.code;
    }

    public final String getMessage() {
        return this.message;
    }

    public final void setCode(int i4) {
        this.code = i4;
    }

    public final void setMessage(String str) {
        this.message = Objects.requireNonNull(str, "<set-?>");
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("BaseBaseResponse(code=");
        sb.append(this.code);
        sb.append(", message='");
        sb.append(this.message);
        sb.append("')");
        return sb.toString();
    }
}
