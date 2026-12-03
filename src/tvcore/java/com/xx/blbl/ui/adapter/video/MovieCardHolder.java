package com.xx.blbl.ui.adapter.video;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.Html;
import android.text.TextUtils;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.lane.LaneItemModel;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.series.BadgeInfoModel;
import com.xx.blbl.model.series.SeriesModel;
import com.xx.blbl.model.series.timeline.SeriesTimeLineModel;
import java.util.List;

/**
 * Card holder for {@code cell_movie}.
 *
 * <p>Direct port of the shipped {@code p138v5.g}, the portrait poster card used
 * by the series grid, the lane rail and the search "movie" grid. The bind
 * methods keep the shipped title fallbacks, subtitle rules and badge tinting
 * (the night colour is applied to {@code badge_background}).</p>
 */
public final class MovieCardHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView imageView;
    public final AppCompatTextView title;
    public final AppCompatTextView sub;
    public final AppCompatTextView badge;

    public MovieCardHolder(View view, ItemClick onItemClick, ItemFocus onFocus) {
        super(view);
        this.imageView = view.findViewById(R.id.imageView);
        this.title = view.findViewById(R.id.textView);
        this.sub = view.findViewById(R.id.text_sub);
        this.badge = view.findViewById(R.id.text_badge);
        ConstraintLayout layout = view.findViewById(R.id.click_view);
        layout.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        if (onFocus != null) {
            layout.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    onFocus.onFocus(v, getBindingAdapterPosition());
                }
            });
        }
    }

    /** Shipped {@code p138v5.g.b(SeriesModel)}. */
    public void bindSeries(SeriesModel seriesModel) {
        PosterThumbnail.load(seriesModel.getCover(), this.imageView);
        if (!TextUtils.isEmpty(seriesModel.getTitle())) {
            this.title.setVisibility(View.VISIBLE);
            this.title.setText(seriesModel.getTitle());
        } else if (TextUtils.isEmpty(seriesModel.getSeason_title())) {
            this.title.setVisibility(View.GONE);
        } else {
            this.title.setVisibility(View.VISIBLE);
            this.title.setText(seriesModel.getSeason_title());
        }
        this.sub.setText(seriesModel.getProgress());
        BadgeInfoModel badgeInfo = seriesModel.getBadge_info();
        if (badgeInfo == null || TextUtils.isEmpty(badgeInfo.getText())) {
            this.badge.setVisibility(View.GONE);
            return;
        }
        applyBadge(badgeInfo);
    }

    /** Shipped {@code p138v5.g.a(LaneItemModel)}. */
    public void bindLane(LaneItemModel laneItemModel) {
        PosterThumbnail.load(laneItemModel.getCover(), this.imageView);
        this.title.setText(laneItemModel.getTitle());
        if (!TextUtils.isEmpty(laneItemModel.getDesc())) {
            this.sub.setText(laneItemModel.getDesc());
            this.sub.setVisibility(View.VISIBLE);
        } else if (TextUtils.isEmpty(laneItemModel.getSubTitle())) {
            this.sub.setVisibility(View.GONE);
        } else {
            this.sub.setText(laneItemModel.getSubTitle());
            this.sub.setVisibility(View.VISIBLE);
        }
        BadgeInfoModel badgeInfo = laneItemModel.getBadge_info();
        if (badgeInfo == null) {
            this.badge.setVisibility(View.GONE);
            return;
        }
        applyBadge(badgeInfo);
    }

    /** Shipped timeline branch of {@code p031e5.f.onBindViewHolder} (mode 4). */
    public void bindTimeline(SeriesTimeLineModel seriesTimeLineModel) {
        PosterThumbnail.load(seriesTimeLineModel.getCover(), this.imageView);
        this.title.setText(seriesTimeLineModel.getTitle());
        if (TextUtils.isEmpty(seriesTimeLineModel.getDelay_reason())) {
            this.sub.setText(this.sub.getContext().getString(
                    R.string.pub_to_, seriesTimeLineModel.getPub_index()));
        } else {
            this.sub.setText(seriesTimeLineModel.getDelay_reason());
        }
        String day;
        switch (seriesTimeLineModel.getDayOfWeek()) {
            case 1:
                day = "\u5468\u4e00";
                break;
            case 2:
                day = "\u5468\u4e8c";
                break;
            case 3:
                day = "\u5468\u4e09";
                break;
            case 4:
                day = "\u5468\u56db";
                break;
            case 5:
                day = "\u5468\u4e94";
                break;
            case 6:
                day = "\u5468\u516d";
                break;
            case 7:
                day = "\u5468\u65e5";
                break;
            default:
                day = "";
                break;
        }
        this.badge.setText(day + " " + seriesTimeLineModel.getPub_time());
    }

    /** Shipped search branch of {@code p031e5.a.onBindViewHolder} (mode 3). */
    public void bindSearch(SearchItemModel searchItemModel) {
        PosterThumbnail.load(searchItemModel.getCover(), this.imageView);
        this.title.setText(Html.fromHtml(searchItemModel.getTitle()));
        this.sub.setText(searchItemModel.getDesc());
        List<BadgeInfoModel> badges = searchItemModel.getBadges();
        if (badges == null || badges.isEmpty()) {
            this.badge.setVisibility(View.GONE);
            return;
        }
        applyBadge(badges.get(0));
    }

    /** Shows {@code badgeInfo} on {@code text_badge} and tints its background. */
    private void applyBadge(BadgeInfoModel badgeInfo) {
        this.badge.setVisibility(View.VISIBLE);
        this.badge.setText(badgeInfo.getText());
        try {
            if (TextUtils.isEmpty(badgeInfo.getBg_color_night())) {
                return;
            }
            Drawable drawable = ContextCompat.getDrawable(this.badge.getContext(),
                    R.drawable.badge_background);
            if (drawable == null) {
                return;
            }
            drawable = drawable.mutate();
            drawable.setTint(Color.parseColor(badgeInfo.getBg_color_night()));
            this.badge.setBackground(drawable);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
