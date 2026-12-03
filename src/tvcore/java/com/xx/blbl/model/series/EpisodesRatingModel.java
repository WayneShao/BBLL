package com.xx.blbl.model.series;

import java.io.Serializable;
import java.util.Objects;
import com.google.gson.annotations.SerializedName;

/* JADX INFO: loaded from: classes.dex */
public final class EpisodesRatingModel implements Serializable {

    @SerializedName("score")
    private String score = "";

    public final String getScore() {
        return this.score;
    }

    public final void setScore(String str) {
        Objects.requireNonNull(str, "<set-?>");
        this.score = str;
    }

    public String toString() {
        return new StringBuilder("EpisodesRatingModel(score='").append(this.score).append("')").toString();
    }
}
