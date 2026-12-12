package com.xx.blbl.ui.view.exoplayer;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.opengl.GLSurfaceView;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.media3.common.C;
import androidx.media3.common.ErrorMessageProvider;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.text.CueGroup;
import androidx.media3.common.util.Assertions;
import androidx.media3.ui.AspectRatioFrameLayout;
import com.kuaishou.akdanmaku.DanmakuConfig;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.kuaishou.akdanmaku.data.DataSource;
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuDataFilter;
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuFilter;
import com.kuaishou.akdanmaku.ecs.component.filter.TypeFilter;
import com.kuaishou.akdanmaku.render.DanmakuRenderer;
import com.kuaishou.akdanmaku.render.SimpleRenderer;
import com.kuaishou.akdanmaku.render.TypedDanmakuRenderer;
import com.kuaishou.akdanmaku.ui.DanmakuPlayer;
import com.kuaishou.akdanmaku.ui.DanmakuView;
import com.xx.blbl.danmaku.DanmakuDensityBudget;
import com.xx.blbl.danmaku.DanmakuDensityFilter;
import com.xx.blbl.danmaku.DanmakuDisplayOptions;
import com.xx.blbl.danmaku.DanmakuDisplayOptionsDialog;
import com.xx.blbl.danmaku.DanmakuFilterPolicy;
import com.xx.blbl.danmaku.DanmakuSettings;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.view.youtubeTapView.youtube.YouTubeOverlay;
import com.xx.blbl.ui.view.youtubeTapView.youtube.views.SecondsView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kotlin.Pair;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
@SuppressLint({"UnsafeOptInUsageError"})
public class MyPlayerView extends FrameLayout {
    public static final Companion Companion = new Companion(null);
    public static final int SHOW_BUFFERING_ALWAYS = 2;
    public static final int SHOW_BUFFERING_NEVER = 0;
    public static final int SHOW_BUFFERING_WHEN_PLAYING = 1;
    private static final int SURFACE_TYPE_NONE = 0;
    private static final int SURFACE_TYPE_SPHERICAL_GL_SURFACE_VIEW = 3;
    private static final int SURFACE_TYPE_SURFACE_VIEW = 1;
    private static final int SURFACE_TYPE_TEXTURE_VIEW = 2;
    private static final int SURFACE_TYPE_VIDEO_DECODER_GL_SURFACE_VIEW = 4;
    private View bufferingView;
    private final ComponentListener componentListener;
    private AspectRatioFrameLayout contentFrame;
    private MyPlayerControlView controller;
    private boolean controllerAutoShow;
    private boolean controllerHideOnTouch;
    private int controllerShowTimeoutMs;
    private ControllerVisibilityListener controllerVisibilityListener;
    private CharSequence customErrorMessage;
    private Map<Integer, ? extends DanmakuFilter> dataFilterMap;
    private DanmakuConfig dmConfig;
    private DanmakuPlayer dmPlayer;
    private final DanmakuDensityFilter dmDensityFilter = new DanmakuDensityFilter(this::dmDensityCapacity);
    private final com.xx.blbl.danmaku.DanmakuContentFilter dmContentFilter = new com.xx.blbl.danmaku.DanmakuContentFilter();
    private volatile DanmakuDisplayOptions dmDisplayOptions;
    private final TypeFilter dmTypeFilter = new TypeFilter();
    /** Laid-out danmaku area, refreshed on the UI thread for the filter thread. */
    private volatile int dmViewWidthPx;
    private volatile int dmViewHeightPx;
    private MaskedDanmakuContainer dmkMaskContainer;
    private Runnable onDanmakuOptionsChangedListener;
    /** Window fallback and density, cached so the filter thread never touches a View. */
    private volatile int dmWindowWidthPx;
    private volatile int dmWindowHeightPx;
    private volatile float dmDisplayDensity = 1f;
    /** Budget/window the engine was last told about; only touched on the UI thread. */
    private final DanmakuDensityBudget dmDensityBudget = new DanmakuDensityBudget();
    private DanmakuView dmkView;
    private long doubleTapDelay;
    private ErrorMessageProvider<? super PlaybackException> errorMessageProvider;
    private TextView errorMessageView;
    private GestureDetector gestureDetector;
    private final DoubleTapGestureListener gestureListener;
    private boolean isDoubleTapEnabled;
    private boolean keepContentOnPlayerReset;
    private boolean seamlessRebuildActive;
    private boolean seamlessSkipActive;
    private Runnable onSeamlessRebuildEndListener;
    private final Runnable seamlessRebuildTimeout = new Runnable() {
        @Override public void run() {
            if (seamlessRebuildActive) {
                setSeamlessRebuildActive(false);
            }
        }
    };
    private final Runnable seamlessSkipTimeout = new Runnable() {
        @Override public void run() {
            if (seamlessSkipActive) {
                setSeamlessSkipActive(false);
            }
        }
    };
    private MyPlayerControlView.VisibilityListener legacyControllerVisibilityListener;
    private Player player;
    private TypedDanmakuRenderer renderer;
    private MyPlayerSettingView settingView;
    private int showBuffering;
    private View shutterView;
    private final SimpleRenderer simpleRenderer;
    private final boolean surfaceViewIgnoresVideoAspectRatio;
    private YouTubeOverlay tapOverlayView;
    private final com.xx.blbl.playback.TempSpeedController tempSpeedController = new com.xx.blbl.playback.TempSpeedController();
    private final Handler holdKeyHandler = new Handler(Looper.getMainLooper());
    private TextView tempSpeedPill;
    private TextView skipPromptPill;
    private TextView autoSkipBadge;
    private final Runnable autoSkipBadgeHide = new Runnable() {
        @Override public void run() {
            fadeOutAutoSkipBadge();
        }
    };
    private Runnable skipPromptAccept;
    private Runnable skipPromptDismiss;
    private boolean liveMode;
    private boolean centerHoldPending;
    private boolean suppressCenterHoldUntilUp;
    private KeyEvent pendingCenterDownEvent;
    private final Runnable centerHoldTrigger = new Runnable() {
        @Override public void run() {
            if (centerHoldPending) {
                engageTempSpeed();
            }
        }
    };
    private int textureViewRotation;
    private boolean useController;
    private View videoSurfaceView;
    /**
     * TextureView owned by the PICO follow stage, or null.  While set, video
     * output goes there instead of {@link #videoSurfaceView}; every other
     * flavour leaves it null and keeps the original local binding.
     */
    private TextureView externalTextureView;
    private boolean localOutputBound = false;

    public static final class Companion {
        private Companion() {
        }

        public /* synthetic */ Companion(kotlin.jvm.internal.DefaultConstructorMarker dVar) {
            this();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public final void applyTextureViewRotation(TextureView textureView, int i4) {
            Matrix matrix = new Matrix();
            float width = textureView.getWidth();
            float height = textureView.getHeight();
            if (width != 0.0f && height != 0.0f && i4 != 0) {
                float f7 = 2;
                float f8 = width / f7;
                float f9 = height / f7;
                matrix.postRotate(i4, f8, f9);
                RectF rectF = new RectF(0.0f, 0.0f, width, height);
                RectF rectF2 = new RectF();
                matrix.mapRect(rectF2, rectF);
                matrix.postScale(width / rectF2.width(), height / rectF2.height(), f8, f9);
            }
            textureView.setTransform(matrix);
        }

        /* JADX INFO: Access modifiers changed from: private */
        public final void setResizeModeRaw(AspectRatioFrameLayout aspectRatioFrameLayout, int i4) {
            aspectRatioFrameLayout.setResizeMode(i4);
        }
    }

    public final class ComponentListener implements Player.Listener, View.OnLayoutChangeListener, View.OnClickListener, MyPlayerControlView.VisibilityListener {
        private Object lastPeriodUidWithTracks;
        private final Timeline.Period period = new Timeline.Period();

        public ComponentListener() {
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View view) {
            Intrinsics.checkNotNullParameter(view, "view");
        }

        @Override // androidx.media3.common.Player.Listener
        public void onCues(CueGroup cueGroup) {
            Intrinsics.checkNotNullParameter(cueGroup, "cueGroup");
        }

        @Override // androidx.media3.common.Player.Listener
        public void onEvents(Player player, Player.Events events) {
            Intrinsics.checkNotNullParameter(player, "player");
            Intrinsics.checkNotNullParameter(events, "events");
            if (events.contains(Player.EVENT_PLAYBACK_PARAMETERS_CHANGED)) {
                MyPlayerView.this.updatePlaybackSpeedList();
            }
        }

        @Override // android.view.View.OnLayoutChangeListener
        public void onLayoutChange(View view, int i4, int i7, int i8, int i9, int i10, int i11, int i12, int i13) {
            Intrinsics.checkNotNullParameter(view, "view");
            MyPlayerView.Companion.applyTextureViewRotation((TextureView) view, MyPlayerView.this.textureViewRotation);
        }

        @Override // androidx.media3.common.Player.Listener
        public void onPlayWhenReadyChanged(boolean z7, int i4) {
            MyPlayerView.this.updateBuffering();
            MyPlayerView.this.updateControllerVisibility();
        }

        @Override // androidx.media3.common.Player.Listener
        public void onPlaybackStateChanged(int i4) {
            MyPlayerView.this.updateBuffering();
            MyPlayerView.this.updateErrorMessage();
            MyPlayerView.this.updateControllerVisibility();
        }

        @Override // androidx.media3.common.Player.Listener
        public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int i4) {
            Intrinsics.checkNotNullParameter(oldPosition, "oldPosition");
            Intrinsics.checkNotNullParameter(newPosition, "newPosition");
        }

        @Override // androidx.media3.common.Player.Listener
        public void onRenderedFirstFrame() {
            if (MyPlayerView.this.seamlessRebuildActive) {
                MyPlayerView.this.setSeamlessRebuildActive(false);
            }
            if (MyPlayerView.this.seamlessSkipActive) {
                MyPlayerView.this.setSeamlessSkipActive(false);
            }
            View view = MyPlayerView.this.shutterView;
            if (view == null) {
                return;
            }
            view.setVisibility(4);
        }

        @Override // androidx.media3.common.Player.Listener
        public void onTracksChanged(Tracks tracks) {
            Intrinsics.checkNotNullParameter(tracks, "tracks");
            Player player = MyPlayerView.this.player;
            Intrinsics.checkNotNull(player);
            Timeline timeline = player.isCommandAvailable(Player.COMMAND_GET_TIMELINE) ? player.getCurrentTimeline() : Timeline.EMPTY;
            if (timeline.isEmpty()) {
                this.lastPeriodUidWithTracks = null;
            } else if (player.isCommandAvailable(Player.COMMAND_GET_TRACKS) && !player.getCurrentTracks().isEmpty()) {
                this.lastPeriodUidWithTracks = timeline.getPeriod(player.getCurrentPeriodIndex(), this.period, true).uid;
            } else {
                Object obj = this.lastPeriodUidWithTracks;
                if (obj != null) {
                    int iB = timeline.getIndexOfPeriod(obj);
                    if (iB != C.INDEX_UNSET && player.getCurrentMediaItemIndex() == timeline.getPeriod(iB, this.period, false).windowIndex) {
                        return;
                    }
                    this.lastPeriodUidWithTracks = null;
                }
            }
            MyPlayerView.this.updateForCurrentTrackSelections(false);
        }

        @Override // androidx.media3.common.Player.Listener
        public void onVideoSizeChanged(VideoSize videoSize) {
            Intrinsics.checkNotNullParameter(videoSize, "videoSize");
            MyPlayerView.this.updateAspectRatio();
        }

        @Override // com.xx.blbl.ui.view.exoplayer.MyPlayerControlView.VisibilityListener
        public void onVisibilityChange(int i4) {
            MyPlayerView.this.updateContentDescription();
            ControllerVisibilityListener controllerVisibilityListener = MyPlayerView.this.controllerVisibilityListener;
            if (controllerVisibilityListener != null) {
                controllerVisibilityListener.onVisibilityChanged(i4);
            }
        }
    }

