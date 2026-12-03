package com.xx.blbl.ui.view.seekpreview;

import java.util.Objects;

/**
 * Immutable identity of one previewable video part.
 *
 * <p>The play-info owner ({@code o5.e}) mutates its {@code VideoModel} in place
 * before asking for a new stream, so a preview decision must not read that
 * model after the fact: the aid/bvid/cid are copied here when the request
 * starts and that snapshot decides whether the bound part changed and which
 * part a later successful install may bind.</p>
 */
public final class SeekPreviewIdentity {

    private final long aid;
    private final String bvid;
    private final long cid;

    public SeekPreviewIdentity(long aid, String bvid, long cid) {
        this.aid = aid;
        this.bvid = bvid == null || bvid.isEmpty() ? null : bvid;
        this.cid = cid;
    }

    /**
     * Returns the identity only for a normal UGC part, or {@code null} for
     * anything that must not show seek thumbnails (PGC, live, unidentified).
     */
    public static SeekPreviewIdentity ordinaryUgc(long aid, String bvid, long cid, boolean normalUgc) {
        if (!normalUgc || aid <= 0 || cid <= 0 || bvid == null || bvid.isEmpty()) {
            return null;
        }
        return new SeekPreviewIdentity(aid, bvid, cid);
    }

    public long aid() {
        return this.aid;
    }

    public String bvid() {
        return this.bvid;
    }

    public long cid() {
        return this.cid;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SeekPreviewIdentity)) {
            return false;
        }
        SeekPreviewIdentity that = (SeekPreviewIdentity) other;
        return this.aid == that.aid && this.cid == that.cid
                && Objects.equals(this.bvid, that.bvid);
    }

    @Override
    public int hashCode() {
        int result = Long.valueOf(this.aid).hashCode();
        result = 31 * result + (this.bvid != null ? this.bvid.hashCode() : 0);
        result = 31 * result + Long.valueOf(this.cid).hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "SeekPreviewIdentity(aid=" + this.aid + ", bvid=" + this.bvid
                + ", cid=" + this.cid + ')';
    }
}
