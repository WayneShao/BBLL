package com.xx.blbl.ui.adapter.dynamic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

public final class DynamicVideoAdapter extends RecyclerView.Adapter<VideoCardHolder> {
    private final List<VideoModel> videos = new ArrayList<>();
    private final Lazy<com.xx.blbl.session.SessionState> session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
    private View lastFocusedCard;

    public void append(List<VideoModel> incoming) {
        int start = videos.size();
        videos.addAll(DynamicVideoPage.newItems(videos, incoming));
        if (videos.size() == 1) {
            notifyItemInserted(start);
        } else {
            // The TV adapter reports the resulting length when it appends a page.
            notifyItemRangeInserted(start, videos.size());
        }
    }

    public void replace(List<VideoModel> incoming) {
        clear();
        videos.addAll(incoming);
        notifyItemRangeChanged(0, videos.size());
    }

    public void clear() {
        lastFocusedCard = null;
        int count = videos.size();
        videos.clear();
        notifyItemRangeRemoved(0, count);
    }

    public void restoreFocus() {
        if (lastFocusedCard != null) {
            lastFocusedCard.requestFocus();
        }
    }

    @Override public int getItemCount() {
        return videos.size();
    }

    @Override public VideoCardHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.cell_video, parent, false);
        return new VideoCardHolder(card, this::open, false, (view, position) -> lastFocusedCard = view);
    }

    @Override public void onBindViewHolder(VideoCardHolder holder, int position) {
        Presentation.bound(holder.itemView);
        holder.bindVideo(videos.get(position));
    }

    private void open(View card, int position) {
        if (position < 0 || position >= videos.size()) {
            return;
        }
        VideoModel video = videos.get(position);
        int contType = session.getValue().continuationPlayType;
        boolean wantQueue = contType == ContinuationPlayEnum.CurrentList.getOrder()
                || contType == ContinuationPlayEnum.ListLoop.getOrder();
        if (wantQueue) {
            List<VideoModel> remaining = new ArrayList<>();
            for (int i = position + 1; i < videos.size(); i++) {
                remaining.add(videos.get(i));
            }
            if (contType == ContinuationPlayEnum.ListLoop.getOrder()) {
                for (int i = 0; i < position; i++) {
                    remaining.add(videos.get(i));
                }
            }
            if (!remaining.isEmpty()) {
                VideoAdapterNavigator.openVideoDetailOrPlayer(card.getContext(), video, remaining, true);
                return;
            }
        }
        VideoAdapterNavigator.openVideoDetailOrPlayer(card.getContext(), video, true);
    }
}
