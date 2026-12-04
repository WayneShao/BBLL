package com.xx.blbl.playback.skip;

/** Immutable skippable segment (official bangumi OP/ED or SponsorBlock range). */
public final class SkipSegment {

    public enum Kind {
        OP,
        ED,
        SPONSOR,
        INTRO,
        OUTRO,
        SELFPROMO,
        INTERACTION;

        public boolean isOfficialOpEd() {
            return this == OP || this == ED;
        }
    }

    public final String id;
    public final Kind kind;
    public final long startMs;
    public final long endMs;

    public SkipSegment(String id, Kind kind, long startMs, long endMs) {
        this.id = id != null ? id : (kind + ":" + startMs + "-" + endMs);
        this.kind = kind;
        this.startMs = Math.max(0L, startMs);
        this.endMs = Math.max(this.startMs, endMs);
    }

    public boolean contains(long positionMs) {
        return positionMs >= startMs && positionMs < endMs;
    }
}
