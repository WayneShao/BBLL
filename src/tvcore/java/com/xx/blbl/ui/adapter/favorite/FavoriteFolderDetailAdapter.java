package com.xx.blbl.ui.adapter.favorite;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.favorite.FolderStatModel;
import com.xx.blbl.model.video.HistoryVideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoTextFormat;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Row adapter for one favorite folder's media list.
 *
 * <p>Direct port of the shipped {@code f5.a}. The list is a normal
 * {@code cell_video} card grid whose rows show the media title, the
 * {@code 收藏于：<relative time>} line in the owner slot, and the play/danmaku
 * counters only when the media carries {@code cnt_info}. Duration, avatar and
 * progress are hidden, exactly as the shipped {@code p138v5.b} row did.</p>
 *
 * <p>Clicking a row follows the shipped continuation-play switch: when
 * {@code ContinuationPlayEnum.CurrentList} is selected and a later item exists,
 * playback starts with the remaining tail of the list; otherwise the single
 * item route runs. The shipped smali branches between the two routes, so the
 * list route must not also fire the single-item route.</p>
 */
public final class FavoriteFolderDetailAdapter extends com.xx.blbl.ui.BaseListAdapter implements ItemClick {

    /** Session state, resolved lazily from Koin like the shipped lazy field. */
    private final Lazy<com.xx.blbl.session.SessionState> session;

    public FavoriteFolderDetailAdapter() {
        this.session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
    }

    @Override // com.xx.blbl.ui.b
    public RecyclerView.ViewHolder onCreateItemViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_video, parent, false);
        return new FavoriteFolderCardHolder(view, this);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        if (!(holder instanceof FavoriteFolderCardHolder)) {
            return;
        }
        Object item = getItem(position);
        if (item == null) {
            return;
        }
        HistoryVideoModel historyVideoModel = (HistoryVideoModel) item;
        FavoriteFolderCardHolder card = (FavoriteFolderCardHolder) holder;
        card.title.setText(historyVideoModel.getTitle());
        card.owner.setText(String.format("收藏于：%s",
                VideoTextFormat.publishDate(historyVideoModel.getFav_time())));
        VideoThumbnail.load(historyVideoModel.getCover(), card.imageView);
        FolderStatModel stat = historyVideoModel.getCnt_info();
        if (stat != null) {
            card.playIcon.setVisibility(View.VISIBLE);
            card.danmakuIcon.setVisibility(View.VISIBLE);
            card.playCount.setVisibility(View.VISIBLE);
            card.danmakuCount.setVisibility(View.VISIBLE);
            card.playCount.setText(VideoTextFormat.playCount(stat.getPlay()));
            card.danmakuCount.setText(VideoTextFormat.playCount(stat.getDanmaku()));
        } else {
            card.playIcon.setVisibility(View.GONE);
            card.danmakuIcon.setVisibility(View.GONE);
            card.playCount.setVisibility(View.GONE);
            card.danmakuCount.setVisibility(View.GONE);
        }
    }

    @Override // com.xx.blbl.ui.adapter.video.ItemClick
    public void onClick(View view, int position) {
        HistoryVideoModel historyVideoModel = (HistoryVideoModel) getItem(position);
        if (historyVideoModel == null) {
            return;
        }
        Context context = view.getContext();
        int contType = session().continuationPlayType;
        boolean wantQueue = contType == ContinuationPlayEnum.CurrentList.getOrder()
                || contType == ContinuationPlayEnum.ListLoop.getOrder();
        if (wantQueue) {
            ArrayList<HistoryVideoModel> queue = new ArrayList<>();
            for (int i = position + 1; i < this.items.size(); i++) {
                queue.add((HistoryVideoModel) this.items.get(i));
            }
            if (contType == ContinuationPlayEnum.ListLoop.getOrder()) {
                for (int i = 0; i < position; i++) {
                    queue.add((HistoryVideoModel) this.items.get(i));
                }
            }
            if (!queue.isEmpty()) {
                VideoAdapterNavigator.openHistoryWithList(context, historyVideoModel, queue);
                return;
            }
        }
        VideoAdapterNavigator.openHistoryDetailOrPlayer(context, historyVideoModel);
    }

    private com.xx.blbl.session.SessionState session() {
        return this.session.getValue();
    }
}
