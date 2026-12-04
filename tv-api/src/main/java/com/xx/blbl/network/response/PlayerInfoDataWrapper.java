package com.xx.blbl.network.response;

import com.xx.blbl.model.interaction.InteractionInfo;
import com.xx.blbl.model.subtitle.SubtitleWrapper;
import java.io.Serializable;
import java.util.List;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class PlayerInfoDataWrapper implements Serializable {

    @SerializedName("interaction")
    private InteractionInfo interaction;

    @SerializedName("subtitle")
    private SubtitleWrapper subtitle;

    @SerializedName("view_points")
    private List<ViewPointModel> view_points;

    @SerializedName("dm_mask")
    private DmMaskInfoModel dm_mask;

    public final InteractionInfo getInteraction() {
        return this.interaction;
    }

    public final SubtitleWrapper getSubtitle() {
        return this.subtitle;
    }

    public final void setInteraction(InteractionInfo interactionInfo) {
        this.interaction = interactionInfo;
    }

    public final void setSubtitle(SubtitleWrapper subtitleWrapper) {
        this.subtitle = subtitleWrapper;
    }

    public final List<ViewPointModel> getViewPoints() {
        return this.view_points;
    }

    public final void setViewPoints(List<ViewPointModel> viewPoints) {
        this.view_points = viewPoints;
    }

    public final DmMaskInfoModel getDmMask() {
        return this.dm_mask;
    }

    public final void setDmMask(DmMaskInfoModel dmMask) {
        this.dm_mask = dmMask;
    }

    public String toString() {
        return "PlayerInfoDataWrapper(subtitle=" + this.subtitle + ", interaction=" + this.interaction + ')';
    }
}
