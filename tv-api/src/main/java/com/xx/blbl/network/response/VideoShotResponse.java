package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

/**
 * Payload of {@code GET x/player/videoshot}.
 *
 * <p>{@code pvdata} is a protocol-relative URL to a binary file of
 * big-endian {@code uint16} timestamps (one entry per sprite tile, the first
 * entry being a duplicated origin). {@code image} holds the sprite pages and
 * {@code img_x_len}/{@code img_y_len} describe the tile grid inside each page.
 * {@code index} mirrors the binary timestamps in JSON form; it is kept for
 * completeness but the preview timeline is built from the binary because that
 * is the payload the tile layout is defined against.</p>
 */
/* JADX INFO: loaded from: classes.dex */
public final class VideoShotResponse implements Serializable {

    @SerializedName("pvdata")
    private String pvdata = "";

    @SerializedName("img_x_len")
    private int img_x_len;

    @SerializedName("img_y_len")
    private int img_y_len;

    @SerializedName("img_x_size")
    private int img_x_size;

    @SerializedName("img_y_size")
    private int img_y_size;

    @SerializedName("image")
    private List<String> image;

    @SerializedName("index")
    private List<Integer> index;

    public final String getPvdata() {
        return this.pvdata;
    }

    public final int getImg_x_len() {
        return this.img_x_len;
    }

    public final int getImg_y_len() {
        return this.img_y_len;
    }

    public final int getImg_x_size() {
        return this.img_x_size;
    }

    public final int getImg_y_size() {
        return this.img_y_size;
    }

    public final List<String> getImage() {
        return this.image;
    }

    public final List<Integer> getIndex() {
        return this.index;
    }

    public final void setPvdata(String str) {
        this.pvdata = str;
    }

    public final void setImg_x_len(int i4) {
        this.img_x_len = i4;
    }

    public final void setImg_y_len(int i4) {
        this.img_y_len = i4;
    }

    public final void setImg_x_size(int i4) {
        this.img_x_size = i4;
    }

    public final void setImg_y_size(int i4) {
        this.img_y_size = i4;
    }

    public final void setImage(List<String> list) {
        this.image = list;
    }

    public final void setIndex(List<Integer> list) {
        this.index = list;
    }

    @Override
    public String toString() {
        // The sprite hosts and the signed pvdata URL are intentionally not
        // printed, so these direct resource links cannot end up in a log.
        return "VideoShotResponse(img_x_len=" + this.img_x_len
                + ", img_y_len=" + this.img_y_len
                + ", img_x_size=" + this.img_x_size
                + ", img_y_size=" + this.img_y_size
                + ", pages=" + (this.image == null ? 0 : this.image.size())
                + ", samples=" + (this.index == null ? 0 : this.index.size()) + ')';
    }
}
