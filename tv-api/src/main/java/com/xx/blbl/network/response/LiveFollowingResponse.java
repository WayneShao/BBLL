package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * {@code data} payload of {@code GET /xlive/web-ucenter/user/following}.
 *
 * <p>Each page lists the rooms the signed-in user follows. {@code live_status}
 * is {@code 1} only while the room is broadcasting; the paging fields are
 * declared even though the following tab mostly needs {@link #getList()}.</p>
 */
public final class LiveFollowingResponse implements Serializable {

    @SerializedName("title")
    private String title = "";

    @SerializedName("pageSize")
    private int pageSize;

    @SerializedName("totalPage")
    private int totalPage;

    @SerializedName("count")
    private int count;

    @SerializedName("live_count")
    private int liveCount;

    @SerializedName("list")
    private List<LiveFollowingItem> list;

    public String getTitle() {
        return title == null ? "" : title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public int getTotalPage() {
        return totalPage;
    }

    public void setTotalPage(int totalPage) {
        this.totalPage = totalPage;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public int getLiveCount() {
        return liveCount;
    }

    public void setLiveCount(int liveCount) {
        this.liveCount = liveCount;
    }

    public List<LiveFollowingItem> getList() {
        List<LiveFollowingItem> current = list;
        return current == null ? Collections.<LiveFollowingItem>emptyList() : current;
    }

    public void setList(List<LiveFollowingItem> list) {
        this.list = list;
    }
}
