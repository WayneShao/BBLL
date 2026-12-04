package com.xx.blbl.ui.view.exoplayer;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.res.Resources;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import androidx.media3.ui.DefaultTimeBar;
import kotlin.jvm.internal.DefaultConstructorMarker;
import kotlin.jvm.internal.Intrinsics;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
@SuppressLint({"UnsafeOptInUsageError"})
public final class MyPlayerControlViewLayoutManager {
    private static final long ANIMATION_INTERVAL_MS = 2000;
    public static final Companion Companion = new Companion(null);
    private static final long DURATION_FOR_HIDING_ANIMATION_MS = 250;
    private static final long DURATION_FOR_SHOWING_ANIMATION_MS = 250;
    private static final int UX_STATE_ALL_VISIBLE = 0;
    private static final int UX_STATE_ANIMATING_HIDE = 3;
    private static final int UX_STATE_ANIMATING_SHOW = 4;
    private static final int UX_STATE_NONE_VISIBLE = 2;
    private static final int UX_STATE_ONLY_PROGRESS_VISIBLE = 1;
    private final ViewGroup basicControls;
    private final ViewGroup bottomBar;
    private final View controlsBackground;
    private final ViewGroup extraControls;
    private final ViewGroup extraControlsScrollView;
    private final AnimatorSet hideAllBarsAnimator;
    private final Runnable hideAllBarsRunnable;
    private final Runnable hideControllerRunnable;
    private final AnimatorSet hideMainBarAnimator;
    private final Runnable hideMainBarRunnable;
    private final AnimatorSet hideProgressBarAnimator;
    private final Runnable hideProgressBarRunnable;
    private boolean isAnimationEnabled;
    private boolean isMinimalMode;
    private final ViewGroup minimalControls;
    private boolean needToShowBars;
    private final View.OnLayoutChangeListener onLayoutChangeListener;
    private final ValueAnimator overflowHideAnimator;
    private final ValueAnimator overflowShowAnimator;
    private final View overflowShowButton;
    private final MyPlayerControlView playerControlView;
    private final AnimatorSet showAllBarsAnimator;
    private final Runnable showAllBarsRunnable;
    private final AnimatorSet showMainBarAnimator;
    private final List<View> shownButtons;
    private final View timeBar;
    private final ViewGroup timeView;
    private int uxState;
    private final ViewGroup viewBottomController;
    private final ViewGroup viewTitle;
    private final ViewGroup viewTopControls;

    public static final class Companion {
        private Companion() {
        }

