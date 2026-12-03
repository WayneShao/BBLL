package com.xx.blbl.ui.adapter.video;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.video.HistoryModel;
import com.xx.blbl.model.video.HistoryVideoModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.HistoryCardHolder;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import com.xx.blbl.ui.adapter.video.VideoModels;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class VideoCardAdapter extends com.xx.blbl.ui.BaseListAdapter implements ItemClick, ItemFocus {

    /* JADX INFO: renamed from: e, reason: collision with root package name */
    public final int mode;

    /* JADX INFO: renamed from: f, reason: collision with root package name */
    private final Lazy<com.xx.blbl.session.SessionState> session;

    public VideoCardAdapter(int i4) {
        this.mode = i4;
        this.session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
    }

    @Override // com.xx.blbl.ui.b
    public final RecyclerView.ViewHolder onCreateItemViewHolder(ViewGroup viewGroup, int i4) {
        View view = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.cell_video, viewGroup, false);
        if (this.mode == 1) {
            return new HistoryCardHolder(view, this, this);
        }
        return new VideoCardHolder(view, this, false, this);
    }

    @Override // com.xx.blbl.ui.b
    public void replaceItems(List data) {
        if (this.mode == 2) {
            for (Object item : data) {
                SearchItemModel searchItemModel = (SearchItemModel) item;
                VideoModels.applyLiveRedirect(searchItemModel);
            }
        }
        super.replaceItems(data);
    }

    public void updateHistoryProgress(long j7, long j8, long j9) {
        ArrayList<HistoryVideoModel> arrayList = this.items;
        int i4 = 0;
        for (HistoryVideoModel historyVideoModel : arrayList) {
            int i7 = i4 + 1;
            HistoryModel history = historyVideoModel.getHistory();
            if (history != null && history.getOid() == j7) {
                HistoryModel history2 = historyVideoModel.getHistory();
                if (history2 != null) {
                    history2.setCid(j8);
                }
                historyVideoModel.setProgress(j9 / ((long) 1000));
                arrayList.remove(i4);
                arrayList.add(0, historyVideoModel);
                notifyItemMoved(i4, 0);
                notifyItemChanged(0);
                return;
            }
            i4 = i7;
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(RecyclerView.ViewHolder holder, int i4) {
        Presentation.bound(holder.itemView);
        Object item;
        switch (this.mode) {
            case 0:
                if ((holder instanceof VideoCardHolder) && (item = getItem(i4)) != null) {
                    ((VideoCardHolder) holder).bindVideo((VideoModel) item);
                }
                break;
            case 1:
                if ((holder instanceof HistoryCardHolder) && (item = getItem(i4)) != null) {
                    ((HistoryCardHolder) holder).bind((HistoryVideoModel) item);
                }
                break;
            default:
                if ((holder instanceof VideoCardHolder) && (item = getItem(i4)) != null) {
                    ((VideoCardHolder) holder).bindSearch((SearchItemModel) item);
                }
                break;
        }
    }

    @Override // com.xx.blbl.ui.adapter.video.ItemClick
    public void onClick(View view, int position) {
        Context context = view.getContext();
        switch (this.mode) {
            case 1: {
                HistoryVideoModel historyVideoModel = (HistoryVideoModel) getItem(position);
                if (historyVideoModel == null) {
                    return;
                }
                if (session().continuationPlayType == ContinuationPlayEnum.CurrentList.getOrder()) {
                    int i10 = position + 1;
                    if (i10 < this.items.size()) {
                        List<HistoryVideoModel> list =
                                (List<HistoryVideoModel>) this.items.subList(i10, this.items.size());
                        VideoAdapterNavigator.openHistoryWithList(context, historyVideoModel,
                                new ArrayList<>(list));
                        // Shipped pswitch_15: the list route jumps to the method tail,
                        // so the plain route must not run as well.
                        return;
                    }
                }
                VideoAdapterNavigator.openHistoryDetailOrPlayer(context, historyVideoModel);
                return;
            }
            case 2: {
                SearchItemModel searchItemModel = (SearchItemModel) getItem(position);
                if (searchItemModel == null) {
                    return;
                }
                if (session().continuationPlayType == ContinuationPlayEnum.CurrentList.getOrder()) {
                    int i9 = position + 1;
                    if (i9 < this.items.size()) {
                        List<SearchItemModel> list =
                                (List<SearchItemModel>) this.items.subList(i9, this.items.size());
                        ArrayList<VideoModel> arrayList = new ArrayList<>();
                        for (SearchItemModel item : list) {
                            arrayList.add(VideoModels.fromSearch(item));
                        }
                        VideoAdapterNavigator.openVideoDetailOrPlayer(context,
                                VideoModels.fromSearch(searchItemModel),
                                new ArrayList<>(arrayList), true);
                        // Shipped e5.k pswitch_ec: list route returns at the tail.
                        return;
                    }
                }
                VideoAdapterNavigator.openVideoDetailOrPlayer(context,
                        VideoModels.fromSearch(searchItemModel), true);
                return;
            }
            default: {
                VideoModel videoModel = (VideoModel) getItem(position);
                if (videoModel == null) {
                    return;
                }
                if (session().continuationPlayType == ContinuationPlayEnum.CurrentList.getOrder()) {
                    int i7 = position + 1;
                    if (i7 < this.items.size()) {
                        List<VideoModel> list =
                                (List<VideoModel>) this.items.subList(i7, this.items.size());
                        VideoAdapterNavigator.openVideoDetailOrPlayer(context, videoModel,
                                new ArrayList<>(list), true);
                        // Shipped pswitch_98: the list route jumps to the method tail,
                        // so the plain route must not run as well.
                        return;
                    }
                }
                VideoAdapterNavigator.openVideoDetailOrPlayer(context, videoModel, true);
                return;
            }
        }
    }

    @Override // com.xx.blbl.ui.adapter.video.ItemFocus
    public void onFocus(View view, int position) {
        this.lastFocusedView = view;
    }

    private com.xx.blbl.session.SessionState session() {
        return this.session.getValue();
    }
}
