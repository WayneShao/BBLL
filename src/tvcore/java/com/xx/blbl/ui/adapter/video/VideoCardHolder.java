package com.xx.blbl.ui.adapter.video;

import android.text.Html;
import android.text.TextUtils;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.BangumiModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoStatModel;
import com.xx.blbl.playback.PlaybackTime;

/**
 * Card holder for {@code cell_video}, used by the recommendation, category,
 * search and detail-recommendation lists.
 *
 * <p>Direct port of the shipped {@code p138v5.j}. The shipped class was built
 * by {@code O6.a.r(view, onItemClick, onFocus)} with {@code z7 = false}; the
 * single-line title variant ({@code px30}, one line) is kept available for the
 * callers that request it.</p>
 */
public final class VideoCardHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView imageView;
    public final AppCompatTextView title;
    public final AppCompatImageView avatar;
    public final AppCompatTextView owner;
    public final AppCompatTextView playCount;
    public final AppCompatImageView playIcon;
    public final AppCompatTextView danmakuCount;
    public final AppCompatImageView danmakuIcon;
    public final AppCompatTextView duration;
    public final ConstraintLayout clickView;
    private boolean danmakuRequested = true;
    private boolean pendingMetaRefresh;

    public VideoCardHolder(View view, ItemClick onItemClick, boolean singleLineTitle, ItemFocus onFocus) {
        super(view);
        this.imageView = view.findViewById(R.id.imageView);
        AppCompatTextView titleView = view.findViewById(R.id.textView);
        this.title = titleView;
        this.avatar = view.findViewById(R.id.image_avatar);
        this.owner = view.findViewById(R.id.textView_owner);
        this.playCount = view.findViewById(R.id.text_play_count);
        this.playIcon = view.findViewById(R.id.icon_play_count);
        this.danmakuCount = view.findViewById(R.id.text_danmaku_count);
        this.danmakuIcon = view.findViewById(R.id.icon_danmaku);
        this.duration = view.findViewById(R.id.text_duration);
        ConstraintLayout layout = view.findViewById(R.id.click_view);
        this.clickView = layout;
        layout.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        this.imageView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int newWidth = right - left;
            int oldWidth = oldRight - oldLeft;
            if (newWidth > 0 && newWidth != oldWidth) {
                scheduleMetaOverlayRefresh();
            }
        });
        if (singleLineTitle) {
            titleView.setTextSize(0, titleView.getContext().getResources().getDimension(R.dimen.px30));
            titleView.setMaxLines(1);
            titleView.setMinLines(1);
        }
        if (onFocus != null) {
            layout.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    onFocus.onFocus(v, getBindingAdapterPosition());
                }
            });
        }
    }

    public void setOnItemLongClick(ItemLongClick listener) {
        if (listener == null) {
            this.clickView.setOnLongClickListener(null);
            this.clickView.setLongClickable(false);
            return;
        }
        this.clickView.setLongClickable(true);
        this.clickView.setOnLongClickListener(v -> listener.onLongClick(v, getBindingAdapterPosition()));
    }

    /** Shipped {@code p138v5.j.a(VideoModel)}. */
    public void bindVideo(VideoModel videoModel) {
        this.duration.setText(PlaybackTime.formatSeconds(videoModel.getDuration()));
        OwnerModel ownerModel = videoModel.getOwner();
        if (ownerModel != null) {
            this.owner.setText(String.format("%s · %s", ownerModel.getName(),
                    VideoTextFormat.publishDate(videoModel.getPubdate())));
            this.avatar.setVisibility(View.VISIBLE);
        } else {
            this.avatar.setVisibility(View.GONE);
            this.owner.setText(VideoTextFormat.publishDate(videoModel.getPubdate()));
        }
        VideoStatModel stat = videoModel.getStat();
        if (stat != null) {
            this.playIcon.setVisibility(View.VISIBLE);
            this.playCount.setVisibility(View.VISIBLE);
            this.playCount.setText(VideoTextFormat.playCount(stat.getView()));
            this.danmakuCount.setText(VideoTextFormat.playCount(stat.getDanmaku()));
            this.danmakuRequested = true;
        }
        BangumiModel bangumi = videoModel.getBangumi();
        if (bangumi != null) {
            this.title.setText(bangumi.getLong_title());
            VideoThumbnail.load(bangumi.getCover(), this.imageView);
        } else {
            VideoThumbnail.load(videoModel.getPic(), this.imageView);
            this.title.setText(videoModel.getTitle());
        }
        refreshMetaOverlay();
    }

    /** Shipped search branch of {@code p031e5.b.onBindViewHolder}. */
    public void bindSearch(SearchItemModel searchItemModel) {
        this.duration.setText(searchItemModel.getDuration());
        if (!TextUtils.isEmpty(searchItemModel.getAuthor())) {
            this.owner.setText(String.format("%s · %s", searchItemModel.getAuthor(),
                    VideoTextFormat.publishDate(searchItemModel.getPubdate())));
        } else if (!TextUtils.isEmpty(searchItemModel.getUname())) {
            this.owner.setText(searchItemModel.getUname());
        }
        if (searchItemModel.getPlay() != 0) {
            this.playCount.setText(VideoTextFormat.playCount(searchItemModel.getPlay()));
            this.playCount.setVisibility(View.VISIBLE);
            this.playIcon.setVisibility(View.VISIBLE);
        } else if (searchItemModel.getOnline() != 0) {
            this.playCount.setVisibility(View.VISIBLE);
            this.playIcon.setVisibility(View.VISIBLE);
            this.playCount.setText(VideoTextFormat.playCount(searchItemModel.getOnline()));
        } else {
            this.playCount.setVisibility(View.GONE);
            this.playIcon.setVisibility(View.GONE);
        }
        if (searchItemModel.getDanmaku() == 0) {
            this.danmakuRequested = false;
            this.danmakuCount.setVisibility(View.GONE);
            this.danmakuIcon.setVisibility(View.GONE);
        } else {
            this.danmakuRequested = true;
            this.danmakuCount.setVisibility(View.VISIBLE);
            this.danmakuIcon.setVisibility(View.VISIBLE);
            this.danmakuCount.setText(VideoTextFormat.playCount(searchItemModel.getDanmaku()));
        }
        this.title.setText(Html.fromHtml(searchItemModel.getTitle()));
        if (!TextUtils.isEmpty(searchItemModel.getPic())) {
            VideoThumbnail.load(searchItemModel.getPic(), this.imageView);
        } else if (!TextUtils.isEmpty(searchItemModel.getCover())) {
            VideoThumbnail.load(searchItemModel.getCover(), this.imageView);
        }
        refreshMetaOverlay();
    }

    /**
     * Records whether the current card wants the danmaku counter visible and
     * applies the narrow-card fit check (hiding danmaku when it would collide
     * with the right-aligned duration).
     */
    public void setDanmakuRequested(boolean requested) {
        this.danmakuRequested = requested;
        refreshMetaOverlay();
    }

    /** Re-evaluates whether the middle danmaku group fits beside play count and duration. */
    public void refreshMetaOverlay() {
        applyMetaOverlay(this.imageView.getWidth());
    }

    private void scheduleMetaOverlayRefresh() {
        if (!this.imageView.isInLayout()) {
            applyMetaOverlay(this.imageView.getWidth());
            return;
        }
        if (this.pendingMetaRefresh) {
            return;
        }
        this.pendingMetaRefresh = true;
        this.imageView.post(() -> {
            this.pendingMetaRefresh = false;
            applyMetaOverlay(this.imageView.getWidth());
        });
    }

    void applyMetaOverlay(int availableWidth) {
        boolean showDanmaku = this.danmakuRequested && fitsDanmaku(availableWidth);
        int visibility = showDanmaku ? View.VISIBLE : View.GONE;
        if (this.danmakuIcon.getVisibility() != visibility) {
            this.danmakuIcon.setVisibility(visibility);
        }
        if (this.danmakuCount.getVisibility() != visibility) {
            this.danmakuCount.setVisibility(visibility);
        }
    }

    private boolean fitsDanmaku(int availableWidth) {
        if (availableWidth <= 0) {
            return true;
        }
        android.content.res.Resources res = this.imageView.getResources();
        int pad = res.getDimensionPixelSize(R.dimen.px10);
        int iconGap = res.getDimensionPixelSize(R.dimen.px5);
        int iconSize = res.getDimensionPixelSize(R.dimen.px30);
        int playGroup = this.playCount.getVisibility() == View.VISIBLE
                ? pad + iconSize + iconGap + measureText(this.playCount)
                : 0;
        int danmakuGroup = (playGroup > 0 ? pad : pad)
                + iconSize + iconGap + measureText(this.danmakuCount);
        int durationGroup = this.duration.getVisibility() == View.VISIBLE
                && !TextUtils.isEmpty(this.duration.getText())
                ? pad + measureText(this.duration) + pad
                : pad;
        return shouldShowDanmaku(availableWidth, playGroup, danmakuGroup, durationGroup);
    }

    private static int measureText(AppCompatTextView view) {
        CharSequence text = view.getText();
        if (TextUtils.isEmpty(text)) {
            return 0;
        }
        return (int) Math.ceil(view.getPaint().measureText(text, 0, text.length()));
    }

    static boolean shouldShowDanmaku(int availableWidth, int playGroupWidth,
            int danmakuGroupWidth, int durationGroupWidth) {
        if (availableWidth <= 0) {
            return true;
        }
        return playGroupWidth + danmakuGroupWidth + durationGroupWidth <= availableWidth;
    }
}
