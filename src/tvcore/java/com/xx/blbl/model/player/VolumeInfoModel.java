package com.xx.blbl.model.player;

import java.io.Serializable;
import com.google.gson.annotations.SerializedName;

/**
 * Loudness metadata carried by the playurl {@code data.volume} object.
 *
 * <p>Every measurement is a nullable {@link Double}: a playurl response may omit
 * a field (older endpoints, live streams) and a missing value must stay
 * {@code null} rather than turn into {@code 0.0}, which would read as a
 * measured loudness of 0 LUFS and drive the gain calculator to full
 * attenuation.</p>
 */
public final class VolumeInfoModel implements Serializable {

    @SerializedName("measured_i")
    private Double measured_i;

    @SerializedName("measured_lra")
    private Double measured_lra;

    @SerializedName("measured_tp")
    private Double measured_tp;

    @SerializedName("measured_threshold")
    private Double measured_threshold;

    @SerializedName("target_offset")
    private Double target_offset;

    @SerializedName("target_i")
    private Double target_i;

    @SerializedName("target_tp")
    private Double target_tp;

    public final Double getMeasured_i() {
        return this.measured_i;
    }

    public final void setMeasured_i(Double d8) {
        this.measured_i = d8;
    }

    public final Double getMeasured_lra() {
        return this.measured_lra;
    }

    public final void setMeasured_lra(Double d8) {
        this.measured_lra = d8;
    }

    public final Double getMeasured_tp() {
        return this.measured_tp;
    }

    public final void setMeasured_tp(Double d8) {
        this.measured_tp = d8;
    }

    public final Double getMeasured_threshold() {
        return this.measured_threshold;
    }

    public final void setMeasured_threshold(Double d8) {
        this.measured_threshold = d8;
    }

    public final Double getTarget_offset() {
        return this.target_offset;
    }

    public final void setTarget_offset(Double d8) {
        this.target_offset = d8;
    }

    public final Double getTarget_i() {
        return this.target_i;
    }

    public final void setTarget_i(Double d8) {
        this.target_i = d8;
    }

    public final Double getTarget_tp() {
        return this.target_tp;
    }

    public final void setTarget_tp(Double d8) {
        this.target_tp = d8;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("VolumeInfoModel(measured_i=");
        sb.append(this.measured_i);
        sb.append(", measured_lra=");
        sb.append(this.measured_lra);
        sb.append(", measured_tp=");
        sb.append(this.measured_tp);
        sb.append(", measured_threshold=");
        sb.append(this.measured_threshold);
        sb.append(", target_offset=");
        sb.append(this.target_offset);
        sb.append(", target_i=");
        sb.append(this.target_i);
        sb.append(", target_tp=");
        return sb.append(this.target_tp).append(')').toString();
    }
}
