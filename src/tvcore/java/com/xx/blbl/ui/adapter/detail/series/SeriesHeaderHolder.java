package com.xx.blbl.ui.adapter.detail.series;

import android.content.Context;
import android.view.View;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.session.SessionState;
import com.bumptech.glide.Glide;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.CheckUserSeriesResult;
import com.xx.blbl.model.series.EpisodeProgressModel;
import com.xx.blbl.model.series.EpisodesDetailModel;
import com.xx.blbl.model.series.FollowSeriesResult;
import com.xx.blbl.model.series.SeriesUserState;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import com.xx.blbl.ui.adapter.video.PosterThumbnail;
import com.xx.blbl.ui.view.InAppToast;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Header row of the series detail page.
 *
 * <p>Direct port of the shipped {@code p160z5.h} plus its mode-2 bind branch in
 * {@code p031e5.j}. The header owns the square top image, the portrait cover,
 * the title/subtitle/description block, the "last watched" line and the two
 * buttons. The continue button replays the saved episode at its saved second,
 * and the follow button toggles the season relation; both report focus with
 * their adapter position so the page can scroll back to the header.</p>
 */
final class SeriesHeaderHolder extends RecyclerView.ViewHolder {

    private static final Lazy<SessionState> CONFIG =
            KoinJavaComponent.inject(SessionState.class, null, null);

    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);

    private final SeriesDetailAdapter adapter;
    private final AppCompatImageView cover;
    private final AppCompatImageView top;
    private final AppCompatTextView title;
    private final AppCompatTextView subtitle;
    private final AppCompatTextView description;
    private final AppCompatTextView watchInfo;
    private final AppCompatButton continueButton;
    private final AppCompatButton followButton;

    private EpisodesDetailModel model;
    private EpisodeModel lastEpisode;
    private long lastTime;
    private boolean followed;
    private boolean busy;

    SeriesHeaderHolder(View view, SeriesDetailAdapter adapter) {
        super(view);
        this.adapter = adapter;
        this.cover = view.findViewById(R.id.image_cover);
        this.top = view.findViewById(R.id.image_top);
        this.title = view.findViewById(R.id.text_title);
        this.subtitle = view.findViewById(R.id.text_subtitle);
        this.description = view.findViewById(R.id.text_description);
        this.watchInfo = view.findViewById(R.id.text_watch_info);
        this.continueButton = view.findViewById(R.id.button_continue_watch);
        this.followButton = view.findViewById(R.id.button_follow_series);

        this.continueButton.setTag("continueWatch");
        this.followButton.setTag("followSeries");

        this.continueButton.setOnClickListener(v -> openContinue(v.getContext()));
        this.followButton.setOnClickListener(v -> toggleFollow());

        View.OnFocusChangeListener focus = (v, hasFocus) -> {
            ItemFocus listener = this.adapter.currentFocus();
            if (listener != null) {
                listener.onFocus(v, getBindingAdapterPosition());
            }
        };
        this.continueButton.setOnFocusChangeListener(focus);
        this.followButton.setOnFocusChangeListener(focus);
    }

    /** Shipped mode-2 header branch. */
    void bind(EpisodesDetailModel detail) {
        this.model = detail;
        Context context = this.itemView.getContext();
        PosterThumbnail.load(detail.getCover(), this.cover);

        if (isClassicsTheme(context)) {
            this.top.setVisibility(View.GONE);
        } else {
            Glide.with(context.getApplicationContext())
                    .asDrawable()
                    .load(detail.getSquare_cover())
                    .into(this.top);
        }

        this.title.setText(detail.getSeason_title());
        this.subtitle.setText(SeriesHeaderText.subtitle(detail));
        this.description.setText(detail.getEvaluate());

        SeriesUserState state = detail.getUser_status();
        EpisodeProgressModel progress = state != null ? state.getProgress() : null;
        if (state == null || progress == null) {
            this.watchInfo.setVisibility(View.GONE);
            this.continueButton.setText(context.getString(R.string.start_watch));
            this.lastEpisode =
                    SeriesHeaderText.lastEpisode(detail, null, this.lastEpisode);
        } else {
            this.watchInfo.setVisibility(View.VISIBLE);
            this.lastTime = progress.getLast_time();
            this.watchInfo.setText(context.getString(
                    R.string.last_watch_,
                    progress.getLast_ep_index(),
                    SeriesHeaderText.watchTime(progress.getLast_time())));
            this.continueButton.setText(context.getString(R.string.continue_watch));
            this.lastEpisode =
                    SeriesHeaderText.lastEpisode(detail, progress, this.lastEpisode);
            if (detail.getEpisodes() == null) {
                // Shipped fallback: the progress episode list is only built
                // when getEpisodes() is non-null, so this branch always ends
                // with the default continue text and no episode.
                this.watchInfo.setVisibility(View.GONE);
                this.continueButton.setText(context.getString(R.string.start_watch));
            }
        }

        this.busy = true;
        NETWORK.getValue().checkSeriesUserState(detail.getSeason_id(), null,
                new StateCallback(this));
    }

    /** Shipped {@code p160z5.h.a(h)}: refresh the follow button style and text. */
    private void refreshFollow() {
        boolean animation = this.model != null && this.model.getType() == 1;
        if (this.followed) {
            this.followButton.setBackgroundResource(R.drawable.button_common_2);
            this.followButton.setText(this.followButton.getContext().getString(
                    animation ? R.string.followed_animation : R.string.followed_series));
        } else {
            this.followButton.setBackgroundResource(R.drawable.button_common);
            this.followButton.setText(this.followButton.getContext().getString(
                    animation ? R.string.follow_animation : R.string.follow_series));
        }
    }

    /** Shipped continue click: player with the saved second. */
    private void openContinue(Context context) {
        EpisodeModel episode = this.lastEpisode;
        if (episode == null) {
            return;
        }
        VideoModel video = new VideoModel();
        video.setTitle(episode.getLong_title());
        video.setPic(episode.getCover());
        video.setAid(episode.getAid());
        video.setBvid(episode.getBvid());
        video.setCid(episode.getCid());
        video.setPubdate(episode.getPub_time());
        video.setRedirect_url(episode.getShare_url());
        SeriesDetailNavigator.openContinue(context, video, this.lastTime * 1000L);
    }

    /** Shipped follow click: sign-in guard, then follow/cancel on the season. */
    private void toggleFollow() {
        if (this.busy) {
            return;
        }
        Context context = this.itemView.getContext();
        if (!CONFIG.getValue().isSignedIn) {
            InAppToast.show(context, context.getString(R.string.need_sign_in), 0);
            return;
        }
        EpisodesDetailModel detail = this.model;
        if (detail == null) {
            return;
        }
        this.busy = true;
        if (this.followed) {
            NETWORK.getValue().cancelFollowSeries(detail.getSeason_id(),
                    new FollowCallback(this, false));
        } else {
            NETWORK.getValue().followSeries(detail.getSeason_id(),
                    new FollowCallback(this, true));
        }
    }

    /** Shipped classics-theme guard of the square top image. */
    private static boolean isClassicsTheme(Context context) {
        return context instanceof MainActivity
                && context.getSharedPreferences("BLBL", Context.MODE_PRIVATE)
                        .getInt("theme", 1) == 3;
    }

    /** Shipped {@code r2.k} case 15: the initial user-state check. */
    private static final class StateCallback
            implements NetResultCallback<Base2Response<CheckUserSeriesResult>> {

        private final SeriesHeaderHolder holder;

        StateCallback(SeriesHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.busy = false;
        }

        @Override
        public void onResponse(Base2Response<CheckUserSeriesResult> response) {
            this.holder.busy = false;
            if (response == null) {
                return;
            }
            CheckUserSeriesResult result = response.getResult();
            if (result == null) {
                return;
            }
            this.holder.followed = result.getFollow() == 1;
            this.holder.refreshFollow();
        }
    }

    /** Shipped {@code p160z5.g}: follow/cancel result. */
    private static final class FollowCallback
            implements NetResultCallback<Base2Response<FollowSeriesResult>> {

        private final SeriesHeaderHolder holder;
        private final boolean follow;

        FollowCallback(SeriesHeaderHolder holder, boolean follow) {
            this.holder = holder;
            this.follow = follow;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.busy = false;
            InAppToast.show(this.holder.itemView.getContext(),
                    String.valueOf(throwable != null ? throwable.getMessage() : null), 0);
        }

        @Override
        public void onResponse(Base2Response<FollowSeriesResult> response) {
            this.holder.busy = false;
            if (response == null) {
                return;
            }
            FollowSeriesResult result = response.getResult();
            if (result == null) {
                return;
            }
            if (this.follow) {
                if (result.getStatus() != 0) {
                    this.holder.followed = true;
                    this.holder.refreshFollow();
                }
            } else if (result.getStatus() == 0) {
                this.holder.followed = false;
                this.holder.refreshFollow();
            }
            InAppToast.show(this.holder.itemView.getContext(), result.getToast(), 0);
        }
    }
}
