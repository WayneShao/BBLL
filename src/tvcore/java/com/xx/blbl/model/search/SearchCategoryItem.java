package com.xx.blbl.model.search;

import java.util.Objects;

/* JADX INFO: loaded from: classes.dex */
public final class SearchCategoryItem {
    private SearchType type = SearchType.Video;
    private String showText = "";

    public final String getShowText() {
        return this.showText;
    }

    public final SearchType getType() {
        return this.type;
    }

    public final void setShowText(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.showText = str;
    }

    public final void setType(SearchType searchType) {
        Objects.requireNonNull(searchType, "<set-?>");
        this.type = searchType;
    }
}
