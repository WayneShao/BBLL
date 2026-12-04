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
    private ItemLongClick itemLongClick;

    public VideoCardAdapter(int i4) {
        this.mode = i4;
        this.session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
    }

    public void setOnItemLongClick(ItemLongClick listener) {
        this.itemLongClick = listener;
    }

    @Override // com.xx.blbl.ui.b
    public final RecyclerView.ViewHolder onCreateItemViewHolder(ViewGroup viewGroup, int i4) {
        View view = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.cell_video, viewGroup, false);
        ItemLongClick longClick = this::handleCardLongClick;
        if (this.mode == 1) {
            HistoryCardHolder holder = new HistoryCardHolder(view, this, this);
            holder.setOnItemLongClick(longClick);
            return holder;
        }
        VideoCardHolder holder = new VideoCardHolder(view, this, false, this);
        holder.setOnItemLongClick(longClick);
        return holder;
    }

    private boolean handleCardLongClick(View view, int position) {
        if (position < 0 || position >= this.items.size()) {
            return false;
        }
        if (this.itemLongClick != null) {
            return this.itemLongClick.onLongClick(view, position);
        }
        Object item = getItem(position);
        long aid = 0L;
        String bvid = null;
        if (item instanceof VideoModel) {
            VideoModel vm = (VideoModel) item;
            aid = vm.getAid();
            bvid = vm.getBvid();
        } else if (item instanceof SearchItemModel) {
            SearchItemModel sm = (SearchItemModel) item;
            aid = sm.getAid();
            bvid = sm.getBvid();
        }
        if (aid <= 0L && (bvid == null || bvid.trim().isEmpty())) {
            return false;
        }
        Context ctx = view.getContext();
        final long finalAid = aid;
        final String finalBvid = bvid;
        String[] actions = {ctx.getString(R.string.card_action_add_watch_later)};
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setTitle(R.string.card_action_title)
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        addToWatchLater(ctx, finalAid, finalBvid);
                    }
                    d.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Presentation.show(dialog);
        return true;
    }

    public static void addToWatchLater(Context ctx, long aid, String bvid) {
        com.xx.blbl.session.SessionState sessionState = KoinJavaComponent.get(com.xx.blbl.session.SessionState.class);
        if (!sessionState.isSignedIn) {
            com.xx.blbl.ui.view.InAppToast.show(ctx, ctx.getString(R.string.action_need_sign_in), 0);
            return;
        }
        com.xx.blbl.network.NetworkManager nm = KoinJavaComponent.get(com.xx.blbl.network.NetworkManager.class);
        nm.addLaterWatch(aid, bvid, new com.xx.blbl.network.NetResultCallback<com.xx.blbl.network.response.BaseBaseResponse>() {
            @Override
            public void onResponse(com.xx.blbl.network.response.BaseBaseResponse response) {
                boolean ok = response != null && response.getCode() == 0;
                com.xx.blbl.ui.view.InAppToast.show(ctx, ctx.getString(ok
                        ? R.string.watch_later_added : R.string.action_failed_retry), 0);
            }

            @Override
            public void onFailure(Throwable th) {
                com.xx.blbl.ui.view.InAppToast.show(ctx, ctx.getString(R.string.action_failed_retry), 0);
            }
        });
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
                int modeType1 = session().continuationPlayType;
                boolean wantQueue1 = modeType1 == ContinuationPlayEnum.CurrentList.getOrder()
                        || modeType1 == ContinuationPlayEnum.ListLoop.getOrder();
                if (wantQueue1) {
                    ArrayList<HistoryVideoModel> queue = new ArrayList<>();
                    for (int i10 = position + 1; i10 < this.items.size(); i10++) {
                        queue.add((HistoryVideoModel) this.items.get(i10));
                    }
                    if (modeType1 == ContinuationPlayEnum.ListLoop.getOrder()) {
                        for (int i10 = 0; i10 < position; i10++) {
                            queue.add((HistoryVideoModel) this.items.get(i10));
                        }
                    }
                    if (!queue.isEmpty()) {
                        VideoAdapterNavigator.openHistoryWithList(context, historyVideoModel, queue);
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
                int modeType0 = session().continuationPlayType;
                boolean wantQueue0 = modeType0 == ContinuationPlayEnum.CurrentList.getOrder()
                        || modeType0 == ContinuationPlayEnum.ListLoop.getOrder();
                if (wantQueue0) {
                    ArrayList<VideoModel> queue = new ArrayList<>();
                    for (int i7 = position + 1; i7 < this.items.size(); i7++) {
                        queue.add((VideoModel) this.items.get(i7));
                    }
                    if (modeType0 == ContinuationPlayEnum.ListLoop.getOrder()) {
                        for (int i7 = 0; i7 < position; i7++) {
                            queue.add((VideoModel) this.items.get(i7));
                        }
                    }
                    if (!queue.isEmpty()) {
                        VideoAdapterNavigator.openVideoDetailOrPlayer(context, videoModel, queue, true);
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
