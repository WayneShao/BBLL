package com.xx.blbl.model.player;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

/** Official Bilibili PGC clip range (OP/ED) returned in {@code clip_info_list}. */
public final class ClipInfoModel implements Serializable {

    @SerializedName("clipType")
    private String clipType;

    @SerializedName("start")
    private double start;

    @SerializedName("end")
    private double end;

    @SerializedName("toastText")
    private String toastText;

    public String getClipType() {
        return this.clipType;
    }

    public double getStart() {
        return this.start;
    }

    public double getEnd() {
        return this.end;
    }

    public String getToastText() {
        return this.toastText;
    }

    public void setClipType(String clipType) {
        this.clipType = clipType;
    }

    public void setStart(double start) {
        this.start = start;
    }

    public void setEnd(double end) {
        this.end = end;
    }

    public void setToastText(String toastText) {
        this.toastText = toastText;
    }
}
