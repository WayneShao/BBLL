package com.xx.blbl.ui.view.youtubeTapView.youtube;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import androidx.media3.common.Player;
import com.xx.blbl.playback.PlaybackTime;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.youtubeTapView.youtube.views.CircleClipTapView;
import com.xx.blbl.ui.view.youtubeTapView.youtube.views.SecondsView;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public final class YouTubeOverlay extends ConstraintLayout {

    /* JADX INFO: renamed from: K, reason: collision with root package name */
    public final ConstraintLayout rootConstraintLayout;

    /* JADX INFO: renamed from: L, reason: collision with root package name */
    public final SecondsView secondsView;
    public final CircleClipTapView circleClipTapView;

    /* JADX INFO: renamed from: N, reason: collision with root package name */
    public final ProgressBar progressBar;

    /* JADX INFO: renamed from: O, reason: collision with root package name */
    public MyPlayerView playerView;

    /* JADX INFO: renamed from: P, reason: collision with root package name */
    public Player player;

    /* JADX INFO: renamed from: Q, reason: collision with root package name */
    public com.xx.blbl.ui.view.youtubeTapView.youtube.YouTubeOverlayPerformListener performListener;

    /* JADX INFO: renamed from: R, reason: collision with root package name */
    public int seekSeconds;

    /* JADX INFO: renamed from: S, reason: collision with root package name */
    public int textAppearanceResId;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public YouTubeOverlay(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        Intrinsics.checkNotNullParameter(context, "context");
        LayoutInflater.from(context).inflate(com.xx.blbl.R.layout.yt_overlay, (ViewGroup) this, true);
        View viewFindViewById = findViewById(com.xx.blbl.R.id.root_constraint_layout);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        this.rootConstraintLayout = (ConstraintLayout) viewFindViewById;
        View viewFindViewById2 = findViewById(com.xx.blbl.R.id.seconds_view);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        SecondsView secondsView = (SecondsView) viewFindViewById2;
        this.secondsView = secondsView;
        View viewFindViewById3 = findViewById(com.xx.blbl.R.id.circle_clip_tap_view);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById3, "findViewById(...)");
        CircleClipTapView circleClipTapView = (CircleClipTapView) viewFindViewById3;
        this.circleClipTapView = circleClipTapView;
        View viewFindViewById4 = findViewById(com.xx.blbl.R.id.progress_bar);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById4, "findViewById(...)");
        this.progressBar = (ProgressBar) viewFindViewById4;
        if (attributeSet != null) {
            TypedArray typedArrayObtainStyledAttributes = getContext().obtainStyledAttributes(attributeSet, com.xx.blbl.R.styleable.YouTubeOverlay, 0, 0);
            Intrinsics.checkNotNullExpressionValue(typedArrayObtainStyledAttributes, "obtainStyledAttributes(...)");
            setAnimationDuration(typedArrayObtainStyledAttributes.getInt(com.xx.blbl.R.styleable.YouTubeOverlay_yt_animationDuration, 650));
            this.seekSeconds = typedArrayObtainStyledAttributes.getInt(com.xx.blbl.R.styleable.YouTubeOverlay_yt_seekSeconds, 10);
            setIconAnimationDuration(typedArrayObtainStyledAttributes.getInt(com.xx.blbl.R.styleable.YouTubeOverlay_yt_iconAnimationDuration, 750));
            setArcSize$app_appRelease(typedArrayObtainStyledAttributes.getDimensionPixelSize(com.xx.blbl.R.styleable.YouTubeOverlay_yt_arcSize, getContext().getResources().getDimensionPixelSize(com.xx.blbl.R.dimen.px100)));
            setTapCircleColor(typedArrayObtainStyledAttributes.getColor(com.xx.blbl.R.styleable.YouTubeOverlay_yt_tapCircleColor, ContextCompat.getColor(context, com.xx.blbl.R.color.dtpv_yt_tap_circle_color)));
            setCircleBackgroundColor(typedArrayObtainStyledAttributes.getColor(com.xx.blbl.R.styleable.YouTubeOverlay_yt_backgroundCircleColor, ContextCompat.getColor(context, com.xx.blbl.R.color.dtpv_yt_background_circle_color)));
            setTextAppearance(typedArrayObtainStyledAttributes.getResourceId(com.xx.blbl.R.styleable.YouTubeOverlay_yt_textAppearance, com.xx.blbl.R.style.YTOSecondsTextAppearance));
            setIcon(typedArrayObtainStyledAttributes.getResourceId(com.xx.blbl.R.styleable.YouTubeOverlay_yt_icon, com.xx.blbl.R.drawable.ic_play_triangle));
            typedArrayObtainStyledAttributes.recycle();
        } else {
            setArcSize$app_appRelease(getContext().getResources().getDimensionPixelSize(com.xx.blbl.R.dimen.px100));
            setTapCircleColor(ContextCompat.getColor(context, com.xx.blbl.R.color.dtpv_yt_tap_circle_color));
            setCircleBackgroundColor(ContextCompat.getColor(context, com.xx.blbl.R.color.dtpv_yt_background_circle_color));
            setAnimationDuration(650L);
            setIconAnimationDuration(750L);
            this.seekSeconds = 10;
            setTextAppearance(com.xx.blbl.R.style.YTOSecondsTextAppearance);
        }
        secondsView.setForward(true);
        positionSecondsView(true);
        circleClipTapView.setPerformAtEnd(new YouTubeOverlayAnimationEndCallback(this));
    }

    private final void setAnimationDuration(long j7) {
        this.circleClipTapView.setAnimationDuration(j7);
    }

    private final void setCircleBackgroundColor(int i4) {
        this.circleClipTapView.setCircleBackgroundColor(i4);
    }

    private final void setIcon(int i4) {
        SecondsView secondsView = this.secondsView;
        secondsView.stopAnimation();
        secondsView.setIcon(i4);
    }

    private final void setIconAnimationDuration(long j7) {
        this.secondsView.setCycleDuration(j7);
    }

    private final void setTapCircleColor(int i4) {
        this.circleClipTapView.setCircleColor(i4);
    }

    private final void setTextAppearance(int i4) {
        TextViewCompat.setTextAppearance(this.secondsView.getTextView(), i4);
        this.textAppearanceResId = i4;
    }

    public final long getAnimationDuration() {
        return this.circleClipTapView.getAnimationDuration();
    }

    public final float getArcSize() {
        return this.circleClipTapView.getArcSize();
    }

    public final int getCircleBackgroundColor() {
        return this.circleClipTapView.getCircleBackgroundColor();
    }

    public final int getIcon() {
        return this.secondsView.getIcon();
    }

    public final long getIconAnimationDuration() {
        return this.secondsView.getCycleDuration();
    }

    public final TextView getSecondsTextView() {
        return this.secondsView.getTextView();
    }

    public final int getSeekSeconds() {
        return this.seekSeconds;
    }

    public final int getTapCircleColor() {
        return this.circleClipTapView.getCircleColor();
    }

    public final int getTextAppearance() {
        return this.textAppearanceResId;
    }

    public final void positionSecondsView(boolean z7) {
        ConstraintSet constraints = new ConstraintSet();
        ConstraintLayout constraintLayout = this.rootConstraintLayout;
        constraints.clone(constraintLayout);
        SecondsView secondsView = this.secondsView;
        int edge = z7 ? ConstraintSet.END : ConstraintSet.START;
        constraints.clear(secondsView.getId(), z7 ? ConstraintSet.START : ConstraintSet.END);
        constraints.connect(secondsView.getId(), edge, ConstraintSet.PARENT_ID, edge);
        secondsView.stopAnimation();
        ValueAnimator valueAnimator = secondsView.firstAnimator;
        if (valueAnimator != null) {
            valueAnimator.start();
        }
        constraints.applyTo(constraintLayout);
    }

    public final void onDoubleTapProgressUp(float x, float y) {
        Player player = this.player;
        if (player == null || this.playerView == null) {
            return;
        }
        Boolean forward = this.performListener == null ? null : this.performListener.shouldForward(player, this.playerView, x);
        SecondsView secondsView = this.secondsView;
        if (getVisibility() != View.VISIBLE) {
            if (forward == null) {
                return;
            }
            if (this.performListener != null) {
                this.performListener.onAnimationStart();
            }
            secondsView.setVisibility(View.VISIBLE);
            secondsView.stopAnimation();
            if (secondsView.firstAnimator != null) {
                secondsView.firstAnimator.start();
            }
        }
        if (forward != null) {
            if (secondsView.isForward != forward) {
                positionSecondsView(forward);
                secondsView.setForward(forward);
                secondsView.setSeconds(0);
            }
            if (forward) {
                this.circleClipTapView.resetAnimation(new YouTubeOverlayForwardSeekAction(this, x, y));
            } else {
                this.circleClipTapView.resetAnimation(new YouTubeOverlayRewindSeekAction(this, x, y));
            }
            player = this.player;
            if (player != null) {
                // BBLL displays the positive step in the preview for both directions.
                secondsView.setCurrentProgressStr(PlaybackTime.formatSeconds(player.getCurrentPosition() / 1000 + this.seekSeconds));
            }
            secondsView.setSeconds(secondsView.getSeconds() + this.seekSeconds);
            player = this.player;
            if (player != null) {
                long stepMs = this.seekSeconds * 1000L;
                seekToPosition(player.getCurrentPosition() + (forward ? stepMs : -stepMs));
            }
        }
        player = this.player;
        if (player != null) {
            this.progressBar.setMax((int) player.getDuration());
            this.progressBar.setProgress((int) player.getCurrentPosition());
        }
    }

    public final void seekToPosition(Long positionMs) {
        Player player = this.player;
        if (positionMs == null || player == null) {
            return;
        }
        if (positionMs <= 0) {
            player.seekTo(0);
            return;
        }
        long durationMs = player.getDuration();
        if (positionMs >= durationMs) {
            player.seekTo(durationMs);
            return;
        }
        if (this.playerView != null) {
            this.playerView.keepInDoubleTapMode();
        }
        if (this.player != null) {
            this.player.seekTo(positionMs);
        }
    }

    public final void setArcSize$app_appRelease(float f7) {
        this.circleClipTapView.setArcSize(f7);
    }
}
