package com.xx.blbl.model.live;


/* JADX INFO: loaded from: classes.dex */
public enum LiveQuality {
    Fluent(2, "流畅"),
    StandardDefinition(3, "高清"),
    HighDefinition(4, "原画");

    private static final java.util.List<LiveQuality> $ENTRIES = java.util.Collections.unmodifiableList(java.util.Arrays.asList(values()));
    private final int code;
    private final String showName;

    LiveQuality(int i4, String str) {
        this.code = i4;
        this.showName = str;
    }

    public static java.util.List<LiveQuality> getEntries() {
        return $ENTRIES;
    }

    public final int getCode() {
        return this.code;
    }

    public final String getShowName() {
        return this.showName;
    }
}
