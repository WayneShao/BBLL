package com.xx.blbl.model.player;

import java.io.Serializable;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class WatchingTotalNumberModel implements Serializable {

    @SerializedName("total")
    private String total = "";

    @SerializedName("count")
    private String count = "";

    public final String getCount() {
        return this.count;
    }

    public final String getTotal() {
        return this.total;
    }

    public final void setCount(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.count = str;
    }

    public final void setTotal(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.total = str;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("WatchingTotalNumberModel(total='");
        sb.append(this.total);
        sb.append("', count='");
        return sb.append(this.count).append("')").toString();
    }
}
