package com.xx.blbl.model;

import java.io.Serializable;
import java.util.Objects;

/* JADX INFO: loaded from: classes.dex */
public final class SettingModel implements Serializable {
    private String info;
    private String title;

    public SettingModel() {
        this.title = "";
        this.info = "";
    }

    public SettingModel(String title, String info) {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(info, "info");
        this.title = title;
        this.info = info;
    }

    public final String getInfo() {
        return this.info;
    }

    public final String getTitle() {
        return this.title;
    }

    public final void setInfo(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.info = str;
    }

    public final void setTitle(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.title = str;
    }
}
