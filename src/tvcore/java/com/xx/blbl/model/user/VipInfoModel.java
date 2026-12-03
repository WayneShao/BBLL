package com.xx.blbl.model.user;

import java.io.Serializable;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class VipInfoModel implements Serializable {

    @SerializedName("text")
    private String text = "";

    @SerializedName("label_theme")
    private String label_theme = "";

    public final String getLabel_theme() {
        return this.label_theme;
    }

    public final String getText() {
        return this.text;
    }

    public final void setLabel_theme(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.label_theme = str;
    }

    public final void setText(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.text = str;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("VipInfoModel(text='");
        sb.append(this.text);
        sb.append("', label_theme='");
        return sb.append(this.label_theme).append("')").toString();
    }
}
