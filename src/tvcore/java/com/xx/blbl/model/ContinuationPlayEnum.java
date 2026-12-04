package com.xx.blbl.model;


/* JADX INFO: loaded from: classes.dex */
public enum ContinuationPlayEnum {
    Disable(0, "什么都不做"),
    Recommend(1, "播推荐视频"),
    CurrentList(2, "播列表中的下一个"),
    PlayEpisode(3, "播剧集和PV中的下一个"),
    SingleLoop(4, "单集循环"),
    ListLoop(5, "列表循环");

    private static final java.util.List<ContinuationPlayEnum> $ENTRIES = java.util.Collections.unmodifiableList(java.util.Arrays.asList(values()));
    private final int order;
    private final String showName;

    ContinuationPlayEnum(int i4, String str) {
        this.order = i4;
        this.showName = str;
    }

    public static java.util.List<ContinuationPlayEnum> getEntries() {
        return $ENTRIES;
    }

    public final int getOrder() {
        return this.order;
    }

    public final String getShowName() {
        return this.showName;
    }
}