        public /* synthetic */ Companion(DefaultConstructorMarker dVar) {
            this();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public final int getHeightWithMargins(View view) {
            if (view == null) {
                return 0;
            }
            int height = view.getHeight();
            ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
            if (!(layoutParams instanceof ViewGroup.MarginLayoutParams)) {
                return height;
            }
            ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
            return height + marginLayoutParams.topMargin + marginLayoutParams.bottomMargin;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public final int getWidthWithMargins(View view) {
            if (view == null) {
                return 0;
            }
            int width = view.getWidth();
            ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
            if (!(layoutParams instanceof ViewGroup.MarginLayoutParams)) {
                return width;
            }
            ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
            return width + marginLayoutParams.leftMargin + marginLayoutParams.rightMargin;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public final ObjectAnimator ofTranslationY(float f7, float f8, View view) {
            ObjectAnimator objectAnimatorOfFloat = ObjectAnimator.ofFloat(view, "translationY", f7, f8);
            Intrinsics.checkNotNullExpressionValue(objectAnimatorOfFloat, "ofFloat(...)");
            return objectAnimatorOfFloat;
        }
    }

    public MyPlayerControlViewLayoutManager(MyPlayerControlView playerControlView) {
        Intrinsics.checkNotNullParameter(playerControlView, "playerControlView");
        this.playerControlView = playerControlView;
        this.showAllBarsRunnable = new ControlViewLayoutRunnable(this, 0);
        this.hideAllBarsRunnable = new ControlViewLayoutRunnable(this, 3);
        this.hideProgressBarRunnable = new ControlViewLayoutRunnable(this, 4);
        this.hideMainBarRunnable = new ControlViewLayoutRunnable(this, 5);
        this.hideControllerRunnable = new ControlViewLayoutRunnable(this, 6);
        this.onLayoutChangeListener = new ControlViewLayoutChangeDispatcher(this, 1);
        this.isAnimationEnabled = true;
        this.uxState = 0;
        this.shownButtons = new ArrayList<>();
        this.controlsBackground = playerControlView.findViewById(com.xx.blbl.R.id.exo_controls_background);
        this.viewTopControls = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_center_controls);
        this.minimalControls = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_minimal_controls);
        ViewGroup viewGroup = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_bottom_bar);
        this.bottomBar = viewGroup;
        this.timeView = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_time);
        this.timeBar = playerControlView.findViewById(com.xx.blbl.R.id.exo_progress);
        this.viewTitle = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.view_title);
        this.viewBottomController = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.view_bottom_controller);
        this.basicControls = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_basic_controls);
        this.extraControls = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_extra_controls);
        this.extraControlsScrollView = (ViewGroup) playerControlView.findViewById(com.xx.blbl.R.id.exo_extra_controls_scroll_view);
        View viewFindViewById = playerControlView.findViewById(com.xx.blbl.R.id.exo_overflow_show);
        this.overflowShowButton = viewFindViewById;
        View viewFindViewById2 = playerControlView.findViewById(com.xx.blbl.R.id.exo_overflow_hide);
        if (viewFindViewById != null && viewFindViewById2 != null) {
            viewFindViewById.setOnClickListener(new View.OnClickListener() {
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MyPlayerControlViewLayoutManager._init_$lambda$6(MyPlayerControlViewLayoutManager.this, view);
                }
            });
            viewFindViewById2.setOnClickListener(new View.OnClickListener() {
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MyPlayerControlViewLayoutManager._init_$lambda$7(MyPlayerControlViewLayoutManager.this, view);
                }
            });
        }
        ValueAnimator valueAnimatorOfFloat = ValueAnimator.ofFloat(1.0f, 0.0f);
        valueAnimatorOfFloat.setInterpolator(new LinearInterpolator());
        valueAnimatorOfFloat.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                MyPlayerControlViewLayoutManager._init_$lambda$8(MyPlayerControlViewLayoutManager.this, valueAnimator);
            }
        });
        valueAnimatorOfFloat.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.10
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                View view = MyPlayerControlViewLayoutManager.this.controlsBackground;
                if (view != null) {
                    view.setVisibility(4);
                }
                ViewGroup viewGroup2 = MyPlayerControlViewLayoutManager.this.viewTopControls;
                if (viewGroup2 != null) {
                    viewGroup2.setVisibility(4);
                }
                ViewGroup viewGroup3 = MyPlayerControlViewLayoutManager.this.minimalControls;
                if (viewGroup3 != null) {
                    viewGroup3.setVisibility(4);
                }
                ViewGroup viewGroup4 = MyPlayerControlViewLayoutManager.this.viewBottomController;
                if (viewGroup4 != null) {
                    viewGroup4.setVisibility(4);
                }
                ViewGroup viewGroup5 = MyPlayerControlViewLayoutManager.this.viewTitle;
                if (viewGroup5 == null) {
                    return;
                }
                viewGroup5.setVisibility(4);
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                if (!(MyPlayerControlViewLayoutManager.this.timeBar instanceof DefaultTimeBar) || MyPlayerControlViewLayoutManager.this.isMinimalMode) {
                    return;
                }
                DefaultTimeBar defaultTimeBar = (DefaultTimeBar) MyPlayerControlViewLayoutManager.this.timeBar;
                defaultTimeBar.hideScrubber(250L);
            }
        });
        ValueAnimator valueAnimatorOfFloat2 = ValueAnimator.ofFloat(0.0f, 1.0f);
        valueAnimatorOfFloat2.setInterpolator(new LinearInterpolator());
        valueAnimatorOfFloat2.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                MyPlayerControlViewLayoutManager._init_$lambda$9(MyPlayerControlViewLayoutManager.this, valueAnimator);
            }
        });
        valueAnimatorOfFloat2.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.12
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                View view = MyPlayerControlViewLayoutManager.this.controlsBackground;
                if (view != null) {
                    view.setVisibility(0);
                }
                ViewGroup viewGroup2 = MyPlayerControlViewLayoutManager.this.viewTopControls;
                if (viewGroup2 != null) {
                    viewGroup2.setVisibility(0);
                }
                ViewGroup viewGroup3 = MyPlayerControlViewLayoutManager.this.minimalControls;
                if (viewGroup3 != null) {
                    viewGroup3.setVisibility(MyPlayerControlViewLayoutManager.this.isMinimalMode ? 0 : 4);
                }
                ViewGroup viewGroup4 = MyPlayerControlViewLayoutManager.this.viewBottomController;
                if (viewGroup4 != null) {
                    viewGroup4.setVisibility(0);
                }
                ViewGroup viewGroup5 = MyPlayerControlViewLayoutManager.this.viewTitle;
                if (viewGroup5 != null && !MyPlayerControlViewLayoutManager.this.playerControlView.isChapterNodeCardActive()) {
                    viewGroup5.setVisibility(0);
                }
                if (!(MyPlayerControlViewLayoutManager.this.timeBar instanceof DefaultTimeBar) || MyPlayerControlViewLayoutManager.this.isMinimalMode) {
                    return;
                }
                DefaultTimeBar defaultTimeBar = (DefaultTimeBar) MyPlayerControlViewLayoutManager.this.timeBar;
                defaultTimeBar.showScrubber(250L);
            }
        });
        Resources resources = playerControlView.getResources();
        float dimension = resources.getDimension(com.xx.blbl.R.dimen.px147) - resources.getDimension(com.xx.blbl.R.dimen.px4);
        float dimension2 = resources.getDimension(com.xx.blbl.R.dimen.px147);
        AnimatorSet animatorSet = new AnimatorSet();
        this.hideMainBarAnimator = animatorSet;
        animatorSet.setDuration(250L);
        animatorSet.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.13
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(1);
                if (MyPlayerControlViewLayoutManager.this.needToShowBars) {
                    MyPlayerControlViewLayoutManager.this.playerControlView.post(MyPlayerControlViewLayoutManager.this.showAllBarsRunnable);
                    MyPlayerControlViewLayoutManager.this.needToShowBars = false;
                }
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(3);
            }
        });
        AnimatorSet.Builder builderPlay = animatorSet.play(valueAnimatorOfFloat);
        Companion companion = Companion;
        builderPlay.with(companion.ofTranslationY(0.0f, dimension, viewGroup));
        AnimatorSet animatorSet2 = new AnimatorSet();
        this.hideProgressBarAnimator = animatorSet2;
        animatorSet2.setDuration(250L);
        animatorSet2.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.14
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(2);
                if (MyPlayerControlViewLayoutManager.this.needToShowBars) {
                    MyPlayerControlViewLayoutManager.this.playerControlView.post(MyPlayerControlViewLayoutManager.this.showAllBarsRunnable);
                    MyPlayerControlViewLayoutManager.this.needToShowBars = false;
                }
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(3);
            }
        });
        animatorSet2.play(companion.ofTranslationY(dimension, dimension2, viewGroup));
        AnimatorSet animatorSet3 = new AnimatorSet();
        this.hideAllBarsAnimator = animatorSet3;
        animatorSet3.setDuration(250L);
        animatorSet3.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.15
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(2);
                if (MyPlayerControlViewLayoutManager.this.needToShowBars) {
                    MyPlayerControlViewLayoutManager.this.playerControlView.post(MyPlayerControlViewLayoutManager.this.showAllBarsRunnable);
                    MyPlayerControlViewLayoutManager.this.needToShowBars = false;
                }
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(3);
            }
        });
        animatorSet3.play(valueAnimatorOfFloat).with(companion.ofTranslationY(0.0f, dimension2, viewGroup));
        AnimatorSet animatorSet4 = new AnimatorSet();
        this.showMainBarAnimator = animatorSet4;
        animatorSet4.setDuration(250L);
        animatorSet4.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.16
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(0);
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(4);
            }
        });
        animatorSet4.play(valueAnimatorOfFloat2).with(companion.ofTranslationY(dimension, 0.0f, viewGroup));
        AnimatorSet animatorSet5 = new AnimatorSet();
        this.showAllBarsAnimator = animatorSet5;
        animatorSet5.setDuration(250L);
        animatorSet5.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.17
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(0);
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.setUxState(4);
            }
        });
        animatorSet5.play(valueAnimatorOfFloat2).with(companion.ofTranslationY(dimension2, 0.0f, viewGroup));
        ValueAnimator valueAnimatorOfFloat3 = ValueAnimator.ofFloat(0.0f, 1.0f);
        Intrinsics.checkNotNullExpressionValue(valueAnimatorOfFloat3, "ofFloat(...)");
        this.overflowShowAnimator = valueAnimatorOfFloat3;
        valueAnimatorOfFloat3.setDuration(250L);
        valueAnimatorOfFloat3.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                MyPlayerControlViewLayoutManager._init_$lambda$10(MyPlayerControlViewLayoutManager.this, valueAnimator);
            }
        });
        valueAnimatorOfFloat3.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.19
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                if (MyPlayerControlViewLayoutManager.this.basicControls != null) {
                    MyPlayerControlViewLayoutManager.this.basicControls.setVisibility(4);
                }
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                if (MyPlayerControlViewLayoutManager.this.extraControlsScrollView != null) {
                    MyPlayerControlViewLayoutManager.this.extraControlsScrollView.setVisibility(0);
                    MyPlayerControlViewLayoutManager.this.extraControlsScrollView.setTranslationX(MyPlayerControlViewLayoutManager.this.extraControlsScrollView.getWidth());
                    MyPlayerControlViewLayoutManager.this.extraControlsScrollView.scrollTo(MyPlayerControlViewLayoutManager.this.extraControlsScrollView.getWidth(), 0);
                }
            }
        });
        ValueAnimator valueAnimatorOfFloat4 = ValueAnimator.ofFloat(1.0f, 0.0f);
        Intrinsics.checkNotNullExpressionValue(valueAnimatorOfFloat4, "ofFloat(...)");
        this.overflowHideAnimator = valueAnimatorOfFloat4;
        valueAnimatorOfFloat4.setDuration(250L);
        valueAnimatorOfFloat4.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator valueAnimator) {
                MyPlayerControlViewLayoutManager._init_$lambda$11(MyPlayerControlViewLayoutManager.this, valueAnimator);
            }
        });
        valueAnimatorOfFloat4.addListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.21
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                if (MyPlayerControlViewLayoutManager.this.extraControlsScrollView != null) {
                    MyPlayerControlViewLayoutManager.this.extraControlsScrollView.setVisibility(4);
                }
            }

            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationStart(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                if (MyPlayerControlViewLayoutManager.this.basicControls != null) {
                    MyPlayerControlViewLayoutManager.this.basicControls.setVisibility(0);
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$0(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.showAllBars();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$1(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.hideAllBars();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$10(MyPlayerControlViewLayoutManager this$0, ValueAnimator animation) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(animation, "animation");
        Object animatedValue = animation.getAnimatedValue();
        Intrinsics.checkNotNull(animatedValue, "null cannot be cast to non-null type kotlin.Float");
        this$0.animateOverflow(((Float) animatedValue).floatValue());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$11(MyPlayerControlViewLayoutManager this$0, ValueAnimator animation) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(animation, "animation");
        Object animatedValue = animation.getAnimatedValue();
        Intrinsics.checkNotNull(animatedValue, "null cannot be cast to non-null type kotlin.Float");
        this$0.animateOverflow(((Float) animatedValue).floatValue());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$2(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.hideProgressBar();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$3(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.hideMainBar();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$4(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.hideController();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$5(MyPlayerControlViewLayoutManager this$0, View v2, int i4, int i7, int i8, int i9, int i10, int i11, int i12, int i13) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(v2, "v");
        this$0.onLayoutChange(v2, i4, i7, i8, i9, i10, i11, i12, i13);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$6(MyPlayerControlViewLayoutManager this$0, View v2) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(v2, "v");
        this$0.onOverflowButtonClick(v2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$7(MyPlayerControlViewLayoutManager this$0, View v2) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(v2, "v");
        this$0.onOverflowButtonClick(v2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$8(MyPlayerControlViewLayoutManager this$0, ValueAnimator animation) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(animation, "animation");
        Object animatedValue = animation.getAnimatedValue();
        Intrinsics.checkNotNull(animatedValue, "null cannot be cast to non-null type kotlin.Float");
        float fFloatValue = ((Float) animatedValue).floatValue();
        View view = this$0.controlsBackground;
        if (view != null) {
            view.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup = this$0.viewTopControls;
        if (viewGroup != null) {
            viewGroup.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup2 = this$0.minimalControls;
        if (viewGroup2 != null) {
            viewGroup2.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup3 = this$0.viewTitle;
        if (viewGroup3 != null) {
            viewGroup3.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup4 = this$0.viewBottomController;
        if (viewGroup4 == null) {
            return;
        }
        viewGroup4.setAlpha(fFloatValue);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$9(MyPlayerControlViewLayoutManager this$0, ValueAnimator animation) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(animation, "animation");
        Object animatedValue = animation.getAnimatedValue();
        Intrinsics.checkNotNull(animatedValue, "null cannot be cast to non-null type kotlin.Float");
        float fFloatValue = ((Float) animatedValue).floatValue();
        View view = this$0.controlsBackground;
        if (view != null) {
            view.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup = this$0.viewTopControls;
        if (viewGroup != null) {
            viewGroup.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup2 = this$0.minimalControls;
        if (viewGroup2 != null) {
            viewGroup2.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup3 = this$0.viewTitle;
        if (viewGroup3 != null && !this$0.playerControlView.isChapterNodeCardActive()) {
            viewGroup3.setAlpha(fFloatValue);
        }
        ViewGroup viewGroup4 = this$0.viewBottomController;
        if (viewGroup4 == null) {
            return;
        }
        viewGroup4.setAlpha(fFloatValue);
    }

    private final void animateOverflow(float f7) {
        ViewGroup viewGroup = this.extraControlsScrollView;
        if (viewGroup != null) {
            this.extraControlsScrollView.setTranslationX((int) ((1 - f7) * viewGroup.getWidth()));
        }
        ViewGroup viewGroup2 = this.timeView;
        if (viewGroup2 != null) {
            viewGroup2.setAlpha(1 - f7);
        }
        ViewGroup viewGroup3 = this.basicControls;
        if (viewGroup3 != null) {
            viewGroup3.setAlpha(1 - f7);
        }
    }

    private final void hideAllBars() {
        this.hideAllBarsAnimator.start();
    }

    private final void hideController() {
        setUxState(2);
    }

    private final void hideMainBar() {
        this.hideMainBarAnimator.start();
        postDelayedRunnable(this.hideProgressBarRunnable, ANIMATION_INTERVAL_MS);
    }

    private final void hideProgressBar() {
        this.hideProgressBarAnimator.start();
    }

    private final void onLayoutChange(View view, int i4, int i7, int i8, int i9, int i10, int i11, int i12, int i13) {
        boolean zUseMinimalMode = useMinimalMode();
        if (this.isMinimalMode != zUseMinimalMode) {
            this.isMinimalMode = zUseMinimalMode;
            view.post(new ControlViewLayoutRunnable(this, 1));
        }
        boolean z7 = i8 - i4 != i12 - i10;
        if (this.isMinimalMode || !z7) {
            return;
        }
        view.post(new ControlViewLayoutRunnable(this, 2));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void onLayoutChange$lambda$12(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.updateLayoutForSizeChange();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void onLayoutChange$lambda$13(MyPlayerControlViewLayoutManager this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.onLayoutWidthChanged();
    }

    private final void onLayoutWidthChanged() {
        int i4;
        if (this.basicControls == null || this.extraControls == null) {
            return;
        }
        int width = (this.playerControlView.getWidth() - this.playerControlView.getPaddingLeft()) - this.playerControlView.getPaddingRight();
        while (true) {
            if (this.extraControls.getChildCount() <= 1) {
                break;
            }
            int childCount = this.extraControls.getChildCount() - 2;
            View childAt = this.extraControls.getChildAt(childCount);
            this.extraControls.removeViewAt(childCount);
            this.basicControls.addView(childAt, 0);
        }
        View view = this.overflowShowButton;
        if (view != null) {
            view.setVisibility(8);
        }
        int widthWithMargins = Companion.getWidthWithMargins(this.timeView);
        int childCount2 = this.basicControls.getChildCount() - 1;
        for (int i7 = 0; i7 < childCount2; i7++) {
            widthWithMargins += Companion.getWidthWithMargins(this.basicControls.getChildAt(i7));
        }
        if (widthWithMargins <= width) {
            ViewGroup viewGroup = this.extraControlsScrollView;
            if (viewGroup == null || viewGroup.getVisibility() != 0 || this.overflowHideAnimator.isStarted()) {
                return;
            }
            this.overflowShowAnimator.cancel();
            this.overflowHideAnimator.start();
            return;
        }
        View view2 = this.overflowShowButton;
        if (view2 != null) {
            view2.setVisibility(0);
            widthWithMargins += Companion.getWidthWithMargins(this.overflowShowButton);
        }
        ArrayList arrayList = new ArrayList();
        for (int i8 = 0; i8 < childCount2; i8++) {
            View childAt2 = this.basicControls.getChildAt(i8);
            widthWithMargins -= Companion.getWidthWithMargins(childAt2);
            arrayList.add(childAt2);
            if (widthWithMargins <= width) {
                break;
            }
        }
        if (arrayList.isEmpty()) {
            return;
        }
        this.basicControls.removeViews(0, arrayList.size());
        int size = arrayList.size();
        for (i4 = 0; i4 < size; i4++) {
            this.extraControls.addView((View) arrayList.get(i4), this.extraControls.getChildCount() - 1);
        }
    }

    private final void onOverflowButtonClick(View view) {
        resetHideCallbacks();
        if (view.getId() == com.xx.blbl.R.id.exo_overflow_show) {
            this.overflowShowAnimator.start();
        } else if (view.getId() == com.xx.blbl.R.id.exo_overflow_hide) {
            this.overflowHideAnimator.start();
        }
    }

    private final void postDelayedRunnable(Runnable runnable, long j7) {
        if (j7 >= 0) {
            this.playerControlView.postDelayed(runnable, j7);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void setUxState(int i4) {
        int i7 = this.uxState;
        this.uxState = i4;
        if (i4 == 2) {
            this.playerControlView.setVisibility(8);
        } else if (i7 == 2) {
            this.playerControlView.setVisibility(0);
        }
        if (i7 != i4) {
            this.playerControlView.notifyOnVisibilityChange();
        }
    }

    private final boolean shouldHideInMinimalMode(View view) {
        int id = view.getId();
        return id == com.xx.blbl.R.id.exo_bottom_bar || id == com.xx.blbl.R.id.exo_prev || id == com.xx.blbl.R.id.exo_next || id == com.xx.blbl.R.id.exo_rew || id == com.xx.blbl.R.id.exo_rew_with_amount || id == com.xx.blbl.R.id.exo_ffwd || id == com.xx.blbl.R.id.exo_ffwd_with_amount;
    }

    private final void showAllBars() {
        if (!this.isAnimationEnabled) {
            setUxState(0);
            resetHideCallbacks();
            return;
        }
        int i4 = this.uxState;
        if (i4 == 1) {
            this.showMainBarAnimator.start();
        } else if (i4 == 2) {
            this.showAllBarsAnimator.start();
        } else if (i4 == 3) {
            this.needToShowBars = true;
        } else if (i4 == 4) {
            return;
        }
        resetHideCallbacks();
    }

    private final void updateLayoutForSizeChange() {
        ViewGroup viewGroup = this.minimalControls;
        if (viewGroup != null) {
            viewGroup.setVisibility(this.isMinimalMode ? 0 : 4);
        }
        if (this.timeBar != null) {
            int dimensionPixelSize = this.playerControlView.getResources().getDimensionPixelSize(com.xx.blbl.R.dimen.exo_styled_progress_margin_bottom);
            ViewGroup.LayoutParams layoutParams = this.timeBar.getLayoutParams();
            Intrinsics.checkNotNull(layoutParams, "null cannot be cast to non-null type android.view.ViewGroup.MarginLayoutParams");
            ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
            if (this.isMinimalMode) {
                dimensionPixelSize = 0;
            }
            marginLayoutParams.bottomMargin = dimensionPixelSize;
            this.timeBar.setLayoutParams(marginLayoutParams);
            View view = this.timeBar;
            if (view instanceof DefaultTimeBar) {
                DefaultTimeBar defaultTimeBar = (DefaultTimeBar) view;
                if (this.isMinimalMode) {
                    defaultTimeBar.hideScrubber(true);
                } else {
                    int i4 = this.uxState;
                    if (i4 == 1) {
                        defaultTimeBar.hideScrubber(false);
                    } else if (i4 != 3) {
                        defaultTimeBar.showScrubber();
                    }
                }
            }
        }
        for (View view2 : this.shownButtons) {
            view2.setVisibility((this.isMinimalMode && shouldHideInMinimalMode(view2)) ? 4 : 0);
        }
    }

    private final boolean useMinimalMode() {
        int paddingRight;
        int paddingBottom;
        int width = (this.playerControlView.getWidth() - this.playerControlView.getPaddingLeft()) - this.playerControlView.getPaddingRight();
        int height = (this.playerControlView.getHeight() - this.playerControlView.getPaddingBottom()) - this.playerControlView.getPaddingTop();
        Companion companion = Companion;
        int widthWithMargins = companion.getWidthWithMargins(this.viewTopControls);
        ViewGroup viewGroup = this.viewTopControls;
        if (viewGroup != null) {
            paddingRight = this.viewTopControls.getPaddingRight() + viewGroup.getPaddingLeft();
        } else {
            paddingRight = 0;
        }
        int i4 = widthWithMargins - paddingRight;
        int heightWithMargins = companion.getHeightWithMargins(this.viewTopControls);
        ViewGroup viewGroup2 = this.viewTopControls;
        if (viewGroup2 != null) {
            paddingBottom = this.viewTopControls.getPaddingBottom() + viewGroup2.getPaddingTop();
        } else {
            paddingBottom = 0;
        }
        return width <= Math.max(i4, companion.getWidthWithMargins(this.overflowShowButton) + companion.getWidthWithMargins(this.timeView)) || height <= (companion.getHeightWithMargins(this.bottomBar) * 2) + (heightWithMargins - paddingBottom);
    }

    public final boolean getShowButton(View view) {
        return view != null && this.shownButtons.contains(view);
    }

    public final void hide() {
        int i4 = this.uxState;
        if (i4 == 3 || i4 == 2) {
            return;
        }
        removeHideCallbacks();
        if (!this.isAnimationEnabled) {
            hideController();
        } else if (this.uxState == 1) {
            hideProgressBar();
        } else {
            hideAllBars();
        }
    }

    public final void hideImmediately() {
        int i4 = this.uxState;
        if (i4 == 3 || i4 == 2) {
            return;
        }
        removeHideCallbacks();
        hideController();
    }

    public final void hideInfoOnlyLeftTimeBar() {
        ViewGroup viewGroup;
        ViewGroup viewGroup2 = this.viewTitle;
        if (viewGroup2 == null || viewGroup2.getVisibility() != 0 || (viewGroup = this.viewBottomController) == null || viewGroup.getVisibility() != 0) {
            return;
        }
        this.viewTitle.animate().alpha(0.0f).setDuration(300L).setListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.hideInfoOnlyLeftTimeBar.1
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.viewTitle.setVisibility(4);
            }
        });
        this.viewBottomController.animate().alpha(0.0f).setDuration(300L).setListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.hideInfoOnlyLeftTimeBar.2
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.viewBottomController.setVisibility(4);
            }
        });
    }

    public final boolean isAnimationEnabled() {
        return this.isAnimationEnabled;
    }

    public final boolean isFullyVisible() {
        return this.uxState == 0 && this.playerControlView.isVisible();
    }

    public final boolean isHiding() {
        return this.uxState == 1 || this.uxState == 3;
    }

    public final void onAttachedToWindow() {
        this.playerControlView.addOnLayoutChangeListener(this.onLayoutChangeListener);
    }

    public final void onDetachedFromWindow() {
        this.playerControlView.removeOnLayoutChangeListener(this.onLayoutChangeListener);
    }

    public final void onLayout(boolean z7, int i4, int i7, int i8, int i9) {
        View view = this.controlsBackground;
        if (view != null) {
            view.layout(0, 0, i8 - i4, i9 - i7);
        }
    }

    public final void removeHideCallbacks() {
        this.playerControlView.removeCallbacks(this.hideControllerRunnable);
        this.playerControlView.removeCallbacks(this.hideAllBarsRunnable);
        this.playerControlView.removeCallbacks(this.hideMainBarRunnable);
        this.playerControlView.removeCallbacks(this.hideProgressBarRunnable);
    }

    public final void resetHideCallbacks() {
        if (this.uxState == 3) {
            return;
        }
        removeHideCallbacks();
        int showTimeoutMs = this.playerControlView.getShowTimeoutMs();
        if (showTimeoutMs > 0) {
            if (!this.isAnimationEnabled) {
                postDelayedRunnable(this.hideControllerRunnable, showTimeoutMs);
            } else if (this.uxState == 1) {
                postDelayedRunnable(this.hideProgressBarRunnable, ANIMATION_INTERVAL_MS);
            } else {
                postDelayedRunnable(this.hideMainBarRunnable, showTimeoutMs);
            }
        }
    }

    public final void setAnimationEnabled(boolean z7) {
        this.isAnimationEnabled = z7;
    }

    public final void setShowButton(View view, boolean z7) {
        if (view == null) {
            return;
        }
        if (!z7) {
            view.setVisibility(8);
            this.shownButtons.remove(view);
            return;
        }
        if (this.isMinimalMode && shouldHideInMinimalMode(view)) {
            view.setVisibility(4);
        } else {
            view.setVisibility(0);
        }
        this.shownButtons.add(view);
    }

    public final void show() {
        if (!this.playerControlView.isVisible()) {
            this.playerControlView.setVisibility(0);
            this.playerControlView.updateAll();
            this.playerControlView.requestPlayPauseFocus();
        }
        showAllBars();
    }

    public final void showInfoAfterEndFF() {
        ViewGroup viewGroup;
        ViewGroup viewGroup2;
        ViewGroup viewGroup3 = this.viewTitle;
        if ((viewGroup3 == null || viewGroup3.getVisibility() != 4) && ((viewGroup = this.viewTitle) == null || viewGroup.getVisibility() != 8)) {
            return;
        }
        ViewGroup viewGroup4 = this.viewBottomController;
        if ((viewGroup4 == null || viewGroup4.getVisibility() != 4) && ((viewGroup2 = this.viewBottomController) == null || viewGroup2.getVisibility() != 8)) {
            return;
        }
        if (!this.playerControlView.isChapterNodeCardActive()) {
            this.viewTitle.animate().alpha(1.0f).setDuration(300L).setListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.showInfoAfterEndFF.1
                @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
                public void onAnimationEnd(Animator animation) {
                    Intrinsics.checkNotNullParameter(animation, "animation");
                    if (!MyPlayerControlViewLayoutManager.this.playerControlView.isChapterNodeCardActive()) {
                        MyPlayerControlViewLayoutManager.this.viewTitle.setVisibility(0);
                    }
                }
            });
        }
        this.viewBottomController.animate().alpha(1.0f).setDuration(300L).setListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlViewLayoutManager.showInfoAfterEndFF.2
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                MyPlayerControlViewLayoutManager.this.viewBottomController.setVisibility(0);
            }
        });
    }
}
