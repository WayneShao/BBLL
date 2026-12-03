package com.xx.blbl.ui.adapter.video;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.lane.LaneItemModel;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.series.SeriesModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.user.UserInfoModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.channel.ChannelVideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.ui.adapter.video.CardNavigator;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import com.xx.blbl.ui.adapter.video.MovieCardHolder;
import com.xx.blbl.ui.adapter.video.UserCardHolder;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import com.xx.blbl.ui.adapter.video.VideoTextFormat;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;

/**
 * Shared card adapter for the series, channel, live, search, lane and user
 * grids.
 *
 * <p>Direct port of the shipped {@code p031e5.a}. The constructor argument picks
 * the shipped mode:</p>
 * <ul>
 *   <li>{@code 0} series grid ({@code cell_movie}, {@link SeriesModel})</li>
 *   <li>{@code 1} channel video grid ({@code cell_video}, {@link ChannelVideoModel})</li>
 *   <li>{@code 2} live-room lane ({@code cell_video}, {@link LiveRoomItem})</li>
 *   <li>{@code 3} search movie grid ({@code cell_movie}, {@link SearchItemModel})</li>
 *   <li>{@code 4} search user grid ({@code cell_user}, {@link SearchItemModel})</li>
 *   <li>{@code 5} detail lane rail ({@code cell_movie}, {@link LaneItemModel})</li>
 *   <li>{@code 6} following/follower list ({@code cell_user}, {@link UserInfoModel})</li>
 * </ul>
 *
 * <p>The shipped class wired its click/focus lambdas through shared trampolines
 * ({@code C0170l}, {@code C0217t}, {@code p031e5.i/k}); here the adapter itself
 * implements {@link ItemClick} and {@link ItemFocus}, so every mode routes
 * through the same current-position dispatch. All focus handlers reduce to
 * storing the focused view in {@code d}, which the base class exposes.</p>
 */
public final class SeriesCardAdapter extends com.xx.blbl.ui.BaseListAdapter implements ItemClick, ItemFocus {

    /* JADX INFO: renamed from: e, reason: collision with root package name */
    private final int mode;

    public SeriesCardAdapter(int mode) {
        this.mode = mode;
    }

    @Override // com.xx.blbl.ui.b
    public RecyclerView.ViewHolder onCreateItemViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (this.mode) {
            case 0:
            case 3:
            case 5: {
                View view = inflater.inflate(R.layout.cell_movie, parent, false);
                return new MovieCardHolder(view, this, this);
            }
            case 1: {
                View view = inflater.inflate(R.layout.cell_video, parent, false);
                return new VideoCardHolder(view, this, false, this);
            }
            case 2: {
                View view = inflater.inflate(R.layout.cell_video, parent, false);
                return new VideoCardHolder(view, this, false, this);
            }
            case 4:
            case 6:
            default: {
                View view = inflater.inflate(R.layout.cell_user, parent, false);
                return new UserCardHolder(view, this, this);
            }
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        Object item = getItem(position);
        if (item == null) {
            return;
        }
        switch (this.mode) {
            case 0:
                if (holder instanceof MovieCardHolder) {
                    ((MovieCardHolder) holder).bindSeries((SeriesModel) item);
                }
                break;
            case 1:
                if (holder instanceof VideoCardHolder) {
                    bindChannel((VideoCardHolder) holder, (ChannelVideoModel) item);
                }
                break;
            case 2:
                if (holder instanceof VideoCardHolder) {
                    bindLive((VideoCardHolder) holder, (LiveRoomItem) item);
                }
                break;
            case 3:
                if (holder instanceof MovieCardHolder) {
                    ((MovieCardHolder) holder).bindSearch((SearchItemModel) item);
                }
                break;
            case 4:
                if (holder instanceof UserCardHolder) {
                    ((UserCardHolder) holder).bindSearch((SearchItemModel) item);
                }
                break;
            case 5:
                if (holder instanceof MovieCardHolder) {
                    ((MovieCardHolder) holder).bindLane((LaneItemModel) item);
                }
                break;
            default:
                if (holder instanceof UserCardHolder) {
                    ((UserCardHolder) holder).bindUser((UserInfoModel) item);
                }
                break;
        }
    }

