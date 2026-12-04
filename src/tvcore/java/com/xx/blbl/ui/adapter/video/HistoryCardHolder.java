package com.xx.blbl.ui.adapter.video;

import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.HistoryModel;
import com.xx.blbl.model.video.HistoryVideoModel;
import com.xx.blbl.playback.PlaybackTime;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Card holder for {@code cell_video} in history mode.
 *
 * <p>Direct port of the shipped {@code p138v5.e}. It hides the avatar-owner row,
 * both stat icons and both stat labels, and turns the otherwise hidden
 * {@code progressBar} on. The bind logic itself lived in
 * {@code p031e5.b.onBindViewHolder} and is reproduced here.</p>
 */
public final class HistoryCardHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView imageView;
    public final AppCompatTextView title;
    public final ProgressBar progressBar;
    public final AppCompatTextView owner;
    public final AppCompatTextView duration;
    public final ConstraintLayout clickView;

    private final AppCompatImageView avatar;
    private final AppCompatImageView playIcon;
    private final AppCompatTextView playCount;
    private final AppCompatImageView danmakuIcon;
    private final AppCompatTextView danmakuCount;

    public HistoryCardHolder(View view, ItemClick onItemClick, ItemFocus onFocus) {
        super(view);
        this.imageView = view.findViewById(R.id.imageView);
        this.title = view.findViewById(R.id.textView);
        this.avatar = view.findViewById(R.id.image_avatar);
        this.playIcon = view.findViewById(R.id.icon_play_count);
        this.danmakuIcon = view.findViewById(R.id.icon_danmaku);
        this.progressBar = view.findViewById(R.id.progressBar);
        this.owner = view.findViewById(R.id.textView_owner);
        this.playCount = view.findViewById(R.id.text_play_count);
        this.danmakuCount = view.findViewById(R.id.text_danmaku_count);
        this.duration = view.findViewById(R.id.text_duration);
        ConstraintLayout layout = view.findViewById(R.id.click_view);
        this.clickView = layout;
        layout.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        this.avatar.setVisibility(View.GONE);
        this.playIcon.setVisibility(View.GONE);
        this.playCount.setVisibility(View.GONE);
        this.danmakuIcon.setVisibility(View.GONE);
        this.danmakuCount.setVisibility(View.GONE);
        this.progressBar.setVisibility(View.VISIBLE);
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

    /** Shipped history branch of {@code p031e5.b.onBindViewHolder}. */
    public void bind(HistoryVideoModel historyVideoModel) {
        this.title.setText(historyVideoModel.getTitle());
        this.progressBar.setMax((int) historyVideoModel.getDuration());
        this.progressBar.setProgress((int) historyVideoModel.getProgress());
        HistoryModel history = historyVideoModel.getHistory();
        boolean live = TextUtils.equals(history != null ? history.getBusiness() : null, "live");
        if (live) {
            this.duration.setText(historyVideoModel.getBadge());
        } else {
            this.duration.setText(String.format("%s/%s",
                    PlaybackTime.formatSeconds(historyVideoModel.getProgress()),
                    PlaybackTime.formatSeconds(historyVideoModel.getDuration())));
        }
        long second = 1000;
        Date date = new Date(historyVideoModel.getView_at() * second);
        long days = ((new Date().getTime() - date.getTime()) / second) / 86400;
        String text;
        if (days == 0) {
            text = String.format("今天 %s", new SimpleDateFormat("HH:mm", Locale.CHINA).format(date));
        } else if (days == 1) {
            text = String.format("昨天 %s", new SimpleDateFormat("HH:mm", Locale.CHINA).format(date));
        } else if (days == 2) {
            text = String.format("前天 %s", new SimpleDateFormat("HH:mm", Locale.CHINA).format(date));
        } else if (days > 365) {
            text = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(date);
        } else {
            text = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(date);
        }
        this.owner.setText(text);
        VideoThumbnail.load(historyVideoModel.getCover(), this.imageView);
    }
}
