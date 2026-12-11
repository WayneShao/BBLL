package com.xx.blbl.model.player;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class PlayInfoModel implements Serializable {

    @SerializedName("accept_description")
    private ArrayList<String> accept_description;

    @SerializedName("accept_quality")
    private ArrayList<Integer> accept_quality;

    @SerializedName("dash")
    private DashInfoModel dash;

    @SerializedName("durl")
    private ArrayList<VideoSegmentModel> durl;

    @SerializedName("format")
    private String format = "";

    @SerializedName("quality")
    private int quality;

    @SerializedName("timelength")
    private long timelength;

    @SerializedName("support_formats")
    private ArrayList<SupportFormatModel> support_formats;

    @SerializedName("clip_info_list")
    private ArrayList<ClipInfoModel> clip_info_list;

    @SerializedName("volume")
    private VolumeInfoModel volume;

    /** PGC challenge voucher; a non-empty value replaces the playable payload. */
    @SerializedName("v_voucher")
    private String verificationVoucher;

    public final boolean requiresVerification() {
        return this.verificationVoucher != null && !this.verificationVoucher.trim().isEmpty();
    }

    public final String getVerificationVoucher() {
        return this.verificationVoucher;
    }

    public final void setVerificationVoucher(String verificationVoucher) {
        this.verificationVoucher = verificationVoucher;
    }

    public final ArrayList<ClipInfoModel> getClip_info_list() {
        return this.clip_info_list;
    }

    public final void setClip_info_list(ArrayList<ClipInfoModel> clip_info_list) {
        this.clip_info_list = clip_info_list;
    }

    public final VolumeInfoModel getVolume() {
        return this.volume;
    }

    public final void setVolume(VolumeInfoModel volume) {
        this.volume = volume;
    }

    public final ArrayList<String> getAccept_description() {
        return this.accept_description;
    }

    public final ArrayList<Integer> getAccept_quality() {
        return this.accept_quality;
    }

    public final DashInfoModel getDash() {
        return this.dash;
    }

    public final ArrayList<VideoSegmentModel> getDurl() {
        return this.durl;
    }

    public final String getFormat() {
        return this.format;
    }

    public final int getQuality() {
        return this.quality;
    }

    public final long getTimelength() {
        return this.timelength;
    }

    public final ArrayList<SupportFormatModel> getSupport_formats() {
        return this.support_formats;
    }

    public final void setAccept_description(ArrayList<String> arrayList) {
        this.accept_description = arrayList;
    }

    public final void setAccept_quality(ArrayList<Integer> arrayList) {
        this.accept_quality = arrayList;
    }

    public final void setDash(DashInfoModel dashInfoModel) {
        this.dash = dashInfoModel;
    }

    public final void setDurl(ArrayList<VideoSegmentModel> arrayList) {
        this.durl = arrayList;
    }

    public final void setFormat(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.format = str;
    }

    public final void setQuality(int i4) {
        this.quality = i4;
    }

    public final void setTimelength(long timelength) {
        this.timelength = timelength;
    }

    public final void setSupport_formats(ArrayList<SupportFormatModel> arrayList) {
        this.support_formats = arrayList;
    }

    public String toString() {
        return "PlayInfoModel(accept_description=" + this.accept_description + ", accept_quality=" + this.accept_quality + ", quality=" + this.quality + ", durl=" + this.durl + ", format='" + this.format + "', dash=" + this.dash + ", support_formats=" + this.support_formats + ')';
    }
}
