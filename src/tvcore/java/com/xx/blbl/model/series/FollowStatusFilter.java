package com.xx.blbl.model.series;

/** Follow-state tabs offered by the followed-series screen. */
public enum FollowStatusFilter {
    ALL(0),
    WANT(1),
    WATCHING(2),
    WATCHED(3);

    private final int code;

    FollowStatusFilter(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    /** Returns {@link #ALL} for an unknown or missing server value. */
    public static FollowStatusFilter fromCode(int code) {
        for (FollowStatusFilter value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        return ALL;
    }
}
