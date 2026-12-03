package com.xx.blbl.model.search;


/* JADX INFO: loaded from: classes.dex */
public enum SearchLiveOrder {
    Hot("online"),
    StartTime("live_time");

    private static final java.util.List<SearchLiveOrder> $ENTRIES = java.util.Collections.unmodifiableList(java.util.Arrays.asList(values()));
    private final String value;

    SearchLiveOrder(String str) {
        this.value = str;
    }

    public static java.util.List<SearchLiveOrder> getEntries() {
        return $ENTRIES;
    }

    public final String getValue() {
        return this.value;
    }
}
