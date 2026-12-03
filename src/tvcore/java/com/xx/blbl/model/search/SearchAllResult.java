package com.xx.blbl.model.search;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class SearchAllResult implements Serializable {

    @SerializedName("data")
    private List<SearchItemModel> data;

    @SerializedName("result_type")
    private String result_type = "";

    public final List<SearchItemModel> getData() {
        return this.data;
    }

    public final String getResult_type() {
        return this.result_type;
    }

    public final void setData(List<SearchItemModel> list) {
        this.data = list;
    }

    public final void setResult_type(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.result_type = str;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("SearchAllResult(result_type='");
        sb.append(this.result_type);
        sb.append("', data=");
        return sb.append(this.data).append(')').toString();
    }
}
