package com.xx.blbl.model.series;

import java.io.Serializable;
import java.util.Objects;

/* JADX INFO: loaded from: classes.dex */
public final class AllSeriesFilterOption implements Serializable {
    private String title = "";
    private String value = "";

    public final String getTitle() {
        return this.title;
    }

    public final String getValue() {
        return this.value;
    }

    public final void setTitle(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.title = str;
    }

    public final void setValue(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.value = str;
    }
}
