package com.xx.blbl.model.subtitle;

import java.io.Serializable;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class SubtitleInfoModel implements Serializable {

    @SerializedName("id")
    private String id = "";

    @SerializedName("lan_doc")
    private String lan_doc = "";

    @SerializedName("lan")
    private String lan = "";

    @SerializedName("subtitle_url")
    private String subtitle_url = "";

    @SerializedName("type")
    private Integer type;

    @SerializedName("ai_type")
    private Integer ai_type;

    @SerializedName("ai_status")
    private Integer ai_status;

    public final Integer getType() {
        return this.type;
    }

    public final void setType(Integer type) {
        this.type = type;
    }

    public final Integer getAi_type() {
        return this.ai_type;
    }

    public final void setAi_type(Integer ai_type) {
        this.ai_type = ai_type;
    }

    public final Integer getAi_status() {
        return this.ai_status;
    }

    public final void setAi_status(Integer ai_status) {
        this.ai_status = ai_status;
    }

    public final String getId() {
        return this.id;
    }

    public final String getLan() {
        return this.lan;
    }

    public final String getLan_doc() {
        return this.lan_doc;
    }

    public final String getSubtitle_url() {
        return this.subtitle_url;
    }

    public final void setId(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.id = str;
    }

    public final void setLan(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.lan = str;
    }

    public final void setLan_doc(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.lan_doc = str;
    }

    public final void setSubtitle_url(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.subtitle_url = str;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("SubtitleInfoModel(id='");
        sb.append(this.id);
        sb.append("', lan_doc='");
        sb.append(this.lan_doc);
        sb.append("', lan='");
        sb.append(this.lan);
        sb.append("', subtitle_url='");
        return sb.append(this.subtitle_url).append("')").toString();
    }
}
