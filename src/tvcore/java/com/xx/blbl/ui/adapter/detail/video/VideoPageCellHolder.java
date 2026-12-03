package com.xx.blbl.ui.adapter.detail.video;

import android.text.TextUtils;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Multipart (pages) cell holder for {@code cell_episode}.
 *
 * <p>Direct port of the shipped {@code p160z5.b} as it is used by the detail
 * page's page rail. The shipped holder is a bare view holder: the page rail's
 * mode-4 bind branch fills it in. The detail page keeps only the cover, the
 * part title and the "now playing" icon, so the position, badge and cover
 * scrim are hidden.</p>
 */
final class VideoPageCellHolder extends RecyclerView.ViewHolder {

    private static final Lazy<SessionState> CONFIG =
            KoinJavaComponent.inject(SessionState.class, null, null);

    private final AppCompatImageView cover;
    private final AppCompatTextView position;
    private final AppCompatTextView title;
    private final AppCompatTextView badge;
    private final AppCompatImageView playIcon;
    private final View viewCover;

    VideoPageCellHolder(View view, ItemClick onItemClick) {
        super(view);
        this.cover = view.findViewById(R.id.imageView);
        this.position = view.findViewById(R.id.text_position);
        this.title = view.findViewById(R.id.text_title);
        this.badge = view.findViewById(R.id.text_badge);
        this.playIcon = view.findViewById(R.id.icon_play);
        this.viewCover = view.findViewById(R.id.view_cover);
        View clickView = view.findViewById(R.id.click_view);
        clickView.getLayoutParams().width = CONFIG.getValue().videoWidth / 5;
        clickView.setOnClickListener(
                v -> onItemClick.onClick(v, getBindingAdapterPosition()));
    }

    /** Shipped mode-4 {@code default:} branch of {@code p031e5.j.onBindViewHolder}. */
    void bind(VideoPvModel page, VideoModel video) {
        String pic = video != null ? video.getPic() : null;
        if (!TextUtils.isEmpty(page.getFirst_frame())) {
            VideoThumbnail.load(page.getFirst_frame(), this.cover);
        } else if (pic != null) {
            VideoThumbnail.load(pic, this.cover);
        }
        this.viewCover.setVisibility(View.GONE);
        this.position.setVisibility(View.GONE);
        this.badge.setVisibility(View.GONE);
        if (TextUtils.isEmpty(page.getPart())) {
            this.title.setVisibility(View.GONE);
        } else {
            this.title.setVisibility(View.VISIBLE);
            this.title.setText(page.getPart());
        }
        boolean playing = video != null && video.getCid() == page.getCid();
        this.playIcon.setVisibility(playing ? View.VISIBLE : View.GONE);
    }
}
