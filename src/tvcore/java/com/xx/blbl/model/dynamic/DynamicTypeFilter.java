package com.xx.blbl.model.dynamic;

/** Which playable dynamic entries the dynamic feed keeps. */
public enum DynamicTypeFilter {
    VIDEO("video", "投稿视频"),
    PGC("pgc", "番剧影视"),
    ALL("all", "全部可播动态");

    private final String value;
    private final String label;

    DynamicTypeFilter(String value, String label) {
        this.value = value;
        this.label = label;
    }

    public String getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    /** Returns {@link #ALL} for an unknown or missing stored value. */
    public static DynamicTypeFilter fromValue(String value) {
        if (value != null) {
            for (DynamicTypeFilter filter : values()) {
                if (filter.value.equalsIgnoreCase(value)) {
                    return filter;
                }
            }
        }
        return ALL;
    }
}