    public interface ControllerVisibilityListener {
        void onVisibilityChanged(int i4);
    }

    public static final class DoubleTapGestureListener extends GestureDetector.SimpleOnGestureListener {
        public static final Companion Companion = new Companion(null);
        private static final String TAG = ".DTGListener";
        private YouTubeOverlay controls;
        private long doubleTapDelay;
        private boolean isDoubleTapping;
        private final Handler mHandler;
        private final Runnable mRunnable;
        private final View rootView;

        public static final class Companion {
            private Companion() {
            }

            public /* synthetic */ Companion(kotlin.jvm.internal.DefaultConstructorMarker dVar) {
                this();
            }
        }

        public DoubleTapGestureListener(View rootView) {
            Intrinsics.checkNotNullParameter(rootView, "rootView");
            this.rootView = rootView;
            this.mHandler = new Handler(Looper.getMainLooper());
            this.mRunnable = () -> mRunnable$lambda$0(this);
            this.doubleTapDelay = 700L;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public static final void mRunnable$lambda$0(DoubleTapGestureListener this$0) {
            Intrinsics.checkNotNullParameter(this$0, "this$0");
            this$0.isDoubleTapping = false;
        }

        public final void cancelInDoubleTapMode() {
            this.mHandler.removeCallbacks(this.mRunnable);
            this.isDoubleTapping = false;
        }

        public final void firstDoubleTap(float f7, float f8) {
            YouTubeOverlay youTubeOverlay;
            Player g3;
            MyPlayerView myPlayerView;
            com.xx.blbl.ui.view.youtubeTapView.youtube.YouTubeOverlayPerformListener anonymousClass4;
            if (this.isDoubleTapping) {
                return;
            }
            this.isDoubleTapping = true;
            keepInDoubleTapMode();
            if ((youTubeOverlay = this.controls) == null || (g3 = youTubeOverlay.player) == null || (myPlayerView = youTubeOverlay.playerView) == null || (anonymousClass4 = youTubeOverlay.performListener) == null) {
                return;
            }
            Intrinsics.checkNotNull(myPlayerView);
            anonymousClass4.shouldForward(g3, myPlayerView, f7);
        }

        public final YouTubeOverlay getControls() {
            return this.controls;
        }

        public final long getDoubleTapDelay() {
            return this.doubleTapDelay;
        }

        public final boolean handleKeyDown(KeyEvent event) {
            Intrinsics.checkNotNullParameter(event, "event");
            if (event.getAction() != 0) {
                return false;
            }
            if (event.getKeyCode() == 22) {
                secondDoubleTap((this.rootView.getWidth() / 4.0f) * 3, this.rootView.getHeight() / 2.0f);
                return true;
            }
            if (event.getKeyCode() != 21) {
                return false;
            }
            secondDoubleTap(this.rootView.getWidth() / 4.0f, this.rootView.getHeight() / 2.0f);
            return true;
        }

        public final boolean isDoubleTapping() {
            return this.isDoubleTapping;
        }

        public final void keepInDoubleTapMode() {
            this.isDoubleTapping = true;
            this.mHandler.removeCallbacks(this.mRunnable);
            this.mHandler.postDelayed(this.mRunnable, this.doubleTapDelay);
        }

        @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnDoubleTapListener
        public boolean onDoubleTap(MotionEvent e) {
            Intrinsics.checkNotNullParameter(e, "e");
            firstDoubleTap(e.getX(), e.getY());
            return true;
        }

        @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnDoubleTapListener
        public boolean onDoubleTapEvent(MotionEvent e) {
            Intrinsics.checkNotNullParameter(e, "e");
            if (e.getActionMasked() != 1 || !this.isDoubleTapping) {
                return super.onDoubleTapEvent(e);
            }
            secondDoubleTap(e.getX(), e.getY());
            return true;
        }

        @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnGestureListener
        public boolean onDown(MotionEvent e) {
            Intrinsics.checkNotNullParameter(e, "e");
            if (!this.isDoubleTapping) {
                return super.onDown(e);
            }
            if (this.controls == null) {
                return true;
            }
            e.getX();
            e.getY();
            return true;
        }

        @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnDoubleTapListener
        public boolean onSingleTapConfirmed(MotionEvent e) {
            Intrinsics.checkNotNullParameter(e, "e");
            if (this.isDoubleTapping) {
                return true;
            }
            return this.rootView.performClick();
        }

        @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnGestureListener
        public boolean onSingleTapUp(MotionEvent e) {
            Intrinsics.checkNotNullParameter(e, "e");
            if (!this.isDoubleTapping) {
                return super.onSingleTapUp(e);
            }
            singleTapUp(e.getX(), e.getY());
            return true;
        }

        public final void secondDoubleTap(float f7, float f8) {
            YouTubeOverlay youTubeOverlay = this.controls;
            if (youTubeOverlay != null) {
                youTubeOverlay.onDoubleTapProgressUp(f7, f8);
            }
        }

        public final void setControls(YouTubeOverlay youTubeOverlay) {
            this.controls = youTubeOverlay;
        }

        public final void setDoubleTapDelay(long j7) {
            this.doubleTapDelay = j7;
        }

        public final void setDoubleTapping(boolean z7) {
            this.isDoubleTapping = z7;
        }

        public final void singleTapUp(float f7, float f8) {
            YouTubeOverlay youTubeOverlay = this.controls;
            if (youTubeOverlay != null) {
                youTubeOverlay.onDoubleTapProgressUp(f7, f8);
            }
        }
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public MyPlayerView(Context context) {
        this(context, null, 0, 6, null);
        Intrinsics.checkNotNullParameter(context, "context");
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public MyPlayerView(Context context, AttributeSet attributeSet) {
        this(context, attributeSet, 0, 4, null);
        Intrinsics.checkNotNullParameter(context, "context");
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    /* JADX WARN: Type inference failed for: r9v8, types: [com.xx.blbl.ui.view.exoplayer.MyPlayerView$4] */
    public MyPlayerView(Context context, AttributeSet attributeSet, int i4) {
        super(context, attributeSet, i4);
        Intrinsics.checkNotNullParameter(context, "context");
        this.dmConfig = new DanmakuConfig();
        this.dataFilterMap = Collections.emptyMap();
        this.dmDisplayOptions = DanmakuDisplayOptions.load(context);
        DisplayMetrics dmMetrics = context.getResources().getDisplayMetrics();
        this.dmViewWidthPx = dmMetrics.widthPixels;
        this.dmViewHeightPx = dmMetrics.heightPixels;
        this.dmWindowWidthPx = dmMetrics.widthPixels;
        this.dmWindowHeightPx = dmMetrics.heightPixels;
        this.dmDisplayDensity = dmMetrics.density > 0 ? dmMetrics.density : 1f;
        rememberDmDensityBudget(this.dmConfig);
        this.simpleRenderer = new SimpleRenderer();
        View rootView = getRootView();
        Intrinsics.checkNotNullExpressionValue(rootView, "getRootView(...)");
        DoubleTapGestureListener doubleTapGestureListener = new DoubleTapGestureListener(rootView);
        this.gestureListener = doubleTapGestureListener;
        ComponentListener componentListener = new ComponentListener();
        this.componentListener = componentListener;
        LayoutInflater.from(context).inflate(com.xx.blbl.R.layout.my_exo_styled_player_view, this);
        setDescendantFocusability(262144);
        AspectRatioFrameLayout aspectRatioFrameLayout = (AspectRatioFrameLayout) findViewById(com.xx.blbl.R.id.exo_content_frame);
        this.contentFrame = aspectRatioFrameLayout;
        if (aspectRatioFrameLayout != null) {
            Companion.setResizeModeRaw(aspectRatioFrameLayout, 0);
        }
        this.shutterView = findViewById(com.xx.blbl.R.id.exo_shutter);
        if (this.contentFrame != null) {
            ViewGroup.LayoutParams layoutParams = new ViewGroup.LayoutParams(-1, -1);
            boolean useSurface = Presentation.preferSurfaceView(context)
                    || (com.xx.blbl.playback.media3.PlaybackRuntimeConfig.useSurfaceViewOnTv()
                        && !Presentation.requiresTextureView(context));
            View surfaceView = useSurface ? new SurfaceView(context) : new TextureView(context);
            this.videoSurfaceView = surfaceView;
            surfaceView.setLayoutParams(layoutParams);
            View view = this.videoSurfaceView;
            if (view != null) {
                view.setOnClickListener(componentListener);
            }
            View view2 = this.videoSurfaceView;
            if (view2 != null) {
                view2.setClickable(false);
            }
            AspectRatioFrameLayout aspectRatioFrameLayout2 = this.contentFrame;
            if (aspectRatioFrameLayout2 != null) {
                aspectRatioFrameLayout2.addView(this.videoSurfaceView, 0);
            }
        } else {
            this.videoSurfaceView = null;
        }
        this.surfaceViewIgnoresVideoAspectRatio = false;
        View viewFindViewById = findViewById(com.xx.blbl.R.id.exo_buffering);
        this.bufferingView = viewFindViewById;
        if (viewFindViewById != null) {
            viewFindViewById.setVisibility(8);
        }
        this.showBuffering = 1;
        TextView textView = (TextView) findViewById(com.xx.blbl.R.id.exo_error_message);
        this.errorMessageView = textView;
        if (textView != null) {
            textView.setVisibility(8);
        }
        View viewFindViewById2 = findViewById(com.xx.blbl.R.id.exo_controller_placeholder);
        if (viewFindViewById2 != null) {
            MyPlayerControlView myPlayerControlView = new MyPlayerControlView(context, null, 0, attributeSet);
            this.controller = myPlayerControlView;
            myPlayerControlView.setId(androidx.media3.ui.R.id.exo_controller);
            MyPlayerControlView myPlayerControlView2 = this.controller;
            if (myPlayerControlView2 != null) {
                myPlayerControlView2.setLayoutParams(viewFindViewById2.getLayoutParams());
            }
            MyPlayerControlView myPlayerControlView3 = this.controller;
            if (myPlayerControlView3 != null) {
                myPlayerControlView3.setDescendantFocusability(262144);
            }
            ViewParent parent = viewFindViewById2.getParent();
            Intrinsics.checkNotNull(parent, "null cannot be cast to non-null type android.view.ViewGroup");
            ViewGroup viewGroup = (ViewGroup) parent;
            int iIndexOfChild = viewGroup.indexOfChild(viewFindViewById2);
            viewGroup.setDescendantFocusability(262144);
            viewGroup.removeView(viewFindViewById2);
            viewGroup.addView(this.controller, iIndexOfChild);
            MyPlayerControlView myPlayerControlView4 = this.controller;
            if (myPlayerControlView4 != null) {
                myPlayerControlView4.setOnMenuShowImpl(new OnMenuShowImpl() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerView.2
                    @Override // com.xx.blbl.ui.view.exoplayer.OnMenuShowImpl
                    public void onShowHide(boolean z7) {
                        MyPlayerView.this.showHideSettingView(z7);
                    }
                });
            }
        } else {
            this.controller = null;
        }
        MyPlayerControlView myPlayerControlView5 = this.controller;
        this.controllerShowTimeoutMs = myPlayerControlView5 != null ? MyPlayerControlView.DEFAULT_SHOW_TIMEOUT_MS : 0;
        this.controllerHideOnTouch = true;
        this.controllerAutoShow = false;
        this.useController = myPlayerControlView5 != null;
        if (myPlayerControlView5 != null) {
            myPlayerControlView5.hideImmediately();
            myPlayerControlView5.addVisibilityListener(componentListener);
        }
        setClickable(true);
        updateContentDescription();
        this.dmkMaskContainer = (MaskedDanmakuContainer) findViewById(com.xx.blbl.R.id.dmk_mask_container);
        this.dmkView = (DanmakuView) findViewById(com.xx.blbl.R.id.dmk_view);
        if (this.dmkView != null) {
            // Keep the density budget in step with the real danmaku area.  Only
            // the ints are published; the filter thread never touches the view.
            this.dmkView.addOnLayoutChangeListener((v, left, top, right, bottom,
                    oldLeft, oldTop, oldRight, oldBottom) -> {
                MyPlayerView.this.dmViewWidthPx = Math.max(0, right - left);
                MyPlayerView.this.dmViewHeightPx = Math.max(0, bottom - top);
                MyPlayerView.this.refreshDmDensityBudget();
            });
        }
        this.gestureDetector = new GestureDetector(context, doubleTapGestureListener);
        YouTubeOverlay youTubeOverlay = (YouTubeOverlay) findViewById(com.xx.blbl.R.id.view_youtube_overlay);
        this.tapOverlayView = youTubeOverlay;
        if (youTubeOverlay != null) {
            youTubeOverlay.performListener = new com.xx.blbl.ui.view.youtubeTapView.youtube.YouTubeOverlayPerformListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerView.4
                @Override // com.xx.blbl.ui.view.youtubeTapView.youtube.b
                public void onAnimationEnd() {
                    MyPlayerView.this.setUseController(true);
                    YouTubeOverlay youTubeOverlay2 = MyPlayerView.this.tapOverlayView;
                    if (youTubeOverlay2 == null) {
                        return;
                    }
                    youTubeOverlay2.setVisibility(8);
                }

                @Override // com.xx.blbl.ui.view.youtubeTapView.youtube.b
                public void onAnimationStart() {
                    MyPlayerView.this.setUseController(false);
                    YouTubeOverlay youTubeOverlay2 = MyPlayerView.this.tapOverlayView;
                    if (youTubeOverlay2 == null) {
                        return;
                    }
                    youTubeOverlay2.setVisibility(0);
                }

                @Override // com.xx.blbl.ui.view.youtubeTapView.youtube.b
                public Boolean shouldForward(Player player, MyPlayerView playerView, float f7) {
                    Intrinsics.checkNotNullParameter(player, "player");
                    Intrinsics.checkNotNullParameter(playerView, "playerView");
                    // The shipped bytecode compares getPlaybackState() against 7, 0 and 1; only 1
                    // (Player.STATE_IDLE) is reachable, the other two values are kept as-is.
                    int playbackState = player.getPlaybackState();
                    if (playbackState == 7 || playbackState == 0 || playbackState == Player.STATE_IDLE) {
                        playerView.cancelInDoubleTapMode();
                        return null;
                    }
                    if (player.getCurrentPosition() > 500 && f7 < ((double) playerView.getWidth()) * 0.35d) {
                        return Boolean.FALSE;
                    }
                    if (player.getCurrentPosition() >= player.getDuration() || f7 <= ((double) playerView.getWidth()) * 0.65d) {
                        return null;
                    }
                    return Boolean.TRUE;
                }
            };
        }
        doubleTapGestureListener.setControls(this.tapOverlayView);
        this.settingView = (MyPlayerSettingView) findViewById(com.xx.blbl.R.id.setting_view);
        initOverlayPills(context);
        MyPlayerControlView myPlayerControlView6 = this.controller;
        if (myPlayerControlView6 != null) {
            myPlayerControlView6.setOnDmEnableChangeImpl(new OnDmEnableChangeImpl() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerView.5
                @Override // com.xx.blbl.ui.view.exoplayer.OnDmEnableChangeImpl
                public void onEnable() {
                    MyPlayerSettingView myPlayerSettingView = MyPlayerView.this.settingView;
                    if (myPlayerSettingView != null) {
                        myPlayerSettingView.dmEnableClick();
                    }
                }
            });
        }
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView != null) {
            myPlayerSettingView.setOnPlayerSettingInnerChange(new OnPlayerSettingInnerChange() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerView.6
                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onAspectRatioChange(int i7) {
                    MyPlayerView.this.setResizeMode(i7);
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmAllowBottom(boolean z7) {
                    MyPlayerView.this.applyDmFilters();
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmAllowTop(boolean z7) {
                    MyPlayerView.this.applyDmFilters();
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmAlpha(float f7) {
                    MyPlayerView myPlayerView = MyPlayerView.this;
                    myPlayerView.dmConfig = DanmakuSettings.withAlpha(myPlayerView.dmConfig, f7);
                    DanmakuPlayer danmakuPlayer = MyPlayerView.this.dmPlayer;
                    if (danmakuPlayer != null) {
                        danmakuPlayer.updateConfig(MyPlayerView.this.dmConfig);
                    }
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmEnableChange(boolean z7) {
                    MyPlayerView myPlayerView = MyPlayerView.this;
                    myPlayerView.dmConfig = DanmakuSettings.withVisibility(myPlayerView.dmConfig, z7);
                    DanmakuPlayer danmakuPlayer = MyPlayerView.this.dmPlayer;
                    if (danmakuPlayer != null) {
                        danmakuPlayer.updateConfig(MyPlayerView.this.dmConfig);
                    }
                    MyPlayerControlView myPlayerControlView7 = MyPlayerView.this.controller;
                    if (myPlayerControlView7 != null) {
                        myPlayerControlView7.dmEnableButtonChange(z7);
                    }
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmScreenArea(int i7) {
                    float f7;
                    MyPlayerView myPlayerView = MyPlayerView.this;
                    DanmakuConfig danmakuConfig = myPlayerView.dmConfig;
                    if (i7 == -1) {
                        f7 = 0.125f;
                    } else if (i7 == 0) {
                        f7 = 0.16f;
                    } else if (i7 == 1) {
                        f7 = 0.25f;
                    } else if (i7 != 3) {
                        f7 = i7 != 7 ? 1.0f : 0.75f;
                    } else {
                        f7 = 0.5f;
                    }
                    myPlayerView.dmConfig = DanmakuSettings.withScreenPart(danmakuConfig, f7);
                    myPlayerView.refreshDmDensityBudget();
                    DanmakuPlayer danmakuPlayer = MyPlayerView.this.dmPlayer;
                    if (danmakuPlayer != null) {
                        danmakuPlayer.updateConfig(MyPlayerView.this.dmConfig);
                    }
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmSpeed(int i7) {
                    long j7;
                    switch (i7) {
                        case 1:
                            j7 = 7000;
                            break;
                        case 2:
                            j7 = 6000;
                            break;
                        case 3:
                            j7 = 5000;
                            break;
                        case 4:
                        default:
                            j7 = 3800;
                            break;
                        case 5:
                            j7 = 3200;
                            break;
                        case 6:
                            j7 = 2600;
                            break;
                        case 7:
                            j7 = 2200;
                            break;
                        case 8:
                            j7 = 1800;
                            break;
                        case 9:
                            j7 = 1200;
                            break;
                    }
                    MyPlayerView myPlayerView = MyPlayerView.this;
                    myPlayerView.dmConfig = DanmakuSettings.withDuration(myPlayerView.dmConfig, j7);
                    myPlayerView.refreshDmDensityBudget();
                    DanmakuPlayer danmakuPlayer = MyPlayerView.this.dmPlayer;
                    if (danmakuPlayer != null) {
                        danmakuPlayer.updateConfig(MyPlayerView.this.dmConfig);
                    }
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onDmTextSize(int i7) {
                    float f7;
                    MyPlayerView myPlayerView = MyPlayerView.this;
                    DanmakuConfig danmakuConfig = myPlayerView.dmConfig;
                    switch (i7) {
                        case 30:
                            f7 = 0.55f;
                            break;
                        case 31:
                            f7 = 0.6f;
                            break;
                        case 32:
                            f7 = 0.65f;
                            break;
                        case 33:
                            f7 = 0.7f;
                            break;
                        case 34:
                            f7 = 0.75f;
                            break;
                        case 35:
                            f7 = 0.8f;
                            break;
                        case 36:
                            f7 = 0.85f;
                            break;
                        case 37:
                            f7 = 0.9f;
                            break;
                        case 38:
                            f7 = 0.95f;
                            break;
                        case 39:
                            f7 = 1.0f;
                            break;
                        case 40:
                        default:
                            f7 = 1.14f;
                            break;
                        case 41:
                            f7 = 1.3f;
                            break;
                        case 42:
                            f7 = 1.4f;
                            break;
                        case 43:
                            f7 = 1.5f;
                            break;
                        case 44:
                            f7 = 1.6f;
                            break;
                        case 45:
                            f7 = 1.7f;
                            break;
                        case 46:
                            f7 = 1.8f;
                            break;
                        case 47:
                            f7 = 2.0f;
                            break;
                        case 48:
                            f7 = 2.1f;
                            break;
                        case 49:
                            f7 = 2.2f;
                            break;
                        case 50:
                            f7 = 2.3f;
                            break;
                        case 51:
                            f7 = 2.4f;
                            break;
                        case 52:
                            f7 = 2.5f;
                            break;
                        case 53:
                            f7 = 2.6f;
                            break;
                        case 54:
                            f7 = 2.7f;
                            break;
                        case 55:
                            f7 = 2.8f;
                            break;
                    }
                    myPlayerView.dmConfig = DanmakuSettings.withTextSize(danmakuConfig, f7);
                    myPlayerView.refreshDmDensityBudget();
                    DanmakuPlayer danmakuPlayer = MyPlayerView.this.dmPlayer;
                    if (danmakuPlayer != null) {
                        danmakuPlayer.updateConfig(MyPlayerView.this.dmConfig);
                    }
                }

                @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingInnerChange
                public void onPlaybackSpeedChange(float f7) {
                    Player player = MyPlayerView.this.player;
                    if (player == null) {
                        return;
                    }
                    player.setPlaybackParameters(new PlaybackParameters(f7, player.getPlaybackParameters().pitch));
                    DanmakuPlayer danmakuPlayer = MyPlayerView.this.dmPlayer;
                    if (danmakuPlayer != null) {
                        danmakuPlayer.updatePlaySpeed(f7);
                    }
                }
            });
        }
        this.isDoubleTapEnabled = true;
        this.doubleTapDelay = 700L;
    }

    public /* synthetic */ MyPlayerView(Context context, AttributeSet attributeSet, int i4, int i7, kotlin.jvm.internal.DefaultConstructorMarker dVar) {
        this(context, (i7 & 2) != 0 ? null : attributeSet, (i7 & 4) != 0 ? 0 : i4);
    }

    private final void closeShutter() {
        View view = this.shutterView;
        if (view == null) {
            return;
        }
        view.setVisibility(0);
    }

    @SuppressWarnings("unchecked")
    private final TypedDanmakuRenderer getRenderer() {
        TypedDanmakuRenderer typedDanmakuRenderer = this.renderer;
        if (typedDanmakuRenderer != null) {
            return typedDanmakuRenderer;
        }
        Drawable drawable = getResources().getDrawable(com.xx.blbl.R.drawable.icon_video_up, null);
        Intrinsics.checkNotNull(drawable);
        TypedDanmakuRenderer typedDanmakuRenderer2 = new TypedDanmakuRenderer(this.simpleRenderer, new Pair<Integer, DanmakuRenderer>(Integer.valueOf(2), new UpIconDanmakuRenderer(drawable)));
        this.renderer = typedDanmakuRenderer2;
        return typedDanmakuRenderer2;
    }

    @SuppressLint({"InlinedApi"})
    private final boolean isDpadKey(int i4) {
        return i4 == 19 || i4 == 270 || i4 == 22 || i4 == 271 || i4 == 20 || i4 == 269 || i4 == 21 || i4 == 268 || i4 == 23 || i4 == 66;
    }

    /* JADX WARN: Code duplicated, block: B:9:0x001e  */
    private final void maybeShowController(boolean z7) {
        boolean z8;
        if (useController()) {
            MyPlayerControlView myPlayerControlView = this.controller;
            Intrinsics.checkNotNull(myPlayerControlView);
            if (myPlayerControlView.isFullyVisible()) {
                MyPlayerControlView myPlayerControlView2 = this.controller;
                Intrinsics.checkNotNull(myPlayerControlView2);
                if (myPlayerControlView2.getShowTimeoutMs() <= 0) {
                    z8 = true;
                } else {
                    z8 = false;
                }
            } else {
                z8 = false;
            }
            boolean zShouldShowControllerIndefinitely = shouldShowControllerIndefinitely();
            if (z7 || z8 || zShouldShowControllerIndefinitely) {
                showController(zShouldShowControllerIndefinitely);
            }
        }
    }

    private final void onContentAspectRatioChanged(AspectRatioFrameLayout aspectRatioFrameLayout, float f7) {
        if (aspectRatioFrameLayout != null) {
            aspectRatioFrameLayout.setAspectRatio(f7);
        }
    }

    private final void setupDmConfig() {
        // A new player/source starts with a fresh visible window.
        this.dmContentFilter.reset();
        this.dmDensityFilter.reset();
        long j7;
        float f7;
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView != null) {
            List<DanmakuDataFilter> listY = installDmFilters();
            switch (myPlayerSettingView.getDmSpeedParam()) {
                case 1:
                    j7 = 7000;
                    break;
                case 2:
                    j7 = 6000;
                    break;
                case 3:
                    j7 = 5000;
                    break;
                case 4:
                default:
                    j7 = 3800;
                    break;
                case 5:
                    j7 = 3200;
                    break;
                case 6:
                    j7 = 2600;
                    break;
                case 7:
                    j7 = 2200;
                    break;
                case 8:
                    j7 = 1800;
                    break;
                case 9:
                    j7 = 1200;
                    break;
            }
            DanmakuConfig danmakuConfig = new DanmakuConfig();
            float f8 = 0.75f;
            switch (myPlayerSettingView.getDmTextScaleParam()) {
                case 30:
                    f7 = 0.55f;
                    break;
                case 31:
                    f7 = 0.6f;
                    break;
                case 32:
                    f7 = 0.65f;
                    break;
                case 33:
                    f7 = 0.7f;
                    break;
                case 34:
                    f7 = 0.75f;
                    break;
                case 35:
                    f7 = 0.8f;
                    break;
                case 36:
                    f7 = 0.85f;
                    break;
                case 37:
                    f7 = 0.9f;
                    break;
                case 38:
                    f7 = 0.95f;
                    break;
                case 39:
                    f7 = 1.0f;
                    break;
                case 40:
                default:
                    f7 = 1.14f;
                    break;
                case 41:
                    f7 = 1.3f;
                    break;
                case 42:
                    f7 = 1.4f;
                    break;
                case 43:
                    f7 = 1.5f;
                    break;
                case 44:
                    f7 = 1.6f;
                    break;
                case 45:
                    f7 = 1.7f;
                    break;
                case 46:
                    f7 = 1.8f;
                    break;
                case 47:
                    f7 = 2.0f;
                    break;
                case 48:
                    f7 = 2.1f;
                    break;
                case 49:
                    f7 = 2.2f;
                    break;
                case 50:
                    f7 = 2.3f;
                    break;
                case 51:
                    f7 = 2.4f;
                    break;
                case 52:
                    f7 = 2.5f;
                    break;
                case 53:
                    f7 = 2.6f;
                    break;
                case 54:
                    f7 = 2.7f;
                    break;
                case 55:
                    f7 = 2.8f;
                    break;
            }
            danmakuConfig.setTextSizeScale(f7);
            danmakuConfig.setAlpha(myPlayerSettingView.getDmAlpha());
            int screenPartParam = myPlayerSettingView.getScreenPartParam();
            if (screenPartParam == -1) {
                f8 = 0.125f;
            } else if (screenPartParam == 0) {
                f8 = 0.16f;
            } else if (screenPartParam == 1) {
                f8 = 0.25f;
            } else if (screenPartParam == 3) {
                f8 = 0.5f;
            } else if (screenPartParam != 7) {
                f8 = 1.0f;
            }
            danmakuConfig.setScreenPart(f8);
            danmakuConfig.setVisibility(myPlayerSettingView.getDmEnable());
            danmakuConfig.setDurationMs(j7);
            danmakuConfig.setRollingDurationMs(j7);
            danmakuConfig.setDataFilter(listY);
            this.dmConfig = danmakuConfig;
            rememberDmDensityBudget(this.dmConfig);
        }
    }

    /**
     * Rebuilds the data-filter list and the lookup map from the current type
     * switches and display options.  Everything that changes a filter uses this
     * one path, so VOD (protobuf/XML) and live danmaku behave the same.
     */
    private final List<DanmakuDataFilter> installDmFilters() {
        List<DanmakuDataFilter> filters = buildDmFilters();
        LinkedHashMap<Integer, DanmakuFilter> map = new LinkedHashMap<>(Math.max(16, filters.size()));
        for (DanmakuDataFilter filter : filters) {
            map.put(Integer.valueOf(filter.getFilterParams()), filter);
        }
        this.dataFilterMap = map;
        return filters;
    }

    private final List<DanmakuDataFilter> buildDmFilters() {
        MyPlayerSettingView view = this.settingView;
        DanmakuDisplayOptions options = this.dmDisplayOptions != null
                ? this.dmDisplayOptions : DanmakuDisplayOptions.defaults();
        DanmakuFilterPolicy.configureTypeFilter(this.dmTypeFilter,
                options.isAllowScroll(),
                view != null && view.getDmAllowTop(),
                view != null && view.getDmAllowBottom());
        this.dmContentFilter.configure(options);
        List<DanmakuDataFilter> filters = new ArrayList<>(3);
        filters.add(this.dmTypeFilter);
        if (options.hasContentFilters()) {
            filters.add(this.dmContentFilter);
        }
        if (options.getDensityLevel() > DanmakuDisplayOptions.DENSITY_UNLIMITED) {
            // The filter invalidates its own window when the budget or rolling
            // time changes, so an unrelated rebuild (e.g. a top/bottom switch)
            // must not reset it.
            filters.add(this.dmDensityFilter);
        }
        return filters;
    }

    private final void applyDmFilters() {
        List<DanmakuDataFilter> filters = installDmFilters();
        DanmakuConfig config = this.dmConfig;
        if (config == null) {
            return;
        }
        this.dmConfig = DanmakuSettings.withDataFilters(config, filters);
        this.dmConfig.updateFilter();
        rememberDmDensityBudget(this.dmConfig);
        DanmakuPlayer player = this.dmPlayer;
        if (player != null) {
            player.updateConfig(this.dmConfig);
        }
    }

    private final void applyDmDisplayOptions(DanmakuDisplayOptions options) {
        if (options == null) {
            return;
        }
        DanmakuDisplayOptions previous = this.dmDisplayOptions;
        this.dmDisplayOptions = options;
        if (previous == null
                || previous.getDensityLevel() != options.getDensityLevel()) {
            // A level change starts a new budget; the filter must not keep the
            // ids it admitted for the old level (especially unlimited -> capped).
            this.dmContentFilter.reset();
        this.dmDensityFilter.reset();
        }
        applyDmFilters();
    }

    /**
     * Re-evaluates the engine only when the limited-density budget actually
     * changed.  Layout passes, unchanged settings and unlimited density leave
     * both the engine's per-entity verdicts and the filter's accepted window
     * untouched.
     */
    private final void refreshDmDensityBudget() {
        DanmakuConfig config = this.dmConfig;
        if (config == null) {
            return;
        }
        int max = dmDensityCapacity(config);
        long window = max > 0 ? dmDensityWindow(config) : 0L;
        if (!this.dmDensityBudget.update(max, window)) {
            return;
        }
        applyDmFilters();
    }

    /** Records the budget without forcing a re-evaluation by itself. */
    private final void rememberDmDensityBudget(DanmakuConfig config) {
        if (config == null) {
            return;
        }
        int max = dmDensityCapacity(config);
        this.dmDensityBudget.update(max, max > 0 ? dmDensityWindow(config) : 0L);
    }

    private static long dmDensityWindow(DanmakuConfig config) {
        return config.getRollingDurationMs() > 0
                ? config.getRollingDurationMs() : config.getDurationMs();
    }

    /**
     * Budget the density filter should enforce for the current visible area.
     * The danmaku view fills the player, so its laid-out size is the real
     * visible area; before the first layout it falls back to the window.
     */
    private final int dmDensityCapacity(DanmakuConfig config) {
        DanmakuDisplayOptions options = this.dmDisplayOptions;
        if (options == null
                || options.getDensityLevel() <= DanmakuDisplayOptions.DENSITY_UNLIMITED) {
            return 0;
        }
        // Published by the constructor and the danmaku view's layout listener;
        // this callback runs on the engine filter thread and must not read a view.
        int width = this.dmViewWidthPx;
        int height = this.dmViewHeightPx;
        if (width <= 0 || height <= 0) {
            width = this.dmWindowWidthPx;
            height = this.dmWindowHeightPx;
        }
        float screenPart = config != null ? config.getScreenPart() : 1.0f;
        float textScale = config != null ? config.getTextSizeScale() : 1.0f;
        return DanmakuDensityFilter.capacity(options.getDensityLevel(), width, height,
                screenPart, textScale, this.dmDisplayDensity);
    }

    private final boolean shouldShowControllerIndefinitely() {
        Player player = this.player;
        if (player == null) {
            return true;
        }
        int playbackState = player.getPlaybackState();
        return this.controllerAutoShow
                && !player.getCurrentTimeline().isEmpty()
                && (playbackState == Player.STATE_IDLE
                        || playbackState == Player.STATE_ENDED
                        || !player.getPlayWhenReady());
    }

    private final void showController(boolean z7) {
        if (useController()) {
            MyPlayerControlView myPlayerControlView = this.controller;
            if (myPlayerControlView != null) {
                myPlayerControlView.setShowTimeoutMs(z7 ? 0 : this.controllerShowTimeoutMs);
            }
            MyPlayerControlView myPlayerControlView2 = this.controller;
            if (myPlayerControlView2 != null) {
                myPlayerControlView2.show();
            }
        }
    }

    private final void toggleControllerVisibility() {
        MyPlayerControlView myPlayerControlView;
        if (!useController() || this.player == null) {
            return;
        }
        MyPlayerControlView myPlayerControlView2 = this.controller;
        if (myPlayerControlView2 != null && !myPlayerControlView2.isFullyVisible()) {
            maybeShowController(true);
        } else {
            if (!this.controllerHideOnTouch || (myPlayerControlView = this.controller) == null) {
                return;
            }
            myPlayerControlView.hide();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateAspectRatio() {
        Player player = this.player;
        VideoSize videoSize = player != null ? player.getVideoSize() : VideoSize.UNKNOWN;
        int height = videoSize.height;
        float f8 = (height == 0 || videoSize.width == 0) ? 0.0f : (videoSize.width * videoSize.pixelWidthHeightRatio) / height;
        View view = this.videoSurfaceView;
        if (view instanceof TextureView) {
            if (this.textureViewRotation != 0 && view != null) {
                view.removeOnLayoutChangeListener(this.componentListener);
            }
            this.textureViewRotation = 0;
            Companion companion = Companion;
            View view2 = this.videoSurfaceView;
            Intrinsics.checkNotNull(view2, "null cannot be cast to non-null type android.view.TextureView");
            companion.applyTextureViewRotation((TextureView) view2, this.textureViewRotation);
        }
        onContentAspectRatioChanged(this.contentFrame, ((Float) (this.surfaceViewIgnoresVideoAspectRatio ? 0 : Float.valueOf(f8))).floatValue());
    }

    public final float getVideoAspectRatio() {
        Player p = this.player;
        if (p != null) {
            VideoSize videoSize = p.getVideoSize();
            if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
                float ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / (float) videoSize.height;
                if (ratio > 0f) {
                    return ratio;
                }
            }
        }
        return 0f;
    }

    public final void setOnSeamlessRebuildEndListener(Runnable listener) {
        this.onSeamlessRebuildEndListener = listener;
    }

    public final void setSeamlessRebuildActive(boolean active) {
        this.holdKeyHandler.removeCallbacks(this.seamlessRebuildTimeout);
        boolean wasActive = this.seamlessRebuildActive;
        this.seamlessRebuildActive = active;
        if (active) {
            // Keep the last video frame on screen and suppress the loading spinner
            // during a short in-place decoder rebuild, falling back to normal UI if
            // network recovery takes longer than 2.5 seconds.
            this.holdKeyHandler.postDelayed(this.seamlessRebuildTimeout, 2500L);
            if (this.bufferingView != null) {
                this.bufferingView.setVisibility(8);
            }
        } else {
            updateBuffering();
            if (wasActive && this.onSeamlessRebuildEndListener != null) {
                this.onSeamlessRebuildEndListener.run();
            }
        }
    }

    public final boolean isSeamlessRebuildActive() {
        return this.seamlessRebuildActive;
    }

    public final void setSeamlessSkipActive(boolean active) {
        this.holdKeyHandler.removeCallbacks(this.seamlessSkipTimeout);
        boolean wasActive = this.seamlessSkipActive;
        this.seamlessSkipActive = active;
        if (active) {
            // Keep the last frame steady without flashing the spinner during a short
            // seamless auto-skip seek; fall back to normal spinner after 1 second if stalled.
            this.holdKeyHandler.postDelayed(this.seamlessSkipTimeout, 1000L);
            if (this.bufferingView != null) {
                this.bufferingView.setVisibility(8);
            }
        } else {
            updateBuffering();
            if (wasActive && !this.seamlessRebuildActive && this.onSeamlessRebuildEndListener != null) {
                this.onSeamlessRebuildEndListener.run();
            }
        }
    }

    public final boolean isSeamlessSkipActive() {
        return this.seamlessSkipActive;
    }

    public final boolean isSeamlessVisualHoldActive() {
        return this.seamlessRebuildActive || this.seamlessSkipActive;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:15:0x002a  */
    public final void updateBuffering() {
        View view = this.bufferingView;
        if (view == null) {
            return;
        }
        if (this.seamlessRebuildActive || this.seamlessSkipActive) {
            view.setVisibility(8);
            return;
        }
        int i4 = 8;
        Player player = this.player;
        if (player != null && player.getPlaybackState() == Player.STATE_BUFFERING) {
            int i7 = this.showBuffering;
            if (i7 == 2 || (i7 == 1 && player.getPlayWhenReady())) {
                i4 = 0;
            }
        }
        view.setVisibility(i4);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateContentDescription() {
        MyPlayerControlView myPlayerControlView = this.controller;
        String string = null;
        if (myPlayerControlView != null && this.useController) {
            if (myPlayerControlView == null || !myPlayerControlView.isFullyVisible()) {
                string = getResources().getString(com.xx.blbl.R.string.exo_controls_show);
            } else if (this.controllerHideOnTouch) {
                string = getResources().getString(com.xx.blbl.R.string.exo_controls_hide);
            }
        }
        setContentDescription(string);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateControllerVisibility() {
        maybeShowController(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateErrorMessage() {
        TextView textView = this.errorMessageView;
        if (textView != null) {
            CharSequence charSequence = this.customErrorMessage;
            if (charSequence != null) {
                textView.setText(charSequence);
                TextView textView2 = this.errorMessageView;
                if (textView2 == null) {
                    return;
                }
                textView2.setVisibility(0);
                return;
            }
            Player player = this.player;
            if (player != null) {
                // The shipped bytecode reads the player error and then discards it: the error
                // text view is always hidden, only a custom message is ever shown.
                player.getPlayerError();
            }
            TextView textView3 = this.errorMessageView;
            if (textView3 == null) {
                return;
            }
            textView3.setVisibility(8);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateForCurrentTrackSelections(boolean z7) {
        boolean keepContent = this.keepContentOnPlayerReset || this.seamlessRebuildActive || this.seamlessSkipActive;
        Player player = this.player;
        if (player != null) {
            Tracks tracks = player.getCurrentTracks();
            if (!tracks.isEmpty()) {
                if (z7 && !keepContent) {
                    closeShutter();
                }
                if (tracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) {
                    return;
                }
                if (!this.seamlessRebuildActive && !this.seamlessSkipActive) {
                    closeShutter();
                }
                return;
            }
        }
        if (keepContent) {
            return;
        }
        closeShutter();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updatePlaybackSpeedList() {
        MyPlayerSettingView myPlayerSettingView;
        Player player = this.player;
        if (player == null || (myPlayerSettingView = this.settingView) == null) {
            return;
        }
        myPlayerSettingView.setCurrentSpeed(player.getPlaybackParameters().speed);
    }

    private final boolean useController() {
        if (!this.useController) {
            return false;
        }
        Assertions.checkStateNotNull(this.controller);
        return true;
    }

    public final void addOneDm(DanmakuItemData aDm) {
        Intrinsics.checkNotNullParameter(aDm, "aDm");
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer != null) {
            danmakuPlayer.send(aDm);
        }
    }

    public final void cancelInDoubleTapMode() {
        this.gestureListener.cancelInDoubleTapMode();
    }

    public final void changeAspectRatio(int i4) {
    }

    public final void destroy() {
        releaseTempSpeed();
        hideSkipPrompt();
        // Detach from the current player before releasing the view: the player may outlive
        // this view (or be replaced by another video) and must not keep this listener or
        // surface attached.
        setPlayer(null);
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.clearVideoSettingChangeListener();
        }
        YouTubeOverlay youTubeOverlay = this.tapOverlayView;
        if (youTubeOverlay != null) {
            SecondsView secondsView = youTubeOverlay.secondsView;
            ValueAnimator valueAnimator = secondsView.firstAnimator;
            if (valueAnimator != null) {
                valueAnimator.cancel();
            }
            ValueAnimator valueAnimator2 = secondsView.secondAnimator;
            if (valueAnimator2 != null) {
                valueAnimator2.cancel();
            }
            ValueAnimator valueAnimator3 = secondsView.thirdAnimator;
            if (valueAnimator3 != null) {
                valueAnimator3.cancel();
            }
            ValueAnimator valueAnimator4 = secondsView.fourthAnimator;
            if (valueAnimator4 != null) {
                valueAnimator4.cancel();
            }
            ValueAnimator valueAnimator5 = secondsView.fifthAnimator;
            if (valueAnimator5 != null) {
                valueAnimator5.cancel();
            }
            secondsView.firstAnimator = null;
            secondsView.secondAnimator = null;
            secondsView.thirdAnimator = null;
            secondsView.fourthAnimator = null;
            secondsView.fifthAnimator = null;
            secondsView.firstIconView = null;
            secondsView.secondIconView = null;
            secondsView.thirdIconView = null;
        }
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer != null) {
            danmakuPlayer.release();
        }
        DanmakuView danmakuView = this.dmkView;
        if (danmakuView != null) {
            danmakuView.setDanmakuPlayer(null);
        }
        this.dmPlayer = null;
        this.dmkView = null;
        this.tapOverlayView = null;
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchKeyEvent(KeyEvent event) {
        MyPlayerControlView myPlayerControlView;
        MyPlayerSettingView myPlayerSettingView;
        MyPlayerSettingView myPlayerSettingView2;
        Intrinsics.checkNotNullParameter(event, "event");
        Player player = this.player;
        if (player != null && player.isPlayingAd()) {
            return super.dispatchKeyEvent(event);
        }
        if (this.controller == null) {
            return false;
        }
        if (event.getKeyCode() == 82 && event.getAction() == 0 && (myPlayerSettingView2 = this.settingView) != null && !myPlayerSettingView2.isShowing()) {
            showHideSettingView(true);
            return true;
        }
        if (event.getKeyCode() == 4 && event.getAction() == 0 && (myPlayerSettingView = this.settingView) != null && myPlayerSettingView.isShowing()) {
            MyPlayerSettingView myPlayerSettingView3 = this.settingView;
            if (myPlayerSettingView3 != null) {
                myPlayerSettingView3.onBack();
            }
            return true;
        }
        MyPlayerSettingView myPlayerSettingView4 = this.settingView;
        if (myPlayerSettingView4 != null && myPlayerSettingView4 != null && myPlayerSettingView4.isShowing()) {
            MyPlayerSettingView myPlayerSettingView5 = this.settingView;
            Intrinsics.checkNotNull(myPlayerSettingView5);
            return myPlayerSettingView5.dispatchKeyEvent(event);
        }
        if (this.gestureListener.isDoubleTapping()) {
            int dtCode = event.getKeyCode();
            if (dtCode == KeyEvent.KEYCODE_DPAD_LEFT || dtCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                this.gestureListener.handleKeyDown(event);
                return true;
            }
            this.gestureListener.cancelInDoubleTapMode();
        }
        if (handleSkipPromptKey(event)) {
            return true;
        }
        if (handleHoldToSpeedKey(event)) {
            return true;
        }
        boolean zIsDpadKey = isDpadKey(event.getKeyCode());
        if (!zIsDpadKey || !useController() || (myPlayerControlView = this.controller) == null || myPlayerControlView.isFullyVisible()) {
            if (!dispatchMediaKeyEvent(event) && !super.dispatchKeyEvent(event)) {
                if (!zIsDpadKey || !useController()) {
                    return false;
                }
                maybeShowController(true);
                MyPlayerControlView myPlayerControlView2 = this.controller;
                if (myPlayerControlView2 != null) {
                    return myPlayerControlView2.handleKeyDown(event);
                }
                return false;
            }
            maybeShowController(true);
        } else if (!this.gestureListener.handleKeyDown(event) && !this.gestureListener.isDoubleTapping()) {
            maybeShowController(true);
            MyPlayerControlView myPlayerControlView3 = this.controller;
            if (myPlayerControlView3 != null) {
                myPlayerControlView3.focusButtonByKeyDown(event);
            }
        }
        return true;
    }

    public final boolean dispatchMediaKeyEvent(KeyEvent event) {
        Intrinsics.checkNotNullParameter(event, "event");
        MyPlayerControlView myPlayerControlView = this.controller;
        return myPlayerControlView != null && useController() && myPlayerControlView.dispatchMediaKeyEvent(event);
    }

    public final boolean getControllerAutoShow() {
        return this.controllerAutoShow;
    }

    public final long getCurrentDmTimeMs() {
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer == null) {
            return 0L;
        }
        return danmakuPlayer.getCurrentTimeMs();
    }

    public final long getDoubleTapDelay() {
        return this.gestureListener.getDoubleTapDelay();
    }

    public final int getResizeMode() {
        AspectRatioFrameLayout aspectRatioFrameLayout = this.contentFrame;
        if (aspectRatioFrameLayout != null) {
            return aspectRatioFrameLayout.getResizeMode();
        }
        return 0;
    }

    public final View getVideoSurfaceView() {
        return this.videoSurfaceView;
    }

    public final void hideController() {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.hide();
        }
    }

    public final void initDmPlayer() {
        DanmakuView danmakuView = this.dmkView;
        if (danmakuView != null) {
            DanmakuPlayer danmakuPlayer = this.dmPlayer;
            if (danmakuPlayer != null) {
                danmakuPlayer.release();
            }
            DanmakuPlayer danmakuPlayer2 = new DanmakuPlayer(getRenderer(), new DataSource());
            danmakuPlayer2.bindView(danmakuView);
            this.dmPlayer = danmakuPlayer2;
        }
        setupDmConfig();
    }

    public final boolean isControllerFullyVisible() {
        MyPlayerControlView myPlayerControlView = this.controller;
        return (myPlayerControlView == null || myPlayerControlView == null || !myPlayerControlView.isFullyVisible()) ? false : true;
    }

    public final boolean isDoubleTapEnabled() {
        return this.isDoubleTapEnabled;
    }

    public final void keepInDoubleTapMode() {
        this.gestureListener.keepInDoubleTapMode();
    }

    public final void onPause() {
        releaseTempSpeed();
        View view = this.videoSurfaceView;
        if (view instanceof GLSurfaceView) {
            Intrinsics.checkNotNull(view, "null cannot be cast to non-null type android.opengl.GLSurfaceView");
            ((GLSurfaceView) view).onPause();
        }
    }

    public final void onResume() {
        View view = this.videoSurfaceView;
        if (view instanceof GLSurfaceView) {
            Intrinsics.checkNotNull(view, "null cannot be cast to non-null type android.opengl.GLSurfaceView");
            ((GLSurfaceView) view).onResume();
        }
    }

    @Override // android.view.View
    @SuppressLint({"ClickableViewAccessibility"})
    public boolean onTouchEvent(MotionEvent ev) {
        Intrinsics.checkNotNullParameter(ev, "ev");
        if (!this.isDoubleTapEnabled) {
            return super.onTouchEvent(ev);
        }
        GestureDetector gestureDetector = this.gestureDetector;
        if (gestureDetector == null) {
            return true;
        }
        gestureDetector.onTouchEvent(ev);
        return true;
    }

    @Override // android.view.View
    public boolean onTrackballEvent(MotionEvent ev) {
        Intrinsics.checkNotNullParameter(ev, "ev");
        if (!useController() || this.player == null) {
            return false;
        }
        maybeShowController(true);
        return true;
    }

    public final void pause() {
        Player player = this.player;
        if (player != null) {
            player.pause();
        }
    }

    public final void pauseDm() {
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer == null) {
            return;
        }
        danmakuPlayer.pause();
    }

    @Override // android.view.View
    public boolean performClick() {
        toggleControllerVisibility();
        return super.performClick();
    }

    public final void play() {
        Player player = this.player;
        if (player != null) {
            player.play();
        }
    }

    public final void seekDmTo(long j7) {
        this.dmContentFilter.reset();
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer != null) {
            danmakuPlayer.seekTo(Math.max(j7, 0L));
        }
    }

    public final void selectAudio(AudioQuality audioQuality) {
        Intrinsics.checkNotNullParameter(audioQuality, "audioQuality");
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setCurrentAudioQuality(audioQuality);
    }

    public final void selectQuality(VideoQuality quality) {
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setCurrentVideoQuality(quality);
    }

    public final void selectSubtitle(int i4) {
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setCurrentSubtitlePosition(i4);
    }

    public final void selectVideoCodec(VideoCodecEnum videoCodec) {
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setCurrentVideoCodec(videoCodec);
    }

    public final void setAudiosSelect(List<? extends AudioQuality> qualities) {
        Intrinsics.checkNotNullParameter(qualities, "qualities");
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setAudioQualities(qualities);
    }

    public final void setControllerAutoShow(boolean z7) {
        this.controllerAutoShow = z7;
    }

    public final void setControllerVisibilityListener(MyPlayerControlView.VisibilityListener visibilityListener) {
        MyPlayerControlView myPlayerControlView;
        MyPlayerControlView myPlayerControlView2;
        Assertions.checkStateNotNull(this.controller);
        MyPlayerControlView.VisibilityListener visibilityListener2 = this.legacyControllerVisibilityListener;
        if (visibilityListener2 == visibilityListener) {
            return;
        }
        if (visibilityListener2 != null && (myPlayerControlView2 = this.controller) != null) {
            myPlayerControlView2.removeVisibilityListener(visibilityListener2);
        }
        this.legacyControllerVisibilityListener = visibilityListener;
        if (visibilityListener != null && (myPlayerControlView = this.controller) != null) {
            myPlayerControlView.addVisibilityListener(visibilityListener);
        }
        setControllerVisibilityListener((ControllerVisibilityListener) null);
    }

    public final void setControllerVisibilityListener(ControllerVisibilityListener controllerVisibilityListener) {
        this.controllerVisibilityListener = controllerVisibilityListener;
        setControllerVisibilityListener((MyPlayerControlView.VisibilityListener) null);
    }

    public final void setCustomErrorMessage(CharSequence charSequence) {
        Assertions.checkState(this.errorMessageView != null);
        this.customErrorMessage = charSequence;
        updateErrorMessage();
    }

    public final void setDoubleTapDelay(long j7) {
        this.gestureListener.setDoubleTapDelay(j7);
        this.doubleTapDelay = j7;
    }

    public final void setDoubleTapEnabled(boolean z7) {
        this.isDoubleTapEnabled = z7;
    }

    public final void setOnPlayerSettingChange(OnPlayerSettingChange onPlayerSettingChange) {
        Intrinsics.checkNotNullParameter(onPlayerSettingChange, "onPlayerSettingChange");
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setOnPlayerSettingChange(onPlayerSettingChange);
    }

    public final void setOnVideoSettingChangeListener(OnVideoSettingChangeListener onVideoSettingChangeListener) {
        Intrinsics.checkNotNullParameter(onVideoSettingChangeListener, "onVideoSettingChangeListener");
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.setOnVideoSettingChangeListener(onVideoSettingChangeListener);
        }
    }

    public final void setPlaySpeed(float f7) {
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setCurrentSpeed(f7);
    }

    /* JADX WARN: Code duplicated, block: B:8:0x0025  */
    public final void setPlayer(Player g3) {
        boolean z7;
        MyPlayerControlView myPlayerControlView;
        Assertions.checkState(Intrinsics.areEqual(Looper.myLooper(), Looper.getMainLooper()));
        if (g3 == null) {
            z7 = true;
        } else if (Intrinsics.areEqual(g3.getApplicationLooper(), Looper.getMainLooper())) {
            z7 = true;
        } else {
            z7 = false;
        }
        Assertions.checkArgument(z7);
        Player g7 = this.player;
        if (g7 == g3) {
            return;
        }
        if (this.seamlessRebuildActive) {
            setSeamlessRebuildActive(false);
        }
        if (this.seamlessSkipActive) {
            setSeamlessSkipActive(false);
        }
        hideAutoSkipBadge();
        if (g7 != null) {
            g7.removeListener(this.componentListener);
            if (g7.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
                unbindVideoOutput(g7);
            }
            this.localOutputBound = false;
        }
        this.player = g3;
        if (useController() && (myPlayerControlView = this.controller) != null) {
            myPlayerControlView.setPlayer(g3);
        }
        updateBuffering();
        updateErrorMessage();
        updateForCurrentTrackSelections(true);
        if (g3 != null) {
            if (g3.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
                bindVideoOutput(g3);
                updateAspectRatio();
            }
            g3.addListener(this.componentListener);
            maybeShowController(false);
        } else {
            hideController();
        }
        YouTubeOverlay youTubeOverlay2 = this.tapOverlayView;
        if (youTubeOverlay2 != null) {
            youTubeOverlay2.player = g3;
            youTubeOverlay2.playerView = g3 != null ? this : null;
        }
    }

    /**
     * Routes decoded video to an external TextureView owned by the PICO follow
     * stage.  No other flavour calls this, so its local surface stays bound.
     */
    public final void attachExternalTextureView(TextureView externalView) {
        if (externalView == null) {
            return;
        }
        TextureView previous = this.externalTextureView;
        if (previous == externalView) {
            return;
        }
        Player p = this.player;
        if (p != null && p.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
            // Atomically replace the output surface so MediaCodec.setOutputSurface()
            // swaps directly without passing through an intermediate null/placeholder surface.
            this.localOutputBound = false;
            p.setVideoTextureView(externalView);
            resyncVideoAfterSafeSurfaceSwitch(p);
        } else {
            this.localOutputBound = false;
        }
        this.externalTextureView = externalView;
    }

    /** Re-binds the local player surface after the follow stage released it. */
    public final void restoreLocalVideoSurface() {
        TextureView external = this.externalTextureView;
        if (external == null) {
            return;
        }
        this.externalTextureView = null;
        Player p = this.player;
        if (p == null || !p.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
            this.localOutputBound = false;
            return;
        }
        if (this.videoSurfaceView != null) {
            bindVideoOutput(p);
        } else {
            p.clearVideoTextureView(external);
            this.localOutputBound = false;
        }
        resyncVideoAfterSafeSurfaceSwitch(p);
        updateAspectRatio();
    }

    /**
     * When {@code codecNeedsSetOutputSurfaceWorkaround} is forced (PICO),
     * Media3 destroys and recreates the hardware MediaCodec on a cross-window
     * surface swap. Without an explicit seek to the current position, the new
     * decoder skips to the next GOP keyframe (~2-3 s ahead) and freezes on it
     * while audio catches up. Seeking to {@code currentPosition} decodes from
     * the preceding keyframe straight to the exact timestamp.
     */
    private void resyncVideoAfterSafeSurfaceSwitch(Player p) {
        if (!Presentation.requiresSafeSurfaceSwitch(getContext())) {
            return;
        }
        int state = p.getPlaybackState();
        if (state != Player.STATE_READY && state != Player.STATE_BUFFERING) {
            return;
        }
        if (!p.isCurrentMediaItemSeekable() || p.isCurrentMediaItemLive()) {
            return;
        }
        long pos = Math.max(0L, p.getCurrentPosition());
        p.seekTo(pos);
    }

    /**
     * Re-applies the active video surface binding even when the same player
     * instance stays attached across a stop/start cycle (e.g. returning from
     * a PICO follow stage to the 2D host activity).
     */
    public final void rebindVideoOutput() {
        Player p = this.player;
        if (p == null || !p.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
            return;
        }
        if (this.externalTextureView == null && this.localOutputBound) {
            updateAspectRatio();
            return;
        }
        bindVideoOutput(p);
        updateAspectRatio();
    }

    private void unbindVideoOutput(Player p) {
        View local = this.videoSurfaceView;
        if (local instanceof TextureView) {
            p.clearVideoTextureView((TextureView) local);
        } else if (local instanceof SurfaceView) {
            p.clearVideoSurfaceView((SurfaceView) local);
        }
        TextureView external = this.externalTextureView;
        if (external != null && external != local) {
            p.clearVideoTextureView(external);
        }
        this.localOutputBound = false;
    }

    private void bindVideoOutput(Player p) {
        TextureView external = this.externalTextureView;
        if (external != null) {
            this.localOutputBound = false;
            p.setVideoTextureView(external);
            return;
        }
        View local = this.videoSurfaceView;
        if (local instanceof TextureView) {
            p.setVideoTextureView((TextureView) local);
            this.localOutputBound = true;
        } else if (local instanceof SurfaceView) {
            p.setVideoSurfaceView((SurfaceView) local);
            this.localOutputBound = true;
        } else {
            this.localOutputBound = false;
        }
    }

    public final void setQualities(List<? extends VideoQuality> qualities) {
        Intrinsics.checkNotNullParameter(qualities, "qualities");
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setVideoQualities(qualities);
    }

    /** Enables seek-bar thumbnails for the current normal UGC video part. */
    public final void setSeekPreviewMedia(long aid, String bvid, long cid) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.setSeekPreviewMedia(aid, bvid, cid);
        }
    }

    /** Disables seek-bar thumbnails; used when switching to live or teardown. */
    public final void clearSeekPreview() {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.clearSeekPreview();
        }
    }

    /** Drops the preview on a lifecycle pause, keeping the bound part. */
    public final void suspendSeekPreview() {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.suspendSeekPreview();
        }
    }

    public final void setResizeMode(int i4) {
        AspectRatioFrameLayout aspectRatioFrameLayout = this.contentFrame;
        if (aspectRatioFrameLayout == null) {
            return;
        }
        aspectRatioFrameLayout.setResizeMode(i4);
    }

    public final void setSeekSecond(int i4) {
        YouTubeOverlay youTubeOverlay = this.tapOverlayView;
        if (youTubeOverlay != null) {
            youTubeOverlay.seekSeconds = i4;
        }
    }

    public final void setShowHideOwnerInfo(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.setShowHideOwnerButton(z7);
        }
    }

    public final void setShowMultiWindowTimeBar(boolean z7) {
        Assertions.checkStateNotNull(this.controller);
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.setShowMultiWindowTimeBar(z7);
        }
    }

