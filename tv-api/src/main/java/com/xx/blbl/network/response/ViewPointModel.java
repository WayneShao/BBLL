package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

/**
 * One entry of {@code view_points} in the player payload.
 *
 * <p>The fields are optional and tolerate both missing members and {@code null}
 * strings: every getter returns a stable value even when Gson only populated a
 * subset of the JSON object. {@code from}/{@code to} are <strong>seconds</strong>
 * relative to the start of the video, as returned by
 * {@code /x/player/wbi/v2}; the UI converts them to milliseconds once.</p>
 */
public final class ViewPointModel implements Serializable {

    @SerializedName("type")
    private int type;

    @SerializedName("from")
    private long from;

    @SerializedName("to")
    private long to;

    @SerializedName("content")
    private String content = "";

    @SerializedName("imgUrl")
    private String imgUrl = "";

    @SerializedName("logoUrl")
    private String logoUrl = "";

    public int getType() {
        return this.type;
    }

    public long getFrom() {
        return this.from;
    }

    public long getTo() {
        return this.to;
    }

    public String getContent() {
        return this.content == null ? "" : this.content;
    }

    public String getImgUrl() {
        return this.imgUrl == null ? "" : this.imgUrl;
    }

    public String getLogoUrl() {
        return this.logoUrl == null ? "" : this.logoUrl;
    }

    public void setType(int type) {
        this.type = type;
    }

    public void setFrom(long from) {
        this.from = from;
    }

    public void setTo(long to) {
        this.to = to;
    }

    public void setContent(String content) {
        this.content = content == null ? "" : content;
    }

    public void setImgUrl(String imgUrl) {
        this.imgUrl = imgUrl == null ? "" : imgUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl == null ? "" : logoUrl;
    }

    /** A usable chapter needs a positive range and a title to show on screen. */
    public boolean isUsableChapter() {
        return this.from >= 0L && this.to > this.from && !getContent().trim().isEmpty();
    }

    @Override
    public String toString() {
        return "ViewPointModel(type=" + this.type
                + ", from=" + this.from
                + ", to=" + this.to
                + ", content=" + getContent() + ')';
    }
}
