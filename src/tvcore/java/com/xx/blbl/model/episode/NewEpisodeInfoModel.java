package com.xx.blbl.model.episode;

import java.io.Serializable;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class NewEpisodeInfoModel implements Serializable {

    @SerializedName("id")
    private long id;

    @SerializedName("desc")
    private String desc = "";

    @SerializedName("title")
    private String title = "";

    public final String getDesc() {
        return this.desc;
    }

    public final long getId() {
        return this.id;
    }

    public final String getTitle() {
        return this.title;
    }

    public final void setDesc(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.desc = str;
    }

    public final void setId(long j7) {
        this.id = j7;
    }

    public final void setTitle(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.title = str;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("NewEpisodeInfoModel(desc='");
        sb.append(this.desc);
        sb.append("', id=");
        sb.append(this.id);
        sb.append(", title='");
        return sb.append(this.title).append("')").toString();
    }
}
