package com.xx.blbl.ui.view.exoplayer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.media3.common.C;
import androidx.media3.common.MediaLibraryInfo;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.util.Assertions;
import androidx.media3.common.util.Util;
import androidx.media3.ui.DefaultTimeBar;
import androidx.media3.ui.TimeBar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.model.live.LiveQuality;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.pbp.TimelineNode;
import com.xx.blbl.playback.skip.SkipSegment;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewController;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Formatter;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import kotlin.Lazy;
import kotlin.LazyKt;
import kotlin.LazyThreadSafetyMode;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.internal.DefaultConstructorMarker;
import kotlin.jvm.internal.Intrinsics;
import kotlin.jvm.internal.Reflection;
import org.koin.core.Koin;
import org.koin.core.component.KoinComponent;
import org.koin.core.context.GlobalContext;

/**
 * Player control surface for the TV build.
 *
 * <p>Fork of {@code androidx.media3.ui.PlayerControlView} that hosts the BBLL
 * specific buttons (episode, danmaku switch, live quality, related videos) and
 * delegates all bar animation to {@link MyPlayerControlViewLayoutManager}. The
 * settings popup is filled with an adapter supplied by the caller instead of
 * the Media3 {@code SettingsAdapter}.</p>
 */
/* JADX INFO: loaded from: classes.dex */
@SuppressLint({"UnsafeOptInUsageError"})
public final class MyPlayerControlView extends FrameLayout implements KoinComponent {
    public static final Companion Companion = new Companion(null);
    public static final int DEFAULT_REPEAT_TOGGLE_MODES = 0;
    public static final int DEFAULT_SHOW_TIMEOUT_MS = 5000;
    public static final int DEFAULT_TIME_BAR_MIN_UPDATE_INTERVAL_MS = 200;
    private static final int MAX_UPDATE_INTERVAL_MS = 1000;
    public static final int MAX_WINDOWS_FOR_MULTI_WINDOW_TIME_BAR = 100;
    private boolean attachedToWindow;
    private final float buttonAlphaDisabled;
    private final float buttonAlphaEnabled;
    private final View chooseEpisodeButton;
    private final View closeButton;
    private final ComponentListener componentListener;
    private final MyPlayerControlViewLayoutManager controlViewLayoutManager;
    private long currentWindowOffset;
    private final AppCompatImageView dmSwitchButton;
    private final TextView durationView;
    private final View fastForwardButton;
    private final StringBuilder formatBuilder;
    private final Formatter formatter;
    private final LiveQualitySelectionAdapter liveQualityAdapter;
    private final View liveSettingButton;
    private final ProgressBar loadingProgressBar;
    private final View moreButton;
    private boolean multiWindowTimeBar;
    private boolean needToHideBars;
    private final View nextButton;
    private OnDmEnableChangeImpl onDmEnableChangeImpl;
    private OnMenuShowImpl onMenuShowImpl;
    private OnVideoSettingChangeListener onVideoSettingChangeListener;
    private final View ownerInfoButton;
    private final Timeline.Period period;
    private final AppCompatImageView playPauseButton;
    private Player player;
    private final TextView positionView;
    private final View previousButton;
    private ProgressUpdateListener progressUpdateListener;
    private final View relatedButton;
    private final AppCompatImageView repeatButton;
    private int repeatModel;
    private int repeatToggleModes;
    private final View rewindButton;
    private boolean scrubbing;
    private final View settingsButton;
    private final RecyclerView settingsView;
    private final PopupWindow settingsWindow;
    private final int settingsWindowMargin;
    private final SeekPreviewController seekPreviewController;
    private final HighEnergyOverlayView highEnergyOverlay;
    private final ProgressBarChapterOverlayView progressChapterOverlay;
    private final TextView currentChapterPill;
    private final ChapterNodeCardView chapterNodeCard;
    private List<TimelineNode> timelineNodes = Collections.emptyList();
    private List<SkipSegment> skipSegments = Collections.emptyList();
    private OnTimelineNodeJumpListener timelineNodeJumpListener;
    private long lastKnownPositionMs;
    private boolean showMultiWindowTimeBar;
    private int showTimeoutMs;
    private final View subtitleButton;
    private final Lazy<com.xx.blbl.session.SessionState> tempManager$delegate;
    private final TextView textSubTitle;
    private final TextView textTitle;
    private final View viewTitle;
    private boolean titleHiddenForNodeCard;
    private DefaultTimeBar timeBar;
    private long timeBarDurationMs;
    private int timeBarMinUpdateIntervalMs;
    private final Runnable updateProgressAction;
    private final CopyOnWriteArrayList<VisibilityListener> visibilityListeners;
    private final Timeline.Window window;

    public static final class Companion {
        private Companion() {
        }

        public /* synthetic */ Companion(DefaultConstructorMarker dVar) {
            this();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public final boolean canShowMultiWindowTimeBar(Timeline timeline, Timeline.Window window) {
            if (timeline.getWindowCount() > MAX_WINDOWS_FOR_MULTI_WINDOW_TIME_BAR) {
                return false;
            }
            int windowCount = timeline.getWindowCount();
            for (int i4 = 0; i4 < windowCount; i4++) {
                if (timeline.getWindow(i4, window, 0L).durationUs == C.TIME_UNSET) {
                    return false;
                }
            }
            return true;
        }

        private final int getRepeatToggleModes(TypedArray typedArray, int i4) {
            return typedArray.getInt(19, i4);
        }

        /* JADX INFO: Access modifiers changed from: private */
        @SuppressLint({"InlinedApi"})
        public final boolean isHandledMediaKey(int i4) {
            return i4 == 90 || i4 == 89 || i4 == 85 || i4 == 79 || i4 == 126 || i4 == 127 || i4 == 87 || i4 == 88;
        }
    }

