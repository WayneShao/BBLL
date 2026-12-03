package com.xx.blbl.ui.adapter.detail.video;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.R;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import com.xx.blbl.ui.view.InAppToast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Adapter behind the detail page's UGC-season rail.
 *
 * <p>Direct port of the shipped {@code p073l5.a}. The rail reuses the normal
 * {@code cell_video} card holder, so each episode is drawn from its
 * {@link UgcEpisodeModel#getArc()} video. The shipped adapter was constructed
 * with {@code f11906c = false}, which is why this rail keeps the default card
 * colours instead of the player overlay colours.</p>
 *
 * <p>Clicking an episode is the shipped {@code A.g} case 5: refuse the video
 * that is already open, then fill the episode's {@code cid} and the missing
 * {@code aid}/{@code bvid} halves before opening the player with the detail
 * page allowed.</p>
 *
 * <p>The order button is the shipped {@code A5.a} case 2: it flips
 * {@link #reversed}, reverses the backing list and reports the new label.</p>
 */
final class VideoUgcRailAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final Lazy<SessionState> CONFIG =
            KoinJavaComponent.inject(SessionState.class, null, null);

    private final ArrayList<UgcEpisodeModel> episodes = new ArrayList<>();
    private final View root;
    private final ItemClick click = (view, position) -> openEpisode(view, position);

    private VideoModel video;
    private boolean reversed;

    VideoUgcRailAdapter(View root) {
        this.root = root;
    }

    @Override
    public int getItemCount() {
        return this.episodes.size();
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_video, parent, false);
        VideoCardHolder holder = new VideoCardHolder(view, this.click, false, null);
        holder.clickView.getLayoutParams().width = CONFIG.getValue().videoWidth / 5;
        return holder;
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        if (!(holder instanceof VideoCardHolder)) {
            return;
        }
        VideoModel arc = this.episodes.get(position).getArc();
        if (arc != null) {
            ((VideoCardHolder) holder).bindVideo(arc);
        }
    }

    /** Shipped UGC-rail rebind: remember the current video, then refill the list. */
    void submit(VideoModel video, List<UgcEpisodeModel> newEpisodes) {
        this.video = video;
        this.episodes.clear();
        this.episodes.addAll(newEpisodes);
        notifyDataSetChanged();
    }

    /** Shipped {@code A5.a} case 2: flip the order and return the new label. */
    int toggleOrder() {
        this.reversed = !this.reversed;
        Collections.reverse(this.episodes);
        notifyItemRangeRemoved(0, this.episodes.size());
        return this.reversed ? R.string.positive_sequence : R.string.negative_sequence;
    }

    /** Shipped {@code A.g} case 5: open an episode, or refuse the open one. */
    private void openEpisode(View view, int position) {
        if (position < 0 || position >= this.episodes.size()) {
            return;
        }
        Context context = this.root.getContext();
        VideoModel current = this.video;
        String openBvid = current != null ? current.getBvid() : null;
        UgcEpisodeModel episode = this.episodes.get(position);
        if (TextUtils.equals(openBvid, episode.getBvid())) {
            InAppToast.show(context, context.getString(R.string.series_already_open), 0);
            return;
        }
        VideoModel arc = episode.getArc();
        if (arc == null) {
            return;
        }
        arc.setCid(episode.getCid());
        if (arc.getAid() == 0 && arc.getId() != 0) {
            arc.setAid(arc.getId());
        }
        if (arc.getAid() == 0 && !TextUtils.isEmpty(arc.getBvid())) {
            arc.setAid(VideoId.toAid(arc.getBvid()));
        }
        if (arc.getAid() != 0 && TextUtils.isEmpty(arc.getBvid())) {
            arc.setBvid(VideoId.toBvid(arc.getAid()));
        }
        VideoAdapterNavigator.openVideoDetailOrPlayer(context, arc, true);
    }
}