    @Override // com.xx.blbl.ui.adapter.video.ItemClick
    public void onClick(View view, int position) {
        Object item = getItem(position);
        if (item == null) {
            return;
        }
        Context context = view.getContext();
        switch (this.mode) {
            case 0: {
                SeriesModel seriesModel = (SeriesModel) item;
                CardNavigator.openSeries(context, seriesModel.getSeason_id(), null,
                        seriesModel.getTitle());
                return;
            }
            case 1: {
                ChannelVideoModel channelVideoModel = (ChannelVideoModel) item;
                VideoModel videoModel = new VideoModel();
                videoModel.setBvid(channelVideoModel.getBvid());
                videoModel.setAid(VideoId.toAid(channelVideoModel.getBvid()));
                videoModel.setPic(channelVideoModel.getCover());
                videoModel.setTitle(channelVideoModel.getName());
                videoModel.setOwner(new OwnerModel());
                OwnerModel owner = videoModel.getOwner();
                if (owner != null) {
                    owner.setMid(channelVideoModel.getAuthor_id());
                    owner.setName(channelVideoModel.getAuthor_name());
                }
                VideoAdapterNavigator.openVideoDetailOrPlayer(context, videoModel, true);
                return;
            }
            case 2: {
                LiveRoomItem liveRoomItem = (LiveRoomItem) item;
                VideoModel videoModel = new VideoModel();
                videoModel.setAid(liveRoomItem.getRoomid());
                OwnerModel owner = new OwnerModel();
                owner.setName(liveRoomItem.getUname());
                videoModel.setOwner(owner);
                videoModel.setTitle(liveRoomItem.getTitle());
                videoModel.setRedirect_url("https://live.bilibili.com/"
                        + liveRoomItem.getRoomid());
                VideoAdapterNavigator.openVideoDetailOrPlayer(context, videoModel, false);
                return;
            }
            case 3: {
                SearchItemModel searchItemModel = (SearchItemModel) item;
                CardNavigator.openSeries(context, searchItemModel.getPgc_season_id(), null,
                        searchItemModel.getTitle());
                return;
            }
            case 4: {
                SearchItemModel searchItemModel = (SearchItemModel) item;
                CardNavigator.openUserSpace(context, searchItemModel.getMid(),
                        searchItemModel.getUname(), searchItemModel.getUpic());
                return;
            }
            case 5: {
                LaneItemModel laneItemModel = (LaneItemModel) item;
                CardNavigator.openSeries(context, laneItemModel.getSeason_id(), null,
                        laneItemModel.getTitle());
                return;
            }
            default: {
                UserInfoModel userInfoModel = (UserInfoModel) item;
                CardNavigator.openUserSpace(context, userInfoModel.getMid(),
                        userInfoModel.getUname(), userInfoModel.getFace());
                return;
            }
        }
    }

    @Override // com.xx.blbl.ui.adapter.video.ItemFocus
    public void onFocus(View view, int position) {
        this.lastFocusedView = view;
    }

    /** Shipped mode 1 bind ({@code p138v5.j} channel branch). */
    private static void bindChannel(VideoCardHolder holder, ChannelVideoModel channelVideoModel) {
        holder.duration.setText(channelVideoModel.getDuration());
        holder.owner.setText(channelVideoModel.getAuthor_name());
        holder.avatar.setVisibility(View.VISIBLE);
        holder.playCount.setText(channelVideoModel.getView_count());
        holder.danmakuCount.setText(VideoTextFormat.playCount(channelVideoModel.getDanmaku()));
        holder.title.setText(channelVideoModel.getName());
        VideoThumbnail.load(channelVideoModel.getCover(), holder.imageView);
        holder.setDanmakuRequested(true);
    }

    /** Shipped mode 2 bind ({@code w5.b} live-room branch). */
    private static void bindLive(VideoCardHolder holder, LiveRoomItem liveRoomItem) {
        VideoThumbnail.load(liveRoomItem.getCover(), holder.imageView);
        holder.title.setText(liveRoomItem.getTitle());
        holder.title.setMaxLines(1);
        holder.title.setMinLines(1);
        if (TextUtils.isEmpty(liveRoomItem.getUname())) {
            holder.owner.setVisibility(View.GONE);
            holder.avatar.setVisibility(View.GONE);
        } else {
            holder.owner.setVisibility(View.VISIBLE);
            holder.avatar.setVisibility(View.VISIBLE);
            holder.owner.setText(liveRoomItem.getUname());
        }
        holder.playCount.setText(VideoTextFormat.playCount(liveRoomItem.getOnline()));
        holder.duration.setVisibility(View.GONE);
        holder.setDanmakuRequested(false);
    }
}
