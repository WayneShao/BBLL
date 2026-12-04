package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

/**
 * One entry of {@link LiveFollowingResponse#getList()}.
 *
 * <p>{@code roomid} and {@code uid} are JSON numbers and stay {@code long} so
 * ids above 2^31 keep their exact value. {@code room_cover} is the room cover
 * image URL; it maps to {@code LiveRoomItem.cover} in the live player.</p>
 */
public final class LiveFollowingItem implements Serializable {

    @SerializedName("roomid")
    private long roomid;

    @SerializedName("uid")
    private long uid;

    @SerializedName("uname")
    private String uname = "";

    @SerializedName("title")
    private String title = "";

    @SerializedName("room_cover")
    private String roomCover = "";

    @SerializedName("face")
    private String face = "";

    @SerializedName("area_name")
    private String areaName = "";

    @SerializedName("area_name_v2")
    private String areaNameV2 = "";

    @SerializedName("text_small")
    private String textSmall = "";

    @SerializedName("live_status")
    private int liveStatus;

    @SerializedName("online")
    private long online;

    public long getRoomid() {
        return roomid;
    }

    public void setRoomid(long roomid) {
        this.roomid = roomid;
    }

    public long getUid() {
        return uid;
    }

    public void setUid(long uid) {
        this.uid = uid;
    }

    public String getUname() {
        return uname == null ? "" : uname;
    }

    public void setUname(String uname) {
        this.uname = uname;
    }

    public String getTitle() {
        return title == null ? "" : title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getRoomCover() {
        return roomCover == null ? "" : roomCover;
    }

    public void setRoomCover(String roomCover) {
        this.roomCover = roomCover;
    }

    public String getFace() {
        return face == null ? "" : face;
    }

    public void setFace(String face) {
        this.face = face;
    }

    public String getAreaName() {
        return areaName == null ? "" : areaName;
    }

    public void setAreaName(String areaName) {
        this.areaName = areaName;
    }

    public String getAreaNameV2() {
        return areaNameV2 == null ? "" : areaNameV2;
    }

    public void setAreaNameV2(String areaNameV2) {
        this.areaNameV2 = areaNameV2;
    }

    public String getTextSmall() {
        return textSmall == null ? "" : textSmall;
    }

    public void setTextSmall(String textSmall) {
        this.textSmall = textSmall;
    }

    public int getLiveStatus() {
        return liveStatus;
    }

    public void setLiveStatus(int liveStatus) {
        this.liveStatus = liveStatus;
    }

    public long getOnline() {
        return online;
    }

    public void setOnline(long online) {
        this.online = online;
    }

    @Override
    public String toString() {
        return "LiveFollowingItem(roomid=" + roomid + ", uid=" + uid
                + ", uname='" + getUname() + "', live_status=" + liveStatus + ")";
    }
}
