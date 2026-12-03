package com.xx.blbl.ui.adapter.detail.series;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.BadgeInfoModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Episode/section cell holder for {@code cell_episode}.
 *
 * <p>Direct port of the shipped {@code p160z5.b}. The same holder serves the
 * flat episode rail ({@code p055i5.b}) and the section rail ({@code p031e5.f}
 * case 3), so it has two bind variants: the episode card shows the cover,
 * episode number, optional badge and long title, while the section card keeps
 * only the cover and the video title.</p>
 */
public final class SeriesEpisodeCellHolder extends RecyclerView.ViewHolder {

    private static final Lazy<SessionState> CONFIG =
            KoinJavaComponent.inject(SessionState.class, null, null);

    private final AppCompatImageView cover;
    private final AppCompatTextView position;
    private final AppCompatTextView title;
    private final AppCompatTextView badge;
    private final View viewCover;

    public SeriesEpisodeCellHolder(View view, ItemClick onItemClick) {
        super(view);
        this.cover = view.findViewById(R.id.imageView);
        this.position = view.findViewById(R.id.text_position);
        this.title = view.findViewById(R.id.text_title);
        this.badge = view.findViewById(R.id.text_badge);
        this.viewCover = view.findViewById(R.id.view_cover);
        View clickView = view.findViewById(R.id.click_view);
        clickView.getLayoutParams().width = CONFIG.getValue().videoWidth / 5;
        clickView.setOnClickListener(
                v -> onItemClick.onClick(v, getBindingAdapterPosition()));
    }

    /** Shipped {@code p055i5.b.onBindViewHolder}: a flat episode card. */
    void bindEpisode(EpisodeModel episode) {
        VideoThumbnail.load(episode.getCover(), this.cover);
        this.position.setText(episode.getTitle());
        BadgeInfoModel badgeInfo = episode.getBadge_info();
        if (badgeInfo == null || TextUtils.isEmpty(episode.getBadge())) {
            this.badge.setVisibility(View.GONE);
        } else {
            this.badge.setVisibility(View.VISIBLE);
            this.badge.setText(episode.getBadge());
            try {
                if (!TextUtils.isEmpty(badgeInfo.getBg_color_night())) {
                    Drawable drawable = ContextCompat.getDrawable(this.badge.getContext(),
                            R.drawable.badge_background);
                    if (drawable != null) {
                        drawable = drawable.mutate();
                        drawable.setTint(Color.parseColor(badgeInfo.getBg_color_night()));
                        this.badge.setBackground(drawable);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (TextUtils.isEmpty(episode.getLong_title())) {
            this.title.setVisibility(View.GONE);
        } else {
            this.title.setVisibility(View.VISIBLE);
            this.title.setText(episode.getLong_title());
        }
    }

    /** Shipped {@code p031e5.f} case 3: a section card keeps only the title. */
    void bindSection(VideoModel video) {
        VideoThumbnail.load(video.getCover(), this.cover);
        this.viewCover.setVisibility(View.GONE);
        this.position.setVisibility(View.GONE);
        this.badge.setVisibility(View.GONE);
        if (TextUtils.isEmpty(video.getTitle())) {
            this.title.setVisibility(View.GONE);
        } else {
            this.title.setVisibility(View.VISIBLE);
            this.title.setText(video.getTitle());
        }
    }
}