    public final void setSubTitle(String str) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.setSubTitle(str);
        }
    }

    public final void setSubtitles(List<SubtitleInfoModel> models) {
        Intrinsics.checkNotNullParameter(models, "models");
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setSubtitles(models);
    }

    public final void setTitle(String str) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.setTitle(str);
        }
    }

    public final void setUseController(boolean z7) {
        Assertions.checkState((z7 && this.controller == null) ? false : true);
        if (this.useController == z7) {
            return;
        }
        this.useController = z7;
        if (useController()) {
            MyPlayerControlView myPlayerControlView = this.controller;
            Intrinsics.checkNotNull(myPlayerControlView);
            myPlayerControlView.setPlayer(this.player);
        } else {
            MyPlayerControlView myPlayerControlView2 = this.controller;
            if (myPlayerControlView2 != null) {
                Intrinsics.checkNotNull(myPlayerControlView2);
                myPlayerControlView2.hide();
                MyPlayerControlView myPlayerControlView3 = this.controller;
                Intrinsics.checkNotNull(myPlayerControlView3);
                myPlayerControlView3.setPlayer(null);
            }
        }
        updateContentDescription();
    }

    public final void setVideoCodec(List<? extends VideoCodecEnum> qualities) {
        Intrinsics.checkNotNullParameter(qualities, "qualities");
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView == null) {
            return;
        }
        myPlayerSettingView.setVideoCodecs(qualities);
    }

    public final void setVideoSurfaceView(View view) {
        this.videoSurfaceView = view;
    }

    @Override // android.view.View
    public void setVisibility(int i4) {
        super.setVisibility(i4);
        View view = this.videoSurfaceView;
        if (!(view instanceof SurfaceView) || view == null) {
            return;
        }
        view.setVisibility(i4);
    }

    public final void showController() {
        showController(shouldShowControllerIndefinitely());
    }

    public final void showHideActionButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideActionButton(z7);
        }
    }

    public final void showHideDmSwitchButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideDmSwitchButton(z7);
        }
    }

    public final void showHideEpisodeButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideEpisodeButton(z7);
        }
    }

    public final void showHideFfRe(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideFfRe(z7);
        }
    }

    public final void showHideLiveSettingButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideLiveSettingButton(z7);
        }
    }

    public final void showHideNextPrevious(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideNextPrevious(z7);
        }
    }

    public final void showHideRelatedButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideRelatedButton(z7);
        }
    }

    public final void showHideRepeatButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideRepeatButton(z7);
        }
    }

    /**
     * Opens the rolling/density dialog.  Values are saved and applied live, so
     * the user sees the effect behind the dialog before closing it.
     */
    public final void showDanmakuDisplayOptions() {
        DanmakuDisplayOptions current = DanmakuDisplayOptions.load(getContext());
        if (!current.equals(this.dmDisplayOptions)) {
            applyDmDisplayOptions(current);
        }
        DanmakuDisplayOptionsDialog.show(getContext(), current,
                new DanmakuDisplayOptionsDialog.Listener() {
                    @Override
                    public void onOptionsChanged(DanmakuDisplayOptions options) {
                        DanmakuDisplayOptions.save(getContext(), options);
                        MyPlayerView.this.applyDmDisplayOptions(options);
                        if (MyPlayerView.this.onDanmakuOptionsChangedListener != null) {
                            MyPlayerView.this.onDanmakuOptionsChangedListener.run();
                        }
                    }
                });
    }

    public final void showHideSettingView(boolean z7) {
        if (z7) {
            releaseTempSpeed();
        }
        MyPlayerSettingView myPlayerSettingView = this.settingView;
        if (myPlayerSettingView != null) {
            myPlayerSettingView.showHide(z7);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) {
            releaseTempSpeed();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseTempSpeed();
        hideSkipPrompt();
        setAudioOnlyOverlay(false, null, null);
        clearDanmakuMask();
        clearHighEnergyAndChapters();
        super.onDetachedFromWindow();
    }

    public final void setLiveMode(boolean live) {
        this.liveMode = live;
        if (live) {
            releaseTempSpeed();
            hideSkipPrompt();
        }
    }

    public final void setOnDanmakuOptionsChangedListener(Runnable listener) {
        this.onDanmakuOptionsChangedListener = listener;
    }

    public final void setDanmakuMaskFrame(com.xx.blbl.danmaku.mask.DanmakuMaskParser.MaskFrame frame) {
        if (this.dmkMaskContainer == null) {
            return;
        }
        if (frame == null) {
            this.dmkMaskContainer.clearMask();
            return;
        }
        android.graphics.RectF rect = computeVideoDisplayRect();
        this.dmkMaskContainer.setMaskFrame(frame, rect);
    }

    public final void clearDanmakuMask() {
        if (this.dmkMaskContainer != null) {
            this.dmkMaskContainer.clearMask();
        }
    }

    private android.graphics.RectF computeVideoDisplayRect() {
        if (this.contentFrame != null && this.contentFrame.getWidth() > 0 && this.contentFrame.getHeight() > 0
                && this.dmkMaskContainer != null) {
            float left = this.contentFrame.getLeft() - this.dmkMaskContainer.getLeft();
            float top = this.contentFrame.getTop() - this.dmkMaskContainer.getTop();
            return new android.graphics.RectF(left, top,
                    left + this.contentFrame.getWidth(),
                    top + this.contentFrame.getHeight());
        }
        int w = this.dmkMaskContainer != null ? this.dmkMaskContainer.getWidth() : getWidth();
        int h = this.dmkMaskContainer != null ? this.dmkMaskContainer.getHeight() : getHeight();
        return new android.graphics.RectF(0f, 0f, Math.max(1, w), Math.max(1, h));
    }

    public final void setHighEnergyCurve(com.xx.blbl.playback.pbp.PbpCurve curve) {
        if (this.controller != null) {
            this.controller.setHighEnergyCurve(curve);
        }
    }

    public final void setChapterMarkers(java.util.List<com.xx.blbl.playback.pbp.PbpCurve.Chapter> chapters) {
        if (this.controller != null) {
            this.controller.setChapterMarkers(chapters);
        }
    }

    public final void setTimelineNodes(java.util.List<com.xx.blbl.playback.pbp.TimelineNode> nodes, long durationMs) {
        if (this.controller != null) {
            this.controller.setTimelineNodes(nodes, durationMs);
        }
    }

    public final void setOnTimelineNodeJumpListener(MyPlayerControlView.OnTimelineNodeJumpListener listener) {
        if (this.controller != null) {
            this.controller.setOnTimelineNodeJumpListener(listener);
        }
    }

    public final void setOnUserPlayListener(Runnable listener) {
        if (this.controller != null) {
            this.controller.setOnUserPlayListener(listener);
        }
    }

    public final boolean exitChapterNodeRailIfFocused() {
        return this.controller != null && this.controller.exitChapterNodeRailIfFocused();
    }

    public final void clearHighEnergyAndChapters() {
        if (this.controller != null) {
            this.controller.clearHighEnergyAndChapters();
        }
    }

    public final void setSkipSegments(java.util.List<com.xx.blbl.playback.skip.SkipSegment> segments,
            long durationMs) {
        if (this.controller != null) {
            this.controller.setSkipSegments(segments, durationMs);
        }
    }

    public final void clearSkipSegments() {
        if (this.controller != null) {
            this.controller.clearSkipSegments();
        }
    }

    public final void setChaptersSummary(String summary) {
        if (this.settingView != null) {
            this.settingView.setChaptersSummary(summary);
        }
    }

    public final void setSleepTimerSummary(String summary) {
        if (this.settingView != null) {
            this.settingView.setSleepTimerSummary(summary);
        }
    }

    public final void setSkipSummary(String summary) {
        if (this.settingView != null) {
            this.settingView.setSkipSummary(summary);
        }
    }

    public final void setAudioControlSummary(String summary) {
        if (this.settingView != null) {
            this.settingView.setAudioControlSummary(summary);
        }
    }

    private android.widget.LinearLayout audioOnlyOverlay;
    private android.widget.ImageView audioOnlyCoverView;
    private TextView audioOnlyTitleView;
    private boolean audioOnlyOverlayActive;

    private void ensureAudioOnlyOverlay() {
        if (this.audioOnlyOverlay != null || this.contentFrame == null) {
            return;
        }
        Context ctx = getContext();
        float density = ctx.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.CENTER);
        box.setBackgroundColor(0xFF10131C);
        box.setPadding(Math.round(32 * density), Math.round(24 * density), Math.round(32 * density), Math.round(24 * density));
        box.setVisibility(View.GONE);
        box.setClickable(false);
        box.setFocusable(false);

        android.widget.ImageView cover = new android.widget.ImageView(ctx);
        int coverW = Math.round(260 * density);
        int coverH = Math.round(146 * density);
        android.widget.LinearLayout.LayoutParams coverLp = new android.widget.LinearLayout.LayoutParams(coverW, coverH);
        coverLp.bottomMargin = Math.round(16 * density);
        cover.setLayoutParams(coverLp);
        cover.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundColor(0xFF1F2433);
        box.addView(cover);

        TextView badge = new TextView(ctx);
        badge.setText(com.xx.blbl.R.string.audio_only_active_banner);
        badge.setTextColor(0xFFFFFFFF);
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f);
        badge.setGravity(android.view.Gravity.CENTER);
        box.addView(badge);

        TextView titleView = new TextView(ctx);
        android.widget.LinearLayout.LayoutParams titleLp = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = Math.round(8 * density);
        titleView.setLayoutParams(titleLp);
        titleView.setTextColor(0xCCFFFFFF);
        titleView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f);
        titleView.setMaxLines(2);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setGravity(android.view.Gravity.CENTER);
        box.addView(titleView);

        TextView hint = new TextView(ctx);
        android.widget.LinearLayout.LayoutParams hintLp = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = Math.round(10 * density);
        hint.setLayoutParams(hintLp);
        hint.setText(com.xx.blbl.R.string.audio_only_exit_hint);
        hint.setTextColor(0x99FFFFFF);
        hint.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f);
        hint.setGravity(android.view.Gravity.CENTER);
        box.addView(hint);

        this.contentFrame.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        this.audioOnlyOverlay = box;
        this.audioOnlyCoverView = cover;
        this.audioOnlyTitleView = titleView;
    }

    public final void setAudioOnlyOverlay(boolean visible, String title, String coverUrl) {
        this.audioOnlyOverlayActive = visible;
        if (!visible) {
            if (this.audioOnlyOverlay != null) {
                this.audioOnlyOverlay.setVisibility(View.GONE);
            }
            if (this.videoSurfaceView != null) {
                this.videoSurfaceView.setVisibility(View.VISIBLE);
            }
            return;
        }
        ensureAudioOnlyOverlay();
        if (this.videoSurfaceView != null) {
            this.videoSurfaceView.setVisibility(View.INVISIBLE);
        }
        if (this.audioOnlyTitleView != null) {
            this.audioOnlyTitleView.setText(title != null ? title : "");
        }
        if (this.audioOnlyCoverView != null) {
            if (coverUrl != null && !coverUrl.isEmpty()) {
                try {
                    com.bumptech.glide.Glide.with(getContext())
                            .load(coverUrl)
                            .into(this.audioOnlyCoverView);
                } catch (RuntimeException ignored) {
                    this.audioOnlyCoverView.setImageDrawable(null);
                }
            } else {
                this.audioOnlyCoverView.setImageDrawable(null);
            }
        }
        if (this.audioOnlyOverlay != null) {
            this.audioOnlyOverlay.setVisibility(View.VISIBLE);
        }
    }

    public final boolean isAudioOnlyOverlayVisible() {
        return this.audioOnlyOverlayActive && this.audioOnlyOverlay != null
                && this.audioOnlyOverlay.getVisibility() == View.VISIBLE;
    }

    public final void refreshDynamicSettingSummaries() {
        if (this.settingView != null) {
            this.settingView.refreshDynamicMenuValues();
        }
    }

    public final boolean isTempSpeedActive() {
        return this.tempSpeedController.isActive();
    }

    public final float getTempSpeedBaseSpeed() {
        return this.tempSpeedController.isActive() ? this.tempSpeedController.savedSpeed() : -1f;
    }

    public final void releaseTempSpeed() {
        releaseTempSpeed(true);
    }

    private void releaseTempSpeed(boolean suppressUntilKeyUp) {
        boolean wasHolding = this.centerHoldPending || this.tempSpeedController.isActive();
        this.centerHoldPending = false;
        this.pendingCenterDownEvent = null;
        this.holdKeyHandler.removeCallbacks(this.centerHoldTrigger);
        float restore = this.tempSpeedController.release();
        if (restore > 0f) {
            applyEffectivePlaySpeed(restore);
        }
        if (this.tempSpeedPill != null) {
            this.tempSpeedPill.setVisibility(View.GONE);
        }
        if (suppressUntilKeyUp && wasHolding) {
            this.suppressCenterHoldUntilUp = true;
        } else if (!suppressUntilKeyUp) {
            this.suppressCenterHoldUntilUp = false;
        }
    }

    public final boolean isSkipPromptVisible() {
        return this.skipPromptPill != null
                && this.skipPromptPill.getVisibility() == View.VISIBLE
                && this.skipPromptAccept != null;
    }

    public final void showSkipPrompt(String label, Runnable onAccept, Runnable onDismiss) {
        this.skipPromptAccept = onAccept;
        this.skipPromptDismiss = onDismiss;
        if (this.skipPromptPill != null) {
            this.skipPromptPill.setText(label);
            this.skipPromptPill.setVisibility(View.VISIBLE);
        }
    }

    public final void hideSkipPrompt() {
        this.skipPromptAccept = null;
        this.skipPromptDismiss = null;
        if (this.skipPromptPill != null) {
            this.skipPromptPill.setVisibility(View.GONE);
        }
    }

    public final boolean dismissSkipPrompt() {
        if (!isSkipPromptVisible()) {
            return false;
        }
        Runnable dismiss = this.skipPromptDismiss;
        hideSkipPrompt();
        if (dismiss != null) {
            dismiss.run();
        }
        return true;
    }

    private void initOverlayPills(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        int padH = Math.round(14f * density);
        int padV = Math.round(7f * density);
        float radius = 18f * density;

        android.graphics.drawable.GradientDrawable speedBg = new android.graphics.drawable.GradientDrawable();
        speedBg.setColor(0xB8000000);
        speedBg.setCornerRadius(radius);
        TextView speedView = new TextView(context);
        speedView.setTextColor(0xFFFFFFFF);
        speedView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f);
        speedView.setPadding(padH, padV, padH, padV);
        speedView.setBackground(speedBg);
        speedView.setVisibility(View.GONE);
        speedView.setFocusable(false);
        FrameLayout.LayoutParams speedLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
        speedLp.topMargin = Math.round(28f * density);
        addView(speedView, speedLp);
        this.tempSpeedPill = speedView;

        android.graphics.drawable.GradientDrawable skipBg = new android.graphics.drawable.GradientDrawable();
        skipBg.setColor(0xCC181818);
        skipBg.setCornerRadius(radius);
        skipBg.setStroke(Math.max(1, Math.round(density)), 0x80FFFFFF);
        TextView skipView = new TextView(context);
        skipView.setTextColor(0xFFFFFFFF);
        skipView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f);
        skipView.setPadding(padH, padV, padH, padV);
        skipView.setBackground(skipBg);
        skipView.setVisibility(View.GONE);
        skipView.setClickable(true);
        skipView.setFocusable(false);
        skipView.setOnClickListener(v -> acceptSkipPrompt());
        FrameLayout.LayoutParams skipLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM | android.view.Gravity.START);
        skipLp.leftMargin = Math.round(24f * density);
        skipLp.bottomMargin = Math.round(52f * density);
        addView(skipView, skipLp);
        this.skipPromptPill = skipView;

        android.graphics.drawable.GradientDrawable autoBadgeBg = new android.graphics.drawable.GradientDrawable();
        autoBadgeBg.setColor(0x8C101010);
        autoBadgeBg.setCornerRadius(14f * density);
        TextView autoBadgeView = new TextView(context);
        autoBadgeView.setTextColor(0xD9FFFFFF);
        autoBadgeView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f);
        autoBadgeView.setPadding(Math.round(11f * density), Math.round(5f * density),
                Math.round(11f * density), Math.round(5f * density));
        autoBadgeView.setBackground(autoBadgeBg);
        autoBadgeView.setVisibility(View.GONE);
        autoBadgeView.setFocusable(false);
        autoBadgeView.setClickable(false);
        FrameLayout.LayoutParams autoBadgeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM | android.view.Gravity.END);
        autoBadgeLp.rightMargin = Math.round(24f * density);
        autoBadgeLp.bottomMargin = Math.round(26f * density);
        addView(autoBadgeView, autoBadgeLp);
        this.autoSkipBadge = autoBadgeView;
    }

    /** Shows an unobtrusive corner badge for ~1.4s after a seamless auto-skip. */
    public final void showAutoSkipBadge(String text) {
        TextView badge = this.autoSkipBadge;
        if (badge == null || text == null || text.isEmpty()) {
            return;
        }
        this.holdKeyHandler.removeCallbacks(this.autoSkipBadgeHide);
        badge.animate().cancel();
        badge.setText(text);
        badge.setAlpha(0f);
        badge.setVisibility(View.VISIBLE);
        badge.animate().alpha(1f).setDuration(120L).setListener(null).start();
        this.holdKeyHandler.postDelayed(this.autoSkipBadgeHide, 1300L);
    }

    public final void hideAutoSkipBadge() {
        this.holdKeyHandler.removeCallbacks(this.autoSkipBadgeHide);
        TextView badge = this.autoSkipBadge;
        if (badge != null) {
            badge.animate().cancel();
            badge.setAlpha(1f);
            badge.setVisibility(View.GONE);
        }
    }

    private void fadeOutAutoSkipBadge() {
        TextView badge = this.autoSkipBadge;
        if (badge == null || badge.getVisibility() != View.VISIBLE) {
            return;
        }
        badge.animate().cancel();
        badge.animate().alpha(0f).setDuration(240L)
                .withEndAction(() -> {
                    if (badge.getAlpha() <= 0.05f) {
                        badge.setVisibility(View.GONE);
                        badge.setAlpha(1f);
                    }
                }).start();
    }

    private boolean acceptSkipPrompt() {
        if (!isSkipPromptVisible()) {
            return false;
        }
        Runnable accept = this.skipPromptAccept;
        hideSkipPrompt();
        if (accept != null) {
            accept.run();
        }
        return true;
    }

    private boolean handleSkipPromptKey(KeyEvent event) {
        if (!isSkipPromptVisible() || isControllerFullyVisible()) {
            return false;
        }
        int code = event.getKeyCode();
        boolean isConfirm = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
        if (isConfirm && (event.getFlags() & KeyEvent.FLAG_LONG_PRESS) == 0) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                return acceptSkipPrompt();
            }
            return event.getAction() == KeyEvent.ACTION_UP;
        }
        if (code == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_DOWN) {
            return dismissSkipPrompt();
        }
        return false;
    }

    private boolean handleHoldToSpeedKey(KeyEvent event) {
        int code = event.getKeyCode();
        if (code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_ENTER) {
            if (this.centerHoldPending) {
                this.centerHoldPending = false;
                this.pendingCenterDownEvent = null;
                this.holdKeyHandler.removeCallbacks(this.centerHoldTrigger);
            }
            if (code == KeyEvent.KEYCODE_BACK && this.tempSpeedController.isActive()) {
                releaseTempSpeed();
            }
            return false;
        }
        // RayNeo temple long-press is system-reserved; injected virtual temple taps (deviceId <= 0)
        // must never arm a 400ms hold-to-2x timer that fights with temple double-tap BACK.
        if (com.xx.blbl.platform.Presentation.isRayNeo(getContext()) && event.getDeviceId() <= 0) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (this.suppressCenterHoldUntilUp) {
                if (event.getRepeatCount() > 0) {
                    return true;
                }
                this.suppressCenterHoldUntilUp = false;
            }
            if (this.tempSpeedController.isActive()) {
                return true;
            }
            if (!canEngageTempSpeed()) {
                return false;
            }
            if (event.getRepeatCount() == 0 && !this.centerHoldPending) {
                this.centerHoldPending = true;
                this.pendingCenterDownEvent = KeyEvent.changeFlags(event, event.getFlags());
                this.holdKeyHandler.removeCallbacks(this.centerHoldTrigger);
                this.holdKeyHandler.postDelayed(this.centerHoldTrigger, 400L);
                return true;
            }
            if (this.centerHoldPending && event.getRepeatCount() > 0) {
                this.holdKeyHandler.removeCallbacks(this.centerHoldTrigger);
                engageTempSpeed();
                return true;
            }
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (this.suppressCenterHoldUntilUp) {
                this.suppressCenterHoldUntilUp = false;
                return true;
            }
            if (this.tempSpeedController.isActive()) {
                releaseTempSpeed(false);
                return true;
            }
            if (this.centerHoldPending) {
                KeyEvent downEvent = this.pendingCenterDownEvent != null ? this.pendingCenterDownEvent : event;
                this.centerHoldPending = false;
                this.pendingCenterDownEvent = null;
                this.holdKeyHandler.removeCallbacks(this.centerHoldTrigger);
                if (!event.isCanceled()) {
                    maybeShowController(true);
                    MyPlayerControlView ctrl = this.controller;
                    if (ctrl != null) {
                        ctrl.focusButtonByKeyDown(downEvent);
                    }
                }
                return true;
            }
        }
        return false;
    }

    private boolean canEngageTempSpeed() {
        return !this.liveMode
                && useController()
                && !isControllerFullyVisible()
                && this.player != null
                && !this.player.isPlayingAd()
                && this.player.isPlaying();
    }

    private void engageTempSpeed() {
        Player p = this.player;
        if (p == null || this.liveMode || p.isPlayingAd()) {
            return;
        }
        this.centerHoldPending = false;
        this.pendingCenterDownEvent = null;
        this.holdKeyHandler.removeCallbacks(this.centerHoldTrigger);
        float current = p.getPlaybackParameters().speed;
        float tempSpeed = this.tempSpeedController.engage(current);
        if (tempSpeed > 0f) {
            applyEffectivePlaySpeed(tempSpeed);
            if (this.tempSpeedPill != null) {
                this.tempSpeedPill.setText(getContext().getString(com.xx.blbl.R.string.temp_speed_pill, tempSpeed));
                this.tempSpeedPill.setVisibility(View.VISIBLE);
            }
        }
    }

    private void applyEffectivePlaySpeed(float speed) {
        Player p = this.player;
        if (p != null) {
            p.setPlaybackParameters(new PlaybackParameters(speed, p.getPlaybackParameters().pitch));
        }
        DanmakuPlayer dm = this.dmPlayer;
        if (dm != null) {
            dm.updatePlaySpeed(speed);
        }
    }

    public final void showHideSubtitleButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showHideSubtitleButton(z7);
        }
    }

    public final void showSettingButton(boolean z7) {
        MyPlayerControlView myPlayerControlView = this.controller;
        if (myPlayerControlView != null) {
            myPlayerControlView.showSettingButton(z7);
        }
    }

    public final void startDm() {
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer != null) {
            DanmakuConfig danmakuConfig = this.dmConfig;
            if (danmakuConfig != null) {
                danmakuPlayer.start(danmakuConfig);
            }
        }
    }

    public final void updateDmData(List<DanmakuItemData> dataList) {
        Intrinsics.checkNotNullParameter(dataList, "dataList");
        DanmakuPlayer danmakuPlayer = this.dmPlayer;
        if (danmakuPlayer != null) {
            danmakuPlayer.updateData(dataList);
        }
    }
}
