package com.xx.blbl.ui.adapter.live;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.model.live.LiveRoomModule;
import com.xx.blbl.model.live.LiveRoomWrapper;
import com.xx.blbl.network.response.LiveListWrapper;
import com.xx.blbl.platform.Presentation;
import java.util.List;
import kotlin.jvm.internal.Intrinsics;

/**
 * Adapter for the live tab's first page.
 *
 * <p>Direct port of the shipped {@code g5.a}. Row {@code 0} is the
 * "hot live" lane built from {@link LiveListWrapper#getRecommend_room_list()};
 * the remaining rows are the section lanes of
 * {@link LiveListWrapper#getRoom_list()}. Each row is a {@link w5.c} holder.</p>
 */
public final class LiveHomeLaneAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public LiveListWrapper liveList;

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        LiveListWrapper liveListWrapper = this.liveList;
        if (liveListWrapper == null) {
            return 0;
        }
        List<LiveRoomItem> recommend_room_list = liveListWrapper.getRecommend_room_list();
        int i4 = (recommend_room_list == null || recommend_room_list.isEmpty()) ? 0 : 1;
        List<LiveRoomWrapper> room_list = liveListWrapper.getRoom_list();
        return room_list != null ? room_list.size() + i4 : i4;
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(RecyclerView.ViewHolder holder, int i4) {
        Presentation.bound(holder.itemView);
        Intrinsics.checkNotNullParameter(holder, "holder");
        if (!(holder instanceof LiveLaneViewHolder)) {
            return;
        }
        LiveLaneViewHolder row = (LiveLaneViewHolder) holder;
        LiveListWrapper liveListWrapper = this.liveList;
        if (i4 == 0 && liveListWrapper != null) {
            List<LiveRoomItem> recommend_room_list = liveListWrapper.getRecommend_room_list();
            if (recommend_room_list != null && !recommend_room_list.isEmpty()) {
                String string = row.itemView.getContext().getString(R.string.hot_live);
                Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
                row.bindLane(string, recommend_room_list);
            }
        }
        LiveListWrapper liveListWrapper2 = this.liveList;
        if (liveListWrapper2 == null) {
            return;
        }
        List<LiveRoomWrapper> room_list = liveListWrapper2.getRoom_list();
        if (room_list == null) {
            return;
        }
        int i7 = i4 - 1;
        if (i7 < 0 || i7 >= room_list.size()) {
            return;
        }
        LiveRoomWrapper liveRoomWrapper = room_list.get(i7);
        LiveRoomModule module_info = liveRoomWrapper.getModule_info();
        row.bindLane(String.valueOf(module_info != null ? module_info.getTitle() : null),
                liveRoomWrapper.getList());
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup viewGroup, int i4) {
        View view = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.cell_lane_scrollable, viewGroup, false);
        Intrinsics.checkNotNull(view);
        return new LiveLaneViewHolder(view);
    }
}
