package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

/** {@code dm_mask} metadata block from {@code /x/player/wbi/v2}. */
public final class DmMaskInfoModel implements Serializable {

    @SerializedName("cid")
    private long cid;

    @SerializedName("plat")
    private int plat;

    @SerializedName("fps")
    private int fps;

    @SerializedName("time")
    private long time;

    @SerializedName("mask_url")
    private String maskUrl = "";

    public long getCid() { return cid; }
    public void setCid(long cid) { this.cid = cid; }
    public int getPlat() { return plat; }
    public void setPlat(int plat) { this.plat = plat; }
    public int getFps() { return fps; }
    public void setFps(int fps) { this.fps = fps; }
    public long getTime() { return time; }
    public void setTime(long time) { this.time = time; }
    public String getMaskUrl() { return maskUrl == null ? "" : maskUrl; }
    public boolean hasMaskUrl() { return maskUrl != null && !maskUrl.trim().isEmpty(); }
    public void setMaskUrl(String maskUrl) { this.maskUrl = maskUrl; }
}