    public final class ComponentListener implements Player.Listener, TimeBar.OnScrubListener, View.OnClickListener, PopupWindow.OnDismissListener {
        public ComponentListener() {
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View view) {
            OnDmEnableChangeImpl onDmEnableChangeImpl;
            Intrinsics.checkNotNullParameter(view, "view");
            Player player = MyPlayerControlView.this.player;
            if (player == null) {
                return;
            }
            MyPlayerControlView.this.controlViewLayoutManager.resetHideCallbacks();
            if (MyPlayerControlView.this.fastForwardButton == view) {
                if (player.getPlaybackState() != Player.STATE_ENDED) {
                    player.seekForward();
                }
                return;
            }
            if (MyPlayerControlView.this.rewindButton == view) {
                player.seekBack();
                return;
            }
            if (MyPlayerControlView.this.playPauseButton == view) {
                MyPlayerControlView.this.dispatchPlayPause(player);
                return;
            }
            if (MyPlayerControlView.this.settingsButton == view) {
                OnMenuShowImpl onMenuShowImpl = MyPlayerControlView.this.getOnMenuShowImpl();
                if (onMenuShowImpl != null) {
                    onMenuShowImpl.onShowHide(true);
                    return;
                }
                return;
            }
            if (MyPlayerControlView.this.chooseEpisodeButton == view) {
                OnVideoSettingChangeListener onVideoSettingChangeListener = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener != null) {
                    onVideoSettingChangeListener.onButtonClick(0);
                    return;
                }
                return;
            }
            if (MyPlayerControlView.this.ownerInfoButton == view) {
                OnVideoSettingChangeListener onVideoSettingChangeListener2 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener2 != null) {
                    onVideoSettingChangeListener2.onButtonClick(1);
                    return;
                }
                return;
            }
            if (MyPlayerControlView.this.moreButton == view) {
                OnVideoSettingChangeListener onVideoSettingChangeListener3 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener3 != null) {
                    onVideoSettingChangeListener3.onButtonClick(2);
                    return;
                }
                return;
            }
            if (MyPlayerControlView.this.relatedButton == view) {
                OnVideoSettingChangeListener onVideoSettingChangeListener4 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener4 != null) {
                    onVideoSettingChangeListener4.onButtonClick(3);
                    return;
                }
                return;
            }
            if (Intrinsics.areEqual(MyPlayerControlView.this.closeButton, view)) {
                OnVideoSettingChangeListener onVideoSettingChangeListener5 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener5 != null) {
                    onVideoSettingChangeListener5.onButtonClick(4);
                    return;
                }
                return;
            }
            if (Intrinsics.areEqual(MyPlayerControlView.this.repeatButton, view)) {
                MyPlayerControlView myPlayerControlView = MyPlayerControlView.this;
                myPlayerControlView.repeatModel = myPlayerControlView.repeatModel == 0 ? 1 : 0;
                player.setRepeatMode(MyPlayerControlView.this.repeatModel);
                MyPlayerControlView.this.repeatButton.setImageResource(MyPlayerControlView.this.repeatModel == 1 ? com.xx.blbl.R.drawable.icon_loop_one_play : com.xx.blbl.R.drawable.icon_order_all_play);
                return;
            }
            if (Intrinsics.areEqual(MyPlayerControlView.this.liveSettingButton, view)) {
                MyPlayerControlView.this.controlViewLayoutManager.removeHideCallbacks();
                OnVideoSettingChangeListener liveListener = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (liveListener != null) {
                    liveListener.onLiveOptionsClick();
                    return;
                }
                MyPlayerControlView myPlayerControlView2 = MyPlayerControlView.this;
                myPlayerControlView2.displaySettingsWindow(myPlayerControlView2.liveQualityAdapter);
                return;
            }
            if (Intrinsics.areEqual(MyPlayerControlView.this.textTitle, view)) {
                OnVideoSettingChangeListener onVideoSettingChangeListener6 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener6 != null) {
                    onVideoSettingChangeListener6.onButtonClick(-1);
                    return;
                }
                return;
            }
            if (Intrinsics.areEqual(MyPlayerControlView.this.previousButton, view)) {
                OnVideoSettingChangeListener onVideoSettingChangeListener7 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener7 != null) {
                    onVideoSettingChangeListener7.onPrevious();
                    return;
                }
                return;
            }
            if (Intrinsics.areEqual(MyPlayerControlView.this.nextButton, view)) {
                OnVideoSettingChangeListener onVideoSettingChangeListener8 = MyPlayerControlView.this.onVideoSettingChangeListener;
                if (onVideoSettingChangeListener8 != null) {
                    onVideoSettingChangeListener8.onNext();
                    return;
                }
                return;
            }
            if (!Intrinsics.areEqual(MyPlayerControlView.this.dmSwitchButton, view) || (onDmEnableChangeImpl = MyPlayerControlView.this.getOnDmEnableChangeImpl()) == null) {
                return;
            }
            onDmEnableChangeImpl.onEnable();
        }

        @Override // android.widget.PopupWindow.OnDismissListener
        public void onDismiss() {
            if (MyPlayerControlView.this.needToHideBars) {
                MyPlayerControlView.this.controlViewLayoutManager.resetHideCallbacks();
            }
        }

        @Override // androidx.media3.common.Player.Listener
        public void onEvents(Player player, Player.Events events) {
            Intrinsics.checkNotNullParameter(player, "player");
            Intrinsics.checkNotNullParameter(events, "events");
            if (events.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED)) {
                MyPlayerControlView.this.updatePlayPauseButton();
            }
            if (events.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_IS_PLAYING_CHANGED)) {
                MyPlayerControlView.this.updateProgress();
            }
            if (events.containsAny(Player.EVENT_REPEAT_MODE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SEEK_BACK_INCREMENT_CHANGED, Player.EVENT_SEEK_FORWARD_INCREMENT_CHANGED, Player.EVENT_AVAILABLE_COMMANDS_CHANGED)) {
                MyPlayerControlView.this.updateNavigation();
            }
            if (events.containsAny(Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_TIMELINE_CHANGED)) {
                MyPlayerControlView.this.updateTimeline();
            }
            if (events.containsAny(Player.EVENT_PLAYBACK_PARAMETERS_CHANGED)) {
                MyPlayerControlView.this.updatePlaybackSpeedList();
            }
            if (!events.containsAny(Player.EVENT_IS_LOADING_CHANGED) || MyPlayerControlView.this.loadingProgressBar == null) {
                return;
            }
            MyPlayerControlView.this.loadingProgressBar.setVisibility(player.isLoading() ? 0 : 8);
        }

        @Override // androidx.media3.ui.TimeBar.OnScrubListener
        public void onScrubMove(TimeBar timeBar, long j7) {
            Intrinsics.checkNotNullParameter(timeBar, "timeBar");
            if (MyPlayerControlView.this.positionView != null) {
                MyPlayerControlView.this.positionView.setText(Util.getStringForTime(MyPlayerControlView.this.formatBuilder, MyPlayerControlView.this.formatter, j7));
            }
            MyPlayerControlView.this.lastKnownPositionMs = j7;
            if (MyPlayerControlView.this.highEnergyOverlay != null) {
                MyPlayerControlView.this.highEnergyOverlay.setCurrentPositionMs(j7);
            }
            MyPlayerControlView.this.updateCurrentChapterPill(j7);
            MyPlayerControlView.this.seekPreviewController.onScrubMove(MyPlayerControlView.this.timeBar, j7, MyPlayerControlView.this.timeBarDurationMs);
        }

        @Override // androidx.media3.ui.TimeBar.OnScrubListener
        public void onScrubStart(TimeBar timeBar, long j7) {
            Intrinsics.checkNotNullParameter(timeBar, "timeBar");
            MyPlayerControlView.this.scrubbing = true;
            MyPlayerControlView.this.lastKnownPositionMs = j7;
            if (MyPlayerControlView.this.positionView != null) {
                MyPlayerControlView.this.positionView.setText(Util.getStringForTime(MyPlayerControlView.this.formatBuilder, MyPlayerControlView.this.formatter, j7));
            }
            if (MyPlayerControlView.this.highEnergyOverlay != null) {
                MyPlayerControlView.this.highEnergyOverlay.setCurrentPositionMs(j7);
            }
            MyPlayerControlView.this.refreshTimelineRailState();
            MyPlayerControlView.this.controlViewLayoutManager.removeHideCallbacks();
            MyPlayerControlView.this.controlViewLayoutManager.hideInfoOnlyLeftTimeBar();
            MyPlayerControlView.this.seekPreviewController.onScrubStart(MyPlayerControlView.this.timeBar, j7, MyPlayerControlView.this.timeBarDurationMs);
        }

        @Override // androidx.media3.ui.TimeBar.OnScrubListener
        public void onScrubStop(TimeBar timeBar, long j7, boolean z7) {
            Intrinsics.checkNotNullParameter(timeBar, "timeBar");
            MyPlayerControlView.this.scrubbing = false;
            if (!z7 && MyPlayerControlView.this.player != null) {
                MyPlayerControlView myPlayerControlView = MyPlayerControlView.this;
                Player player = myPlayerControlView.player;
                Intrinsics.checkNotNull(player);
                myPlayerControlView.seekToTimeBarPosition(player, j7);
            }
            MyPlayerControlView.this.controlViewLayoutManager.resetHideCallbacks();
            MyPlayerControlView.this.controlViewLayoutManager.showInfoAfterEndFF();
            MyPlayerControlView.this.seekPreviewController.onScrubStop();
            MyPlayerControlView.this.refreshTimelineRailState();
        }

    }

    /**
     * Adapter behind the live-quality popup. The three qualities are fixed, so the
     * adapter owns its own list and only tracks the checked position.
     */
    public final class LiveQualitySelectionAdapter extends RecyclerView.Adapter<SubSettingViewHolder> {
        private final List<LiveQuality> qualities = new ArrayList<>(Arrays.asList(LiveQuality.Fluent, LiveQuality.StandardDefinition, LiveQuality.HighDefinition));
        private int checkPosition = 2;

        public LiveQualitySelectionAdapter() {
        }

        /* JADX INFO: Access modifiers changed from: private */
        private final void onBindViewHolder$lambda$0(SubSettingViewHolder holder, MyPlayerControlView this$1, View view) {
            Intrinsics.checkNotNullParameter(holder, "$holder");
            Intrinsics.checkNotNullParameter(this$1, "this$1");
            this.checkPosition = holder.getBindingAdapterPosition();
            this.notifyDataSetChanged();
            OnVideoSettingChangeListener onVideoSettingChangeListener = this$1.onVideoSettingChangeListener;
            if (onVideoSettingChangeListener != null) {
                onVideoSettingChangeListener.onLiveQualityChange(this.checkPosition);
            }
        }

        @Override // androidx.recyclerview.widget.RecyclerView.Adapter
        public int getItemCount() {
            return this.qualities.size();
        }

        @Override // androidx.recyclerview.widget.RecyclerView.Adapter
        public void onBindViewHolder(final SubSettingViewHolder holder, int i4) {
            Presentation.bound(holder.itemView);
            Intrinsics.checkNotNullParameter(holder, "holder");
            holder.textView.setText(this.qualities.get(holder.getBindingAdapterPosition()).getShowName());
            holder.checkView.setVisibility(holder.getBindingAdapterPosition() == this.checkPosition ? 0 : 4);
            final MyPlayerControlView myPlayerControlView = MyPlayerControlView.this;
            holder.itemView.setOnClickListener(new View.OnClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.b
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    LiveQualitySelectionAdapter.this.onBindViewHolder$lambda$0(holder, myPlayerControlView, view);
                }
            });
        }

        @Override // androidx.recyclerview.widget.RecyclerView.Adapter
        public SubSettingViewHolder onCreateViewHolder(ViewGroup parent, int i4) {
            Intrinsics.checkNotNullParameter(parent, "parent");
            return new SubSettingViewHolder(LayoutInflater.from(MyPlayerControlView.this.getContext()).inflate(com.xx.blbl.R.layout.exo_styled_sub_settings_list_item, parent, false));
        }

        public final void select(LiveQuality quality) {
            Intrinsics.checkNotNullParameter(quality, "quality");
            int size = this.qualities.size();
            for (int i4 = 0; i4 < size; i4++) {
                if (this.qualities.get(i4) == quality) {
                    this.checkPosition = i4;
                    break;
                }
            }
            notifyDataSetChanged();
        }
    }

    public interface ProgressUpdateListener {
        void onProgressUpdate(long j7, long j8);
    }

    public interface VisibilityListener {
        void onVisibilityChange(int i4);
    }

    static {
        MediaLibraryInfo.registerModule("goog.exo.ui");
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public MyPlayerControlView(Context context) {
        this(context, null, 0, null, 14, null);
        Intrinsics.checkNotNullParameter(context, "context");
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public MyPlayerControlView(Context context, AttributeSet attributeSet) {
        this(context, attributeSet, 0, null, 12, null);
        Intrinsics.checkNotNullParameter(context, "context");
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public MyPlayerControlView(Context context, AttributeSet attributeSet, int i4) {
        this(context, attributeSet, i4, null, 8, null);
        Intrinsics.checkNotNullParameter(context, "context");
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public MyPlayerControlView(Context context, AttributeSet attributeSet, int i4, AttributeSet attributeSet2) {
        super(context, attributeSet, i4);
        Intrinsics.checkNotNullParameter(context, "context");
        LazyThreadSafetyMode lazyThreadSafetyMode = LazyThreadSafetyMode.SYNCHRONIZED;
        this.tempManager$delegate = LazyKt.lazy(lazyThreadSafetyMode, new Function0<com.xx.blbl.session.SessionState>() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerControlView$special$$inlined$inject$default$1
            @Override // kotlin.jvm.functions.Function0
            public final com.xx.blbl.session.SessionState invoke() {
                return getKoin().get(Reflection.getOrCreateKotlinClass(com.xx.blbl.session.SessionState.class), null, null);
            }
        });
        this.showTimeoutMs = DEFAULT_SHOW_TIMEOUT_MS;
        this.repeatToggleModes = 0;
        this.timeBarMinUpdateIntervalMs = DEFAULT_TIME_BAR_MIN_UPDATE_INTERVAL_MS;
        LayoutInflater.from(context).inflate(com.xx.blbl.R.layout.my_player_control_view, this);
        setDescendantFocusability(262144);
        ComponentListener componentListener = new ComponentListener();
        this.componentListener = componentListener;
        this.visibilityListeners = new CopyOnWriteArrayList<>();
        this.period = new Timeline.Period();
        this.window = new Timeline.Window();
        StringBuilder sb = new StringBuilder();
        this.formatBuilder = sb;
        this.formatter = new Formatter(sb, Locale.getDefault());
        this.updateProgressAction = this::updateProgress;
        this.seekPreviewController = new SeekPreviewController(this);
        this.durationView = (TextView) findViewById(com.xx.blbl.R.id.exo_duration);
        this.positionView = (TextView) findViewById(com.xx.blbl.R.id.exo_position);
        View viewFindViewById = findViewById(com.xx.blbl.R.id.exo_settings);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        this.settingsButton = viewFindViewById;
        viewFindViewById.setOnClickListener(componentListener);
        this.highEnergyOverlay = (HighEnergyOverlayView) findViewById(com.xx.blbl.R.id.view_high_energy);
        this.progressChapterOverlay = (ProgressBarChapterOverlayView) findViewById(com.xx.blbl.R.id.view_progress_chapters);
        this.currentChapterPill = (TextView) findViewById(com.xx.blbl.R.id.text_current_chapter);
        if (this.currentChapterPill != null) {
            float density = getResources().getDisplayMetrics().density;
            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setColor(0xC8141926);
            pillBg.setCornerRadius(14f * density);
            pillBg.setStroke(Math.max(1, Math.round(density)), 0x45FFFFFF);
            this.currentChapterPill.setBackground(pillBg);
        }
        this.chapterNodeCard = new ChapterNodeCardView(context);
        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.gravity = Gravity.TOP | Gravity.START;
        addView(this.chapterNodeCard, cardParams);
        this.seekPreviewController.setTopAnchorView(this.highEnergyOverlay);

        DefaultTimeBar defaultTimeBar = (DefaultTimeBar) findViewById(com.xx.blbl.R.id.exo_progress);
        this.timeBar = defaultTimeBar;
        syncTrackHorizontalInsets();
        if (defaultTimeBar != null) {
            defaultTimeBar.addListener(componentListener);
            defaultTimeBar.setOnFocusChangeListener((v, hasFocus) -> refreshTimelineRailState());
        }
        if (this.highEnergyOverlay != null) {
            this.highEnergyOverlay.setOnFocusChangeListener((v, hasFocus) -> {
                refreshTimelineRailState();
                if (hasFocus) {
                    resetControllerHideCallbacks();
                }
            });
            this.highEnergyOverlay.setOnNodeInteractionListener(new HighEnergyOverlayView.OnNodeInteractionListener() {
                @Override
                public void onNodeHighlighted(TimelineNode node, int index, int total, float anchorXInOverlay) {
                    MyPlayerControlView.this.resetControllerHideCallbacks();
                    MyPlayerControlView.this.showChapterNodeCard(node, index, total, anchorXInOverlay);
                }

                @Override
                public void onNodeActivated(TimelineNode node) {
                    MyPlayerControlView.this.resetControllerHideCallbacks();
                    if (node == null) {
                        return;
                    }
                    long targetMs = node.getTimestampMs();
                    MyPlayerControlView.this.lastKnownPositionMs = targetMs;
                    if (MyPlayerControlView.this.timeBar != null) {
                        MyPlayerControlView.this.timeBar.setPosition(targetMs);
                    }
                    if (MyPlayerControlView.this.positionView != null) {
                        MyPlayerControlView.this.positionView.setText(Util.getStringForTime(
                                MyPlayerControlView.this.formatBuilder,
                                MyPlayerControlView.this.formatter,
                                targetMs));
                    }
                    if (MyPlayerControlView.this.highEnergyOverlay != null) {
                        MyPlayerControlView.this.highEnergyOverlay.setCurrentPositionMs(targetMs);
                    }
                    MyPlayerControlView.this.updateCurrentChapterPill(targetMs);
                    OnTimelineNodeJumpListener listener = MyPlayerControlView.this.timelineNodeJumpListener;
                    if (listener != null) {
                        listener.onJumpToNode(targetMs);
                    } else if (MyPlayerControlView.this.player != null) {
                        MyPlayerControlView.this.seekToTimeBarPosition(MyPlayerControlView.this.player, targetMs);
                    }
                }

                @Override
                public void onNodeRailExited() {
                    MyPlayerControlView.this.hideChapterNodeCard();
                    if (MyPlayerControlView.this.highEnergyOverlay != null
                            && MyPlayerControlView.this.highEnergyOverlay.isFocused()
                            && MyPlayerControlView.this.timeBar != null) {
                        MyPlayerControlView.this.timeBar.requestFocus();
                    }
                    MyPlayerControlView.this.refreshTimelineRailState();
                }
            });
        }
        DefaultTimeBar defaultTimeBar2 = this.timeBar;
        if (defaultTimeBar2 != null) {
            defaultTimeBar2.setKeyCountIncrement(60);
        }
        AppCompatImageView appCompatImageView = (AppCompatImageView) findViewById(com.xx.blbl.R.id.button_play);
        this.playPauseButton = appCompatImageView;
        if (appCompatImageView != null) {
            appCompatImageView.setOnClickListener(componentListener);
        }
        float f7 = 100;
        this.buttonAlphaEnabled = getResources().getInteger(com.xx.blbl.R.integer.exo_media_button_opacity_percentage_enabled) / f7;
        this.buttonAlphaDisabled = getResources().getInteger(com.xx.blbl.R.integer.exo_media_button_opacity_percentage_disabled) / f7;
        MyPlayerControlViewLayoutManager myPlayerControlViewLayoutManager = new MyPlayerControlViewLayoutManager(this);
        this.controlViewLayoutManager = myPlayerControlViewLayoutManager;
        myPlayerControlViewLayoutManager.setAnimationEnabled(true);
        this.settingsWindowMargin = Math.round(getResources().getDimension(com.xx.blbl.R.dimen.px430));
        View viewInflate = LayoutInflater.from(context).inflate(com.xx.blbl.R.layout.exo_styled_settings_list, (ViewGroup) null);
        Intrinsics.checkExpressionValueIsNotNull(viewInflate, "null cannot be cast to non-null type androidx.recyclerview.widget.RecyclerView");
        RecyclerView recyclerView = (RecyclerView) viewInflate;
        this.settingsView = recyclerView;
        getContext();
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext(), 1, false));
        PopupWindow popupWindow = Presentation.popup((View) recyclerView, -2, -2, true);
        this.settingsWindow = popupWindow;
        if (Util.SDK_INT < 23) {
            popupWindow.setBackgroundDrawable(new ColorDrawable(0));
        }
        popupWindow.setOnDismissListener(componentListener);
        this.needToHideBars = true;
        myPlayerControlViewLayoutManager.setShowButton((ViewGroup) findViewById(com.xx.blbl.R.id.exo_bottom_bar), true);
        addOnLayoutChangeListener(new ControlViewLayoutChangeDispatcher(this, 0));
        this.viewTitle = findViewById(com.xx.blbl.R.id.view_title);
        View viewFindViewById2 = findViewById(com.xx.blbl.R.id.text_title);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        TextView textView = (TextView) viewFindViewById2;
        this.textTitle = textView;
        if (!getTempManager().simpleKeyPress) {
            textView.setOnClickListener(componentListener);
        }
        View viewFindViewById3 = findViewById(com.xx.blbl.R.id.text_sub_title);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById3, "findViewById(...)");
        this.textSubTitle = (TextView) viewFindViewById3;
        this.loadingProgressBar = (ProgressBar) findViewById(com.xx.blbl.R.id.loading_progress_bar);
        this.liveQualityAdapter = new LiveQualitySelectionAdapter();
        View viewFindViewById4 = findViewById(com.xx.blbl.R.id.button_choose_episode);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById4, "findViewById(...)");
        this.chooseEpisodeButton = viewFindViewById4;
        viewFindViewById4.setOnClickListener(componentListener);
        View viewFindViewById5 = findViewById(com.xx.blbl.R.id.button_up_info);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById5, "findViewById(...)");
        this.ownerInfoButton = viewFindViewById5;
        viewFindViewById5.setOnClickListener(componentListener);
        View viewFindViewById6 = findViewById(com.xx.blbl.R.id.button_more);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById6, "findViewById(...)");
        this.moreButton = viewFindViewById6;
        viewFindViewById6.setOnClickListener(componentListener);
        View viewFindViewById7 = findViewById(com.xx.blbl.R.id.button_related);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById7, "findViewById(...)");
        this.relatedButton = viewFindViewById7;
        viewFindViewById7.setOnClickListener(componentListener);
        View viewFindViewById8 = findViewById(com.xx.blbl.R.id.button_close);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById8, "findViewById(...)");
        this.closeButton = viewFindViewById8;
        viewFindViewById8.setOnClickListener(componentListener);
        View viewFindViewById9 = findViewById(com.xx.blbl.R.id.button_subtitle);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById9, "findViewById(...)");
        this.subtitleButton = viewFindViewById9;
        viewFindViewById9.setOnClickListener(componentListener);
        if (appCompatImageView != null) {
            appCompatImageView.requestFocus();
        }
        View viewFindViewById10 = findViewById(com.xx.blbl.R.id.button_fast_forward);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById10, "findViewById(...)");
        this.fastForwardButton = viewFindViewById10;
        viewFindViewById10.setOnClickListener(componentListener);
        View viewFindViewById11 = findViewById(com.xx.blbl.R.id.button_rewind);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById11, "findViewById(...)");
        this.rewindButton = viewFindViewById11;
        viewFindViewById11.setOnClickListener(componentListener);
        View viewFindViewById12 = findViewById(com.xx.blbl.R.id.button_repeat);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById12, "findViewById(...)");
        AppCompatImageView appCompatImageView2 = (AppCompatImageView) viewFindViewById12;
        this.repeatButton = appCompatImageView2;
        appCompatImageView2.setOnClickListener(componentListener);
        View viewFindViewById13 = findViewById(com.xx.blbl.R.id.button_live_settings);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById13, "findViewById(...)");
        this.liveSettingButton = viewFindViewById13;
        viewFindViewById13.setOnClickListener(componentListener);
        View viewFindViewById14 = findViewById(com.xx.blbl.R.id.button_previous);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById14, "findViewById(...)");
        this.previousButton = viewFindViewById14;
        viewFindViewById14.setOnClickListener(componentListener);
        View viewFindViewById15 = findViewById(com.xx.blbl.R.id.button_next);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById15, "findViewById(...)");
        this.nextButton = viewFindViewById15;
        viewFindViewById15.setOnClickListener(componentListener);
        View viewFindViewById16 = findViewById(com.xx.blbl.R.id.button_dm_switch);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById16, "findViewById(...)");
        AppCompatImageView appCompatImageView3 = (AppCompatImageView) viewFindViewById16;
        this.dmSwitchButton = appCompatImageView3;
        appCompatImageView3.setOnClickListener(componentListener);
    }

    /* JADX WARN: Illegal instructions before constructor call */
    public /* synthetic */ MyPlayerControlView(Context context, AttributeSet attributeSet, int i4, AttributeSet attributeSet2, int i7, DefaultConstructorMarker dVar) {
        this(context, (i7 & 2) != 0 ? null : attributeSet, (i7 & 4) != 0 ? 0 : i4, (i7 & 8) != 0 ? attributeSet : attributeSet2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$0(MyPlayerControlView this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        this$0.updateProgress();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void _init_$lambda$1(MyPlayerControlView this$0, View v2, int i4, int i7, int i8, int i9, int i10, int i11, int i12, int i13) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        Intrinsics.checkNotNullParameter(v2, "v");
        this$0.onLayoutChange(v2, i4, i7, i8, i9, i10, i11, i12, i13);
    }

    private final void dispatchPause(Player player) {
        player.pause();
    }

    private final void dispatchPlay(Player player) {
        if (this.onUserPlayListener != null) {
            this.onUserPlayListener.run();
        }
        int playbackState = player.getPlaybackState();
        if (playbackState == Player.STATE_IDLE) {
            player.prepare();
        } else if (playbackState == Player.STATE_ENDED) {
            seekTo(player, player.getCurrentMediaItemIndex(), C.TIME_UNSET);
        }
        player.play();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void dispatchPlayPause(Player player) {
        int playbackState = player.getPlaybackState();
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED || !player.getPlayWhenReady()) {
            dispatchPlay(player);
        } else {
            dispatchPause(player);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void displaySettingsWindow(RecyclerView.Adapter<?> adapter) {
        this.settingsView.setAdapter(adapter);
        updateSettingsWindowSize();
        this.needToHideBars = false;
        this.settingsWindow.dismiss();
        this.needToHideBars = true;
        this.settingsWindow.showAsDropDown(this, this.settingsWindowMargin, -this.settingsWindow.getHeight());
    }

    private final com.xx.blbl.session.SessionState getTempManager() {
        return this.tempManager$delegate.getValue();
    }

    private final void onLayoutChange(View view, int i4, int i7, int i8, int i9, int i10, int i11, int i12, int i13) {
        int i14 = i9 - i7;
        int i15 = i13 - i11;
        if (!(i8 - i4 == i12 - i10 && i14 == i15) && this.settingsWindow.isShowing()) {
            updateSettingsWindowSize();
            this.settingsWindow.update(view, (getWidth() - this.settingsWindow.getWidth()) - this.settingsWindowMargin, (-this.settingsWindow.getHeight()) - this.settingsWindowMargin, -1, -1);
        }
    }

    private final void seekTo(Player player, int mediaItemIndex, long positionMs) {
        player.seekTo(mediaItemIndex, positionMs);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void seekToTimeBarPosition(Player player, long positionMs) {
        int windowIndex;
        Timeline timeline = player.getCurrentTimeline();
        Intrinsics.checkNotNullExpressionValue(timeline, "getCurrentTimeline(...)");
        if (this.multiWindowTimeBar && !timeline.isEmpty()) {
            int windowCount = timeline.getWindowCount();
            windowIndex = 0;
            while (true) {
                long windowDurationMs = Util.usToMs(timeline.getWindow(windowIndex, this.window, 0L).durationUs);
                if (positionMs < windowDurationMs) {
                    break;
                }
                if (windowIndex == windowCount - 1) {
                    positionMs = windowDurationMs;
                    break;
                } else {
                    positionMs -= windowDurationMs;
                    windowIndex++;
                }
            }
        } else {
            windowIndex = player.getCurrentMediaItemIndex();
        }
        seekTo(player, windowIndex, positionMs);
        updateProgress();
    }

    private final void setPlaybackSpeed(float speed) {
        Player player = this.player;
        if (player == null) {
            return;
        }
        Intrinsics.checkNotNull(player);
        player.setPlaybackParameters(new PlaybackParameters(speed, player.getPlaybackParameters().pitch));
    }

    private final boolean shouldShowPauseButton() {
        Player player = this.player;
        if (player != null) {
            Intrinsics.checkNotNull(player);
            if (player.getPlaybackState() != Player.STATE_ENDED) {
                Player player2 = this.player;
                Intrinsics.checkNotNull(player2);
                if (player2.getPlaybackState() != Player.STATE_IDLE) {
                    Player player3 = this.player;
                    Intrinsics.checkNotNull(player3);
                    if (player3.getPlayWhenReady()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private final void updateButton(boolean enabled, View view) {
        if (view == null) {
            return;
        }
        view.setEnabled(enabled);
        view.setAlpha(enabled ? this.buttonAlphaEnabled : this.buttonAlphaDisabled);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateNavigation() {
        boolean enableSeeking;
        if (isVisible() && this.attachedToWindow) {
            Player player = this.player;
            if (player != null) {
                Intrinsics.checkNotNull(player);
                enableSeeking = player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM);
            } else {
                enableSeeking = false;
            }
            DefaultTimeBar defaultTimeBar = this.timeBar;
            if (defaultTimeBar == null) {
                return;
            }
            defaultTimeBar.setEnabled(enableSeeking);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updatePlayPauseButton() {
        if (isVisible() && this.attachedToWindow && this.playPauseButton != null) {
            if (shouldShowPauseButton()) {
                AppCompatImageView appCompatImageView = this.playPauseButton;
                Resources resources = getResources();
                appCompatImageView.setImageDrawable(resources.getDrawable(com.xx.blbl.R.drawable.icon_pause, null));
                this.playPauseButton.setContentDescription(getResources().getString(com.xx.blbl.R.string.pause));
                return;
            }
            AppCompatImageView appCompatImageView2 = this.playPauseButton;
            Resources resources2 = getResources();
            appCompatImageView2.setImageDrawable(resources2.getDrawable(com.xx.blbl.R.drawable.icon_play, null));
            this.playPauseButton.setContentDescription(getResources().getString(com.xx.blbl.R.string.play));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updatePlaybackSpeedList() {
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateProgress() {
        Player player = this.player;
        long position = 0;
        long bufferedPosition = 0;
        if (player != null) {
            position = this.currentWindowOffset + player.getContentPosition();
            bufferedPosition = this.currentWindowOffset + player.getContentBufferedPosition();
        }
        ProgressUpdateListener progressUpdateListener = this.progressUpdateListener;
        if (progressUpdateListener != null) {
            progressUpdateListener.onProgressUpdate(position, bufferedPosition);
        }
        if (isVisible() && this.attachedToWindow) {
            TextView textView = this.positionView;
            if (textView != null && !this.scrubbing) {
                textView.setText(Util.getStringForTime(this.formatBuilder, this.formatter, position));
            }
            if (!this.scrubbing) {
                this.lastKnownPositionMs = position;
                if (this.highEnergyOverlay != null) {
                    this.highEnergyOverlay.setCurrentPositionMs(position);
                }
                updateCurrentChapterPill(position);
            }
            DefaultTimeBar defaultTimeBar = this.timeBar;
            if (defaultTimeBar != null) {
                defaultTimeBar.setPosition(position);
            }
            DefaultTimeBar defaultTimeBar2 = this.timeBar;
            if (defaultTimeBar2 != null) {
                defaultTimeBar2.setBufferedPosition(bufferedPosition);
            }
            removeCallbacks(this.updateProgressAction);
            int playbackState = player != null ? player.getPlaybackState() : Player.STATE_IDLE;
            if (player == null || !player.isPlaying()) {
                if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                    return;
                }
                postDelayed(this.updateProgressAction, MAX_UPDATE_INTERVAL_MS);
                return;
            }
            DefaultTimeBar defaultTimeBar3 = this.timeBar;
            long mediaTimeDelayMs = Math.min(defaultTimeBar3 != null ? defaultTimeBar3.getPreferredUpdateDelay() : MAX_UPDATE_INTERVAL_MS, MAX_UPDATE_INTERVAL_MS - (position % MAX_UPDATE_INTERVAL_MS));
            float playbackSpeed = player.getPlaybackParameters().speed;
            postDelayed(this.updateProgressAction, Util.constrainValue(playbackSpeed > 0.0f ? (long) (mediaTimeDelayMs / playbackSpeed) : MAX_UPDATE_INTERVAL_MS, this.timeBarMinUpdateIntervalMs, MAX_UPDATE_INTERVAL_MS));
        }
    }

    private final void updateSettingsWindowSize() {
        this.settingsView.measure(0, 0);
        int width = getWidth();
        int measuredWidth = this.settingsView.getMeasuredWidth();
        if (width > measuredWidth) {
            width = measuredWidth;
        }
        this.settingsWindow.setWidth(width);
        int height = getHeight();
        int measuredHeight = this.settingsView.getMeasuredHeight();
        if (height > measuredHeight) {
            height = measuredHeight;
        }
        this.settingsWindow.setHeight(height);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:10:0x0023  */
    public final void updateTimeline() {
        boolean multiWindow;
        Player player = this.player;
        if (player == null) {
            return;
        }
        if (this.showMultiWindowTimeBar) {
            Companion companion = Companion;
            Timeline timeline = player.getCurrentTimeline();
            Intrinsics.checkNotNullExpressionValue(timeline, "getCurrentTimeline(...)");
            multiWindow = companion.canShowMultiWindowTimeBar(timeline, this.window);
        } else {
            multiWindow = false;
        }
        this.multiWindowTimeBar = multiWindow;
        long windowDurationMs = 0;
        this.currentWindowOffset = 0L;
        Timeline timeline2 = player.getCurrentTimeline();
        Intrinsics.checkNotNullExpressionValue(timeline2, "getCurrentTimeline(...)");
        if (!timeline2.isEmpty()) {
            int currentIndex = player.getCurrentMediaItemIndex();
            int firstWindowIndex = this.multiWindowTimeBar ? 0 : currentIndex;
            int lastWindowIndex = this.multiWindowTimeBar ? timeline2.getWindowCount() - 1 : currentIndex;
            if (firstWindowIndex <= lastWindowIndex) {
                for (int i4 = firstWindowIndex; i4 <= lastWindowIndex; i4++) {
                    if (i4 == currentIndex) {
                        this.currentWindowOffset = Util.usToMs(windowDurationMs);
                    }
                    timeline2.getWindow(i4, this.window);
                    Timeline.Window window = this.window;
                    if (window.durationUs == C.TIME_UNSET) {
                        Assertions.checkState(!this.multiWindowTimeBar);
                        break;
                    }
                    int firstPeriodIndex = window.firstPeriodIndex;
                    int lastPeriodIndex = window.lastPeriodIndex;
                    if (firstPeriodIndex <= lastPeriodIndex) {
                        for (int i7 = firstPeriodIndex; i7 <= lastPeriodIndex; i7++) {
                            timeline2.getPeriod(i7, this.period, false);
                            int adGroupCount = this.period.getAdGroupCount();
                            for (int i9 = 0; i9 < adGroupCount; i9++) {
                                this.period.getAdGroupTimeUs(i9);
                            }
                            if (i7 == lastPeriodIndex) {
                                break;
                            }
                        }
                    }
                    windowDurationMs += window.durationUs;
                }
            }
        }
        long durationMs = Util.usToMs(windowDurationMs);
        TextView textView = this.durationView;
        if (textView != null) {
            textView.setText(Util.getStringForTime(this.formatBuilder, this.formatter, durationMs));
        }
        DefaultTimeBar defaultTimeBar = this.timeBar;
        if (defaultTimeBar != null) {
            defaultTimeBar.setDuration(durationMs);
        }
        this.timeBarDurationMs = durationMs;
        syncTimelineDuration(durationMs);
        updateProgress();
    }

    public final void addVisibilityListener(VisibilityListener listener) {
        Intrinsics.checkNotNullParameter(listener, "listener");
        this.visibilityListeners.add(listener);
    }

    public final void clearVideoSettingChangeListener() {
        this.onVideoSettingChangeListener = null;
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchKeyEvent(KeyEvent event) {
        Intrinsics.checkNotNullParameter(event, "event");
        return dispatchMediaKeyEvent(event) || super.dispatchKeyEvent(event);
    }

    public final boolean dispatchMediaKeyEvent(KeyEvent event) {
        Intrinsics.checkNotNullParameter(event, "event");
        int keyCode = event.getKeyCode();
        Player player = this.player;
        if (player == null || !Companion.isHandledMediaKey(keyCode)) {
            return false;
        }
        if (event.getAction() != 0) {
            return true;
        }
        if (keyCode == 90) {
            if (player.getPlaybackState() == Player.STATE_ENDED) {
                return true;
            }
            player.seekForward();
            return true;
        }
        if (keyCode == 89) {
            player.seekBack();
            return true;
        }
        if (event.getRepeatCount() != 0) {
            return true;
        }
        if (keyCode == 79 || keyCode == 85) {
            dispatchPlayPause(player);
            return true;
        }
        if (keyCode == 87) {
            OnVideoSettingChangeListener onVideoSettingChangeListener = this.onVideoSettingChangeListener;
            if (onVideoSettingChangeListener == null) {
                return true;
            }
            onVideoSettingChangeListener.onNext();
            return true;
        }
        if (keyCode == 88) {
            OnVideoSettingChangeListener onVideoSettingChangeListener2 = this.onVideoSettingChangeListener;
            if (onVideoSettingChangeListener2 == null) {
                return true;
            }
            onVideoSettingChangeListener2.onPrevious();
            return true;
        }
        if (keyCode == 126) {
            dispatchPlay(player);
            return true;
        }
        if (keyCode != 127) {
            return true;
        }
        dispatchPause(player);
        return true;
    }

    public final void dmEnableButtonChange(boolean z7) {
        this.dmSwitchButton.setImageResource(z7 ? com.xx.blbl.R.drawable.icon_dm_enable : com.xx.blbl.R.drawable.icon_dm_disable);
    }

    public final void focusButtonByKeyDown(KeyEvent event) {
        Intrinsics.checkNotNullParameter(event, "event");
        if (event.getAction() == 0) {
            if (event.getKeyCode() == 22 || event.getKeyCode() == 21) {
                DefaultTimeBar defaultTimeBar = this.timeBar;
                if (defaultTimeBar != null) {
                    defaultTimeBar.requestFocus();
                    return;
                }
                return;
            }
            if (this.playPauseButton != null && (event.getKeyCode() == 23 || event.getKeyCode() == 66)) {
                this.playPauseButton.requestFocus();
                this.playPauseButton.performClick();
                return;
            }
            if (event.getKeyCode() == 89) {
                Player player = this.player;
                if (player != null) {
                    player.seekBack();
                    return;
                }
                return;
            }
            if (event.getKeyCode() == 90) {
                Player player2 = this.player;
                if (player2 != null && player2.getPlaybackState() != Player.STATE_ENDED) {
                    player2.seekForward();
                }
            }
        }
    }

    @Override // org.koin.core.component.KoinComponent
    public Koin getKoin() {
        return GlobalContext.INSTANCE.get();
    }

    public final OnDmEnableChangeImpl getOnDmEnableChangeImpl() {
        return this.onDmEnableChangeImpl;
    }

    public final OnMenuShowImpl getOnMenuShowImpl() {
        return this.onMenuShowImpl;
    }

    public final int getRepeatToggleModes() {
        return this.repeatToggleModes;
    }

    public final int getShowTimeoutMs() {
        return this.showTimeoutMs;
    }

    public final boolean handleKeyDown(KeyEvent event) {
        Intrinsics.checkNotNullParameter(event, "event");
        if (event.getAction() != 0 || getTempManager().simpleKeyPress || event.getKeyCode() != 20) {
            return false;
        }
        AppCompatImageView appCompatImageView = this.playPauseButton;
        if (!((appCompatImageView != null && appCompatImageView.isFocused()) || this.fastForwardButton.isFocused() || this.rewindButton.isFocused() || this.settingsButton.isFocused()) || this.liveSettingButton.getVisibility() == 0) {
            return false;
        }
        this.relatedButton.performClick();
        return true;
    }

    public final void hide() {
        this.controlViewLayoutManager.hide();
    }

    public final void hideImmediately() {
        this.controlViewLayoutManager.hideImmediately();
    }

    public final boolean isAnimationEnabled() {
        return this.controlViewLayoutManager.isAnimationEnabled();
    }

    public final boolean isFullyVisible() {
        return this.controlViewLayoutManager.isFullyVisible();
    }

    public final boolean isVisible() {
        return getVisibility() == 0;
    }

    public final void notifyOnVisibilityChange() {
        boolean hidingOrHidden = !isVisible()
                || (this.controlViewLayoutManager != null && this.controlViewLayoutManager.isHiding());
        if (hidingOrHidden) {
            if (this.highEnergyOverlay != null && this.highEnergyOverlay.isFocused()) {
                this.highEnergyOverlay.clearFocus();
            }
            hideChapterNodeCard(false);
            if (this.highEnergyOverlay != null
                    && this.highEnergyOverlay.getDisplayState() != HighEnergyOverlayView.DISPLAY_AMBIENT) {
                this.highEnergyOverlay.setDisplayState(HighEnergyOverlayView.DISPLAY_AMBIENT);
                this.highEnergyOverlay.setVisibility(this.highEnergyOverlay.shouldBeVisible() ? VISIBLE : GONE);
            }
        } else {
            refreshTimelineRailState();
        }
        Iterator<VisibilityListener> it = this.visibilityListeners.iterator();
        while (it.hasNext()) {
            it.next().onVisibilityChange(getVisibility());
        }
    }

    @Override // android.view.ViewGroup, android.view.View
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        this.controlViewLayoutManager.onAttachedToWindow();
        this.attachedToWindow = true;
        if (isFullyVisible()) {
            this.controlViewLayoutManager.resetHideCallbacks();
        }
        updateAll();
    }

    @Override // android.view.ViewGroup, android.view.View
    public void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        this.controlViewLayoutManager.onDetachedFromWindow();
        this.attachedToWindow = false;
        removeCallbacks(this.updateProgressAction);
        this.controlViewLayoutManager.removeHideCallbacks();
        this.seekPreviewController.release();
    }

    @Override // android.widget.FrameLayout, android.view.ViewGroup, android.view.View
    public void onLayout(boolean z7, int i4, int i7, int i8, int i9) {
        super.onLayout(z7, i4, i7, i8, i9);
        this.controlViewLayoutManager.onLayout(z7, i4, i7, i8, i9);
    }

    public final void removeVisibilityListener(VisibilityListener listener) {
        Intrinsics.checkNotNullParameter(listener, "listener");
        this.visibilityListeners.remove(listener);
    }

    public final void requestPlayPauseFocus() {
        AppCompatImageView appCompatImageView = this.playPauseButton;
        if (appCompatImageView != null) {
            appCompatImageView.requestFocus();
        }
    }

    public final void setAnimationEnabled(boolean z7) {
        this.controlViewLayoutManager.setAnimationEnabled(z7);
    }

    public final void setOnDmEnableChangeImpl(OnDmEnableChangeImpl onDmEnableChangeImpl) {
        this.onDmEnableChangeImpl = onDmEnableChangeImpl;
    }

    public final void setOnMenuShowImpl(OnMenuShowImpl onMenuShowImpl) {
        this.onMenuShowImpl = onMenuShowImpl;
    }

    public final void setOnVideoSettingChangeListener(OnVideoSettingChangeListener onVideoSettingChangeListener) {
        this.onVideoSettingChangeListener = onVideoSettingChangeListener;
    }

    /* JADX WARN: Code duplicated, block: B:8:0x0023  */
    public final void setPlayer(Player player) {
        Assertions.checkState(Intrinsics.areEqual(Looper.myLooper(), Looper.getMainLooper()));
        Assertions.checkState(player == null || Intrinsics.areEqual(player.getApplicationLooper(), Looper.getMainLooper()));
        Player oldPlayer = this.player;
        if (oldPlayer == player) {
            return;
        }
        if (oldPlayer != null) {
            oldPlayer.removeListener(this.componentListener);
        }
        this.player = player;
        if (player != null) {
            ComponentListener componentListener = this.componentListener;
            Intrinsics.checkNotNull(componentListener);
            player.addListener(componentListener);
        }
        updateAll();
    }

    public final void setProgressUpdateListener(ProgressUpdateListener progressUpdateListener) {
        this.progressUpdateListener = progressUpdateListener;
    }

    public final void setRepeatToggleModes(int i4) {
        this.repeatToggleModes = i4;
    }

    public final void setShowHideOwnerButton(boolean z7) {
        this.ownerInfoButton.setVisibility(z7 ? 0 : 8);
    }

    public final void setShowMultiWindowTimeBar(boolean z7) {
        this.showMultiWindowTimeBar = z7;
        updateTimeline();
    }

    public final void setShowTimeoutMs(int i4) {
        this.showTimeoutMs = i4;
        if (isFullyVisible()) {
            this.controlViewLayoutManager.resetHideCallbacks();
        }
    }

    public final void setSubTitle(String str) {
        this.textSubTitle.setText(str);
    }

    public final void setTimeBarMinUpdateInterval(int i4) {
        this.timeBarMinUpdateIntervalMs = Util.constrainValue(i4, 16, MAX_UPDATE_INTERVAL_MS);
    }

    /**
     * Enables seek-bar thumbnails for one video part. Must be called with the
     * identifiers of the currently playing normal UGC video; live streams and
     * PGC episodes leave it unset.
     */
    public final void setSeekPreviewMedia(long aid, String bvid, long cid) {
        this.seekPreviewController.setMedia(aid, bvid, cid);
    }

    /** Disables seek-bar thumbnails and drops cached tiles. */
    public final void clearSeekPreview() {
        this.seekPreviewController.clearMedia();
    }

    private Runnable onUserPlayListener;

    public final void setOnUserPlayListener(Runnable listener) {
        this.onUserPlayListener = listener;
    }

    public interface OnTimelineNodeJumpListener {
        void onJumpToNode(long timestampMs);
    }

    public final void setOnTimelineNodeJumpListener(OnTimelineNodeJumpListener listener) {
        this.timelineNodeJumpListener = listener;
    }

    public final void setHighEnergyCurve(com.xx.blbl.playback.pbp.PbpCurve curve) {
        if (this.highEnergyOverlay == null) {
            return;
        }
        syncTrackHorizontalInsets();
        this.highEnergyOverlay.setPbpCurve(curve);
        if (curve != null && curve.getDurationMs() > 0L && this.timeBarDurationMs <= 0L) {
            syncTimelineDuration(curve.getDurationMs());
        }
        refreshTimelineRailState();
    }

    public final void setChapterMarkers(java.util.List<com.xx.blbl.playback.pbp.PbpCurve.Chapter> chapters) {
        long durMs = this.timeBarDurationMs > 0L
                ? this.timeBarDurationMs
                : (this.highEnergyOverlay != null ? this.highEnergyOverlay.effectiveDurationMs() : 0L);
        setTimelineNodes(TimelineNode.merge(chapters, null, durMs), durMs);
    }

    public final void setTimelineNodes(java.util.List<TimelineNode> nodes, long durationMs) {
        this.timelineNodes = (nodes == null || nodes.isEmpty())
                ? Collections.<TimelineNode>emptyList()
                : new ArrayList<>(nodes);
        syncTrackHorizontalInsets();
        if (durationMs > 0L) {
            syncTimelineDuration(durationMs);
        } else if (this.timeBarDurationMs > 0L) {
            syncTimelineDuration(this.timeBarDurationMs);
        }
        if (this.highEnergyOverlay != null) {
            this.highEnergyOverlay.setTimelineNodes(this.timelineNodes);
        }
        if (this.progressChapterOverlay != null) {
            this.progressChapterOverlay.setNodes(this.timelineNodes);
        }
        refreshTimelineRailState();
    }

    public final void setSkipSegments(java.util.List<SkipSegment> segments, long durationMs) {
        this.skipSegments = (segments == null || segments.isEmpty())
                ? Collections.<SkipSegment>emptyList()
                : new ArrayList<>(segments);
        syncTrackHorizontalInsets();
        long target = durationMs > 0L ? durationMs : this.timeBarDurationMs;
        if (target > 0L) {
            syncTimelineDuration(target);
        }
        if (this.progressChapterOverlay != null) {
            this.progressChapterOverlay.setSkipSegments(this.skipSegments);
            this.progressChapterOverlay.setVisibility(
                    (this.timelineNodes.isEmpty() && this.skipSegments.isEmpty()) ? GONE : VISIBLE);
        }
        refreshTimelineRailState();
    }

    public final void clearSkipSegments() {
        if (this.skipSegments.isEmpty()) {
            return;
        }
        this.skipSegments = Collections.emptyList();
        if (this.progressChapterOverlay != null) {
            this.progressChapterOverlay.clearSkipSegments();
            this.progressChapterOverlay.setVisibility(
                    this.timelineNodes.isEmpty() ? GONE : VISIBLE);
        }
        refreshTimelineRailState();
    }

    public final void clearHighEnergyAndChapters() {
        this.timelineNodes = Collections.emptyList();
        hideChapterNodeCard();
        if (this.currentChapterPill != null) {
            this.currentChapterPill.setVisibility(GONE);
        }
        if (this.progressChapterOverlay != null) {
            // Only node ticks belong to PBP/chapter state; independently bound
            // skip-segment bands must survive this reset.
            this.progressChapterOverlay.clearNodes();
            this.progressChapterOverlay.setVisibility(
                    this.skipSegments.isEmpty() ? GONE : VISIBLE);
        }
        if (this.highEnergyOverlay != null) {
            this.highEnergyOverlay.clear();
            this.highEnergyOverlay.setVisibility(GONE);
        }
    }

    private void syncTrackHorizontalInsets() {
        if (this.timeBar == null) {
            return;
        }
        int scrubberHalfPx = getResources().getDimensionPixelSize(com.xx.blbl.R.dimen.px20);
        int leftInset = this.timeBar.getPaddingLeft() + scrubberHalfPx;
        int rightInset = this.timeBar.getPaddingRight() + scrubberHalfPx;
        if (this.highEnergyOverlay != null) {
            this.highEnergyOverlay.setTrackHorizontalInsets(leftInset, rightInset);
        }
        if (this.progressChapterOverlay != null) {
            this.progressChapterOverlay.setTrackHorizontalInsets(leftInset, rightInset);
        }
    }

    private void syncTimelineDuration(long durationMs) {
        if (durationMs <= 0L) {
            return;
        }
        if (this.highEnergyOverlay != null) {
            this.highEnergyOverlay.setDurationMs(durationMs);
        }
        if (this.progressChapterOverlay != null) {
            this.progressChapterOverlay.setDurationMs(durationMs);
        }
    }

    final boolean isChapterNodeCardActive() {
        return this.titleHiddenForNodeCard
                || (this.highEnergyOverlay != null
                && this.highEnergyOverlay.getDisplayState() == HighEnergyOverlayView.DISPLAY_FOCUSED);
    }

    private void refreshTimelineRailState() {
        boolean hiding = this.controlViewLayoutManager != null && this.controlViewLayoutManager.isHiding();
        int targetState;
        if (hiding) {
            targetState = HighEnergyOverlayView.DISPLAY_AMBIENT;
        } else if (this.highEnergyOverlay != null
                && this.highEnergyOverlay.isFocused()
                && this.highEnergyOverlay.hasNodes()) {
            targetState = HighEnergyOverlayView.DISPLAY_FOCUSED;
        } else if ((this.timeBar != null && this.timeBar.isFocused()) || this.scrubbing) {
            targetState = HighEnergyOverlayView.DISPLAY_PREVIEW;
        } else {
            targetState = HighEnergyOverlayView.DISPLAY_AMBIENT;
        }

        if (this.highEnergyOverlay != null) {
            this.highEnergyOverlay.setDisplayState(targetState);
            this.highEnergyOverlay.setVisibility(this.highEnergyOverlay.shouldBeVisible() ? VISIBLE : GONE);
        }
        if (this.progressChapterOverlay != null) {
            this.progressChapterOverlay.setEmphasized(targetState != HighEnergyOverlayView.DISPLAY_AMBIENT);
            this.progressChapterOverlay.setVisibility(
                    (this.timelineNodes.isEmpty() && this.skipSegments.isEmpty()) ? GONE : VISIBLE);
        }
        if (targetState != HighEnergyOverlayView.DISPLAY_FOCUSED) {
            hideChapterNodeCard(!hiding);
        }
        updateCurrentChapterPill(this.lastKnownPositionMs);
    }

    private void updateCurrentChapterPill(long positionMs) {
        if (this.currentChapterPill == null) {
            return;
        }
        if (this.timelineNodes.isEmpty()
                || (this.highEnergyOverlay != null
                && this.highEnergyOverlay.getDisplayState() == HighEnergyOverlayView.DISPLAY_FOCUSED)) {
            this.currentChapterPill.setVisibility(GONE);
            return;
        }
        TimelineNode active = TimelineNode.activeNodeAt(this.timelineNodes, positionMs);
        if (active == null) {
            this.currentChapterPill.setVisibility(GONE);
            return;
        }
        int badgeRes = active.isCombined()
                ? com.xx.blbl.R.string.pbp_node_badge_combined
                : (active.isAi() ? com.xx.blbl.R.string.pbp_node_badge_ai : com.xx.blbl.R.string.pbp_node_badge_chapter);
        String label = getResources().getString(
                com.xx.blbl.R.string.pbp_current_chapter_pill,
                getResources().getString(badgeRes),
                TimelineNode.formatTimestamp(active.getTimestampMs()),
                active.displayTitle());
        if (!label.contentEquals(this.currentChapterPill.getText())) {
            this.currentChapterPill.setText(label);
        }
        this.currentChapterPill.setVisibility(VISIBLE);
    }

    private void showChapterNodeCard(TimelineNode node, int index, int total, float anchorXInOverlay) {
        if (this.chapterNodeCard == null || this.highEnergyOverlay == null || node == null) {
            hideChapterNodeCard();
            return;
        }
        if (this.currentChapterPill != null) {
            this.currentChapterPill.setVisibility(GONE);
        }
        if (this.viewTitle != null) {
            this.titleHiddenForNodeCard = true;
            this.viewTitle.animate().cancel();
            this.viewTitle.setVisibility(INVISIBLE);
        }
        this.chapterNodeCard.bind(node, index, total);
        positionChapterNodeCard(anchorXInOverlay);
    }

    private void positionChapterNodeCard(final float anchorXInOverlay) {
        if (this.chapterNodeCard == null || this.highEnergyOverlay == null) {
            return;
        }
        Rect rect = new Rect();
        this.highEnergyOverlay.getDrawingRect(rect);
        try {
            offsetDescendantRectToMyCoords(this.highEnergyOverlay, rect);
        } catch (IllegalArgumentException ignored) {
            this.chapterNodeCard.setVisibility(GONE);
            return;
        }
        int hostW = getWidth();
        int hostH = getHeight();
        if (rect.width() <= 0 || hostW <= 0 || hostH <= 0) {
            this.chapterNodeCard.setVisibility(VISIBLE);
            post(() -> {
                if (this.highEnergyOverlay != null
                        && this.highEnergyOverlay.getDisplayState() == HighEnergyOverlayView.DISPLAY_FOCUSED
                        && this.highEnergyOverlay.getSelectedNode() != null) {
                    positionChapterNodeCard(this.highEnergyOverlay.nodeAnchorX(
                            this.highEnergyOverlay.getSelectedNodeIndex()));
                }
            });
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int edgeMargin = Math.round(16f * density);
        int gap = Math.round(10f * density);

        int maxW = Math.min(this.chapterNodeCard.maxCardWidthPx(), Math.max(1, hostW - edgeMargin * 2));
        this.chapterNodeCard.measure(
                MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int cardW = this.chapterNodeCard.getMeasuredWidth();
        int cardH = this.chapterNodeCard.getMeasuredHeight();

        float anchorXInHost = rect.left + anchorXInOverlay;
        int maxLeft = Math.max(edgeMargin, hostW - cardW - edgeMargin);
        int left = Math.round(anchorXInHost - (cardW * 0.5f));
        if (left < edgeMargin) {
            left = edgeMargin;
        } else if (left > maxLeft) {
            left = maxLeft;
        }
        int top = rect.top - cardH - gap;
        if (top < edgeMargin) {
            top = edgeMargin;
        }
        this.chapterNodeCard.setArrowCenterLocalX(anchorXInHost - left);
        this.chapterNodeCard.setX(left);
        this.chapterNodeCard.setY(top);
        this.chapterNodeCard.setVisibility(VISIBLE);
    }

    private void hideChapterNodeCard() {
        hideChapterNodeCard(true);
    }

    private void hideChapterNodeCard(boolean restoreTitle) {
        if (this.chapterNodeCard != null) {
            this.chapterNodeCard.setVisibility(GONE);
        }
        if (this.titleHiddenForNodeCard) {
            this.titleHiddenForNodeCard = false;
            boolean hiding = this.controlViewLayoutManager != null && this.controlViewLayoutManager.isHiding();
            if (restoreTitle && !hiding && this.viewTitle != null) {
                this.viewTitle.setVisibility(VISIBLE);
                this.viewTitle.setAlpha(1.0f);
            }
        }
    }

    private void resetControllerHideCallbacks() {
        if (this.controlViewLayoutManager != null) {
            this.controlViewLayoutManager.resetHideCallbacks();
        }
    }

    public final boolean exitChapterNodeRailIfFocused() {
        if (this.highEnergyOverlay != null && this.highEnergyOverlay.isFocused()) {
            hideChapterNodeCard();
            if (this.timeBar != null) {
                this.timeBar.requestFocus();
            }
            refreshTimelineRailState();
            return true;
        }
        return false;
    }

    /** Exposed for unit tests inspecting the active chapter pill. */
    TextView currentChapterPillForTest() {
        return this.currentChapterPill;
    }

    /** Exposed for unit tests inspecting the floating node card. */
    ChapterNodeCardView chapterNodeCardForTest() {
        return this.chapterNodeCard;
    }

    /** Exposed for unit tests inspecting the subtle seek-bar chapter tick layer. */
    ProgressBarChapterOverlayView progressChapterOverlayForTest() {
        return this.progressChapterOverlay;
    }

    /**
     * Drops the preview bubble and the work queued for it when playback is
     * suspended for the fragment lifecycle, keeping the bound part so a
     * resumed scrub can preview without refetching the description.
     */
    public final void suspendSeekPreview() {
        this.seekPreviewController.onPlayerSuspended();
    }

    public final void setTitle(String str) {
        this.textTitle.setText(str);
    }

    public final void show() {
        this.controlViewLayoutManager.show();
    }

    public final void showHideActionButton(boolean z7) {
        this.moreButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideDmSwitchButton(boolean z7) {
        this.dmSwitchButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideEpisodeButton(boolean z7) {
        this.chooseEpisodeButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideFfRe(boolean z7) {
        this.fastForwardButton.setVisibility(z7 ? 0 : 8);
        this.rewindButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideLiveSettingButton(boolean z7) {
        this.liveSettingButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideNextPrevious(boolean z7) {
        this.previousButton.setVisibility(z7 ? 0 : 8);
        this.nextButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideRelatedButton(boolean z7) {
        this.relatedButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideRepeatButton(boolean z7) {
        this.repeatButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showHideSubtitleButton(boolean z7) {
        this.subtitleButton.setVisibility(z7 ? 0 : 8);
    }

    public final void showSettingButton(boolean z7) {
        this.settingsButton.setVisibility(z7 ? 0 : 8);
    }

    public final void updateAll() {
        updatePlayPauseButton();
        updateNavigation();
        updatePlaybackSpeedList();
        updateTimeline();
    }
}
