package com.xx.blbl.network.response;

import com.xx.blbl.model.user.following.FollowingProfileModelWrapper;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class FollowingResponse implements Serializable {

    @SerializedName("button_statement")
    private String button_statement = "";

    @SerializedName("items")
    private List<FollowingProfileModelWrapper> items;

    public final String getButton_statement() {
        return this.button_statement;
    }

    public final List<FollowingProfileModelWrapper> getItems() {
        return this.items;
    }

    public final void setButton_statement(String str) {
        this.button_statement = Objects.requireNonNull(str, "<set-?>");
    }

    public final void setItems(List<FollowingProfileModelWrapper> list) {
        this.items = list;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("FollowingResponse(items=");
        sb.append(this.items);
        sb.append(", button_statement='");
        sb.append(this.button_statement);
        sb.append("')");
        return sb.toString();
    }
}
