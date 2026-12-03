package com.xx.blbl.model.search;


/* JADX INFO: loaded from: classes.dex */
public enum SearchType {
    Video("video"),
    Animation("media_bangumi"),
    FilmAndTv("media_ft"),
    LiveRoom("live_room"),
    User("bili_user");

    private static final java.util.List<SearchType> $ENTRIES = java.util.Collections.unmodifiableList(java.util.Arrays.asList(values()));
    private final String value;

    SearchType(String str) {
        this.value = str;
    }

    public static java.util.List<SearchType> getEntries() {
        return $ENTRIES;
    }

    public final String getValue() {
        return this.value;
    }
}
