package com.xx.blbl.ui.view.exoplayer;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.danmaku.DanmakuDisplayOptions;
import com.xx.blbl.diagnostics.DiagnosticsSession;
import com.xx.blbl.model.common.PlayerSettingModel;
import com.xx.blbl.model.dm.DmScreenArea;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.playback.PlaybackLabels;
import com.xx.blbl.ui.view.subtitles.SubtitlePreferences;
import com.xx.blbl.ui.view.subtitles.SubtitleStyle;
import java.util.ArrayList;
import java.util.List;
import kotlin.jvm.internal.DefaultConstructorMarker;
import kotlin.jvm.internal.Intrinsics;
import kotlin.jvm.internal.Reflection;
import org.koin.core.Koin;
import org.koin.core.component.KoinComponent;
import org.koin.core.context.GlobalContext;

/* JADX INFO: loaded from: classes.dex */
public final class MyPlayerSettingView extends LinearLayoutCompat implements View.OnClickListener, KoinComponent {
    private static final int DM_SETTING_ALLOW_BOTTOM = 7;
    private static final int DM_SETTING_ALLOW_TOP = 6;
    private static final int DM_SETTING_ALPHA = 2;
    private static final int DM_SETTING_ENABLE = 1;
    private static final int DM_SETTING_SCREEN_AREA = 4;
    private static final int DM_SETTING_SPEED = 5;
    private static final int DM_SETTING_TEXT_SIZE = 3;
    private static final int DM_SETTING_DISPLAY_OPTIONS = 8;
    private static final int SETTINGS_AUDIO_TRACK_SELECTION_POSITION = 5;
    private static final int SETTINGS_DM = 7;
    private static final int SETTINGS_PLAYBACK_SPEED_POSITION = 2;
    private static final int SETTINGS_SCREEN_RATIO_POSITION = 6;
    private static final int SETTINGS_SUBTITLE_SELECTION_POSITION = 3;
    private static final int SETTINGS_VIDEO_CODEC_SELECTION_POSITION = 4;
    private static final int SETTINGS_VIDEO_QUALITY_SELECTION_POSITION = 1;
    private static final int SETTINGS_RELOAD = 8;
    private static final int SETTINGS_DIAGNOSTICS = 9;
    private static final int SETTINGS_SUBTITLE_APPEARANCE = 10;
    private static final int SETTINGS_SKIP_SETTINGS = 11;
    private static final int SETTINGS_SLEEP_TIMER = 12;
    private static final int SETTINGS_INCOGNITO = 13;
    private static final int SETTINGS_AUDIO_CONTROL = 14;
    private static final int SETTINGS_COMMENTS = 15;
    private static final int SETTINGS_CHAPTERS_AI = 16;
    private String skipSummary;
    private String sleepTimerSummary;
    private String audioControlSummary;
    private String chaptersSummary;
    private List<? extends AudioQuality> audioQualities;
    private AudioQuality currentAudioQuality;
    private int currentScreenRatio;
    private float currentSpeed;
    private int currentSubtitlePosition;
    private VideoCodecEnum currentVideoCodec;
    private VideoQuality currentVideoQuality;
    private boolean dmAllowBottom;
    private boolean dmAllowTop;
    private float dmAlpha;
    private boolean dmEnable;
    private ArrayList<PlayerSettingModel> dmSettingList;
    private int dmSpeedParam;
    private int dmTextScaleParam;
    private AppCompatImageView iconBack;
    private PlayerSettingAdapter mainAdapter;
    private final com.xx.blbl.ui.adapter.OnItemClickListener mainClickListener = (view, row) -> onMainSettingClick(row);
    private ArrayList<PlayerSettingModel> mainSettingList;
    private int menuLevel;
    private OnPlayerSettingChange onPlayerSettingChange;
    private OnPlayerSettingInnerChange onPlayerSettingInnerChange;
    private RecyclerView recyclerView;
    private int screenPartParam;
    private List<SubtitleInfoModel> subtitles;
    private final com.xx.blbl.session.SessionState tempManager;
    private List<? extends VideoCodecEnum> videoCodecs;
    private List<? extends VideoQuality> videoQualities;
    public static final Companion Companion = new Companion(null);
    private static final float[] PLAYBACK_SPEEDS = {0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
    private static final float[] DM_ALPHA_VALUES = {0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1.0f};
    private static final int[] DM_TEXT_SIZE_VALUES = {30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55};
    private static final DmScreenArea[] DM_AREA_VALUES = {DmScreenArea.OneEighth, DmScreenArea.OneSixth, DmScreenArea.Quarter, DmScreenArea.Half, DmScreenArea.ThreeQuarter, DmScreenArea.Full};
    private static final int[] DM_SPEED_VALUES = {1, 2, 3, 4, 5, 6, 7, 8, 9};

    public static final class Companion {
        private Companion() {
        }

        public /* synthetic */ Companion(DefaultConstructorMarker dVar) {
            this();
        }
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    /* JADX WARN: Type inference failed for: r3v10, types: [com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$mainClickListener$1] */
    public MyPlayerSettingView(Context context) {
        this(context, null);
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    /* JADX WARN: Type inference failed for: r2v10, types: [com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$mainClickListener$1] */
    public MyPlayerSettingView(Context context, AttributeSet attributeSet) {
        this(context, attributeSet, 0);
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    /* JADX WARN: Type inference failed for: r2v10, types: [com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$mainClickListener$1] */
    public MyPlayerSettingView(Context context, AttributeSet attributeSet, int i4) {
        super(context, attributeSet, i4);
        Intrinsics.checkNotNullParameter(context, "context");
        this.tempManager = getKoin().get(Reflection.getOrCreateKotlinClass(com.xx.blbl.session.SessionState.class), null, null);
        this.menuLevel = 1;
        this.mainSettingList = new ArrayList<>();
        this.currentSpeed = 1.0f;
        // No track is installed before the first play-info response, so the tier and codec
        // stay unknown until a successful install writes them. Seeding AVC/1080P here (as the
        // shipped view did) claimed a track that was never on screen and pre-checked it in the
        // menus. The persisted request preference (eVar.b0/K) is a separate value.
        this.currentAudioQuality = AudioQuality.Q192K;
        this.dmEnable = true;
        this.dmAlpha = 1.0f;
        this.screenPartParam = 1;
        this.dmTextScaleParam = 40;
        this.dmSpeedParam = 4;
        this.dmSettingList = new ArrayList<>();
        init();
    }

    private void onMainSettingClick(int row) {
        switch (row) {
            case SETTINGS_VIDEO_QUALITY_SELECTION_POSITION: showVideoQualityMenu(); break;
            case SETTINGS_PLAYBACK_SPEED_POSITION: showPlaybackSpeed(); break;
            case SETTINGS_SUBTITLE_SELECTION_POSITION: showSubtitles(); break;
            case SETTINGS_VIDEO_CODEC_SELECTION_POSITION: showVideoCodec(); break;
            case SETTINGS_AUDIO_TRACK_SELECTION_POSITION: showAudioQuality(); break;
            case SETTINGS_SCREEN_RATIO_POSITION: showScreenRatio(); break;
            case SETTINGS_DM: showDmSetting(); break;
            case SETTINGS_RELOAD:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onReloadPlayback();
                break;
            case SETTINGS_DIAGNOSTICS:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onPlaybackDiagnostics();
                break;
            case SETTINGS_SUBTITLE_APPEARANCE:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onSubtitleAppearance();
                break;
            case SETTINGS_SKIP_SETTINGS:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onSkipSettings();
                break;
            case SETTINGS_SLEEP_TIMER:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onSleepTimer();
                break;
            case SETTINGS_INCOGNITO:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onIncognitoToggle();
                break;
            case SETTINGS_AUDIO_CONTROL:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onAudioControl();
                break;
            case SETTINGS_COMMENTS:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onCommentsSidebar();
                break;
            case SETTINGS_CHAPTERS_AI:
                if (onPlayerSettingChange != null) onPlayerSettingChange.onChaptersAndAiSummary();
                break;
        }
    }

    private PlayerSettingModel menuAction(int title, int iconRes, String showValue) {
        PlayerSettingModel model = new PlayerSettingModel();
        model.setTitle(getContext().getString(title));
        if (iconRes != 0) {
            model.setIcon(iconRes);
        }
        if (showValue != null && !showValue.isEmpty()) {
            model.setShowValue(showValue);
        }
        return model;
    }

    private String formatDiagnosticsSummary() {
        return getContext().getString(DiagnosticsSession.recording()
                ? com.xx.blbl.R.string.diagnostics_on
                : com.xx.blbl.R.string.diagnostics_off);
    }

    private String formatSubtitleAppearanceSummary() {
        SubtitleStyle style = SubtitlePreferences.load(getContext());
        if (style.equals(SubtitleStyle.defaults())) {
            return getContext().getString(com.xx.blbl.R.string.subtitle_style_default);
        }
        String bg = getContext().getString(com.xx.blbl.R.string.subtitle_style_percent,
                SubtitleStyle.percent(style.getBackgroundAlpha()));
        if (style.getBottomOffsetDp() <= 0) {
            return bg;
        }
        String offset = getContext().getString(com.xx.blbl.R.string.subtitle_style_plus_dp,
                style.getBottomOffsetDp());
        return bg + " · " + offset;
    }

    private String formatDanmakuDisplaySummary() {
        DanmakuDisplayOptions options = DanmakuDisplayOptions.load(getContext());
        String scroll = getContext().getString(options.isAllowScroll()
                ? com.xx.blbl.R.string.danmaku_display_on
                : com.xx.blbl.R.string.danmaku_display_off);
        int densityRes;
        switch (options.getDensityLevel()) {
            case DanmakuDisplayOptions.DENSITY_LOOSE:
                densityRes = com.xx.blbl.R.string.danmaku_display_density_loose;
                break;
            case DanmakuDisplayOptions.DENSITY_STANDARD:
                densityRes = com.xx.blbl.R.string.danmaku_display_density_standard;
                break;
            case DanmakuDisplayOptions.DENSITY_DENSE:
                densityRes = com.xx.blbl.R.string.danmaku_display_density_dense;
                break;
            default:
                densityRes = com.xx.blbl.R.string.danmaku_display_density_unlimited;
                break;
        }
        return scroll + " · " + getContext().getString(densityRes);
    }

    public final void setSkipSummary(String summary) {
        this.skipSummary = summary;
        refreshDynamicMenuValues();
    }

    public final void setSleepTimerSummary(String summary) {
        this.sleepTimerSummary = summary;
        refreshDynamicMenuValues();
    }

    public final void setAudioControlSummary(String summary) {
        this.audioControlSummary = summary;
        refreshDynamicMenuValues();
    }

    public final void setChaptersSummary(String summary) {
        this.chaptersSummary = summary;
        refreshDynamicMenuValues();
    }

    private String formatChaptersSummaryValue() {
        if (this.chaptersSummary != null && !this.chaptersSummary.isEmpty()) {
            return this.chaptersSummary;
        }
        return getContext().getString(com.xx.blbl.R.string.chapters_ai_menu_summary_default);
    }

    private String formatSkipSummaryValue() {
        if (this.skipSummary != null && !this.skipSummary.isEmpty()) {
            return this.skipSummary;
        }
        return com.xx.blbl.player.skip.SkipPreferences.formatMenuSummary(getContext());
    }

    private String formatSleepTimerSummaryValue() {
        if (this.sleepTimerSummary != null && !this.sleepTimerSummary.isEmpty()) {
            return this.sleepTimerSummary;
        }
        return getContext().getString(com.xx.blbl.R.string.sleep_timer_off);
    }

    private String formatIncognitoSummaryValue() {
        return getContext().getString(com.xx.blbl.player.IncognitoPreferences.isEnabled(getContext())
                ? com.xx.blbl.R.string.incognito_on
                : com.xx.blbl.R.string.incognito_off);
    }

    private String formatAudioControlSummaryValue() {
        if (this.audioControlSummary != null && !this.audioControlSummary.isEmpty()) {
            return this.audioControlSummary;
        }
        int pct = com.xx.blbl.player.AudioControlPreferences.getVolumePercent(getContext());
        boolean norm = com.xx.blbl.player.AudioControlPreferences.isLoudnessNormalizationEnabled(getContext());
        String base = pct + "%";
        return norm ? (base + " · " + getContext().getString(com.xx.blbl.R.string.audio_control_loudness_short)) : base;
    }

    /** Refreshes the dynamic subtitle summaries for diagnostics, subtitle style, skip, sleep, incognito, and danmaku options. */
    public final void refreshDynamicMenuValues() {
        String diag = formatDiagnosticsSummary();
        String sub = formatSubtitleAppearanceSummary();
        String skip = formatSkipSummaryValue();
        String sleep = formatSleepTimerSummaryValue();
        String incognito = formatIncognitoSummaryValue();
        String audioCtrl = formatAudioControlSummaryValue();
        String dmDisplay = formatDanmakuDisplaySummary();
        String chaptersText = formatChaptersSummaryValue();
        if (this.mainSettingList.size() > SETTINGS_CHAPTERS_AI) {
            this.mainSettingList.get(SETTINGS_DIAGNOSTICS).setShowValue(diag);
            this.mainSettingList.get(SETTINGS_SUBTITLE_APPEARANCE).setShowValue(sub);
            this.mainSettingList.get(SETTINGS_SKIP_SETTINGS).setShowValue(skip);
            this.mainSettingList.get(SETTINGS_SLEEP_TIMER).setShowValue(sleep);
            this.mainSettingList.get(SETTINGS_INCOGNITO).setShowValue(incognito);
            this.mainSettingList.get(SETTINGS_AUDIO_CONTROL).setShowValue(audioCtrl);
            this.mainSettingList.get(SETTINGS_CHAPTERS_AI).setShowValue(chaptersText);
            if (this.menuLevel == 1 && this.mainAdapter != null) {
                this.mainAdapter.updateItemValue(SETTINGS_DIAGNOSTICS, diag);
                this.mainAdapter.updateItemValue(SETTINGS_SUBTITLE_APPEARANCE, sub);
                this.mainAdapter.updateItemValue(SETTINGS_SKIP_SETTINGS, skip);
                this.mainAdapter.updateItemValue(SETTINGS_SLEEP_TIMER, sleep);
                this.mainAdapter.updateItemValue(SETTINGS_INCOGNITO, incognito);
                this.mainAdapter.updateItemValue(SETTINGS_AUDIO_CONTROL, audioCtrl);
                this.mainAdapter.updateItemValue(SETTINGS_CHAPTERS_AI, chaptersText);
            }
        } else if (this.mainSettingList.size() > SETTINGS_INCOGNITO) {
            this.mainSettingList.get(SETTINGS_DIAGNOSTICS).setShowValue(diag);
            this.mainSettingList.get(SETTINGS_SUBTITLE_APPEARANCE).setShowValue(sub);
            this.mainSettingList.get(SETTINGS_SKIP_SETTINGS).setShowValue(skip);
            this.mainSettingList.get(SETTINGS_SLEEP_TIMER).setShowValue(sleep);
            this.mainSettingList.get(SETTINGS_INCOGNITO).setShowValue(incognito);
            if (this.menuLevel == 1 && this.mainAdapter != null) {
                this.mainAdapter.updateItemValue(SETTINGS_DIAGNOSTICS, diag);
                this.mainAdapter.updateItemValue(SETTINGS_SUBTITLE_APPEARANCE, sub);
                this.mainAdapter.updateItemValue(SETTINGS_SKIP_SETTINGS, skip);
                this.mainAdapter.updateItemValue(SETTINGS_SLEEP_TIMER, sleep);
                this.mainAdapter.updateItemValue(SETTINGS_INCOGNITO, incognito);
            }
        } else if (this.mainSettingList.size() > SETTINGS_SUBTITLE_APPEARANCE) {
            this.mainSettingList.get(SETTINGS_DIAGNOSTICS).setShowValue(diag);
            this.mainSettingList.get(SETTINGS_SUBTITLE_APPEARANCE).setShowValue(sub);
            if (this.menuLevel == 1 && this.mainAdapter != null) {
                this.mainAdapter.updateItemValue(SETTINGS_DIAGNOSTICS, diag);
                this.mainAdapter.updateItemValue(SETTINGS_SUBTITLE_APPEARANCE, sub);
            }
        }
        if (this.dmSettingList.size() > DM_SETTING_DISPLAY_OPTIONS) {
            PlayerSettingModel dmRow = this.dmSettingList.get(DM_SETTING_DISPLAY_OPTIONS);
            dmRow.setShowValue(dmDisplay);
            if (this.menuLevel == 2 && this.mainAdapter != null
                    && this.mainAdapter.items.size() > DM_SETTING_DISPLAY_OPTIONS) {
                PlayerSettingModel shown = (PlayerSettingModel) this.mainAdapter.items.get(DM_SETTING_DISPLAY_OPTIONS);
                if (dmRow.getTitle().equals(shown.getTitle())) {
                    this.mainAdapter.updateItemValue(DM_SETTING_DISPLAY_OPTIONS, dmDisplay);
                }
            }
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && isShowing()) {
            refreshDynamicMenuValues();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* The shipped dex routed this through a synthetic lambda holder; the clean
     * build calls the accessor straight from the posted lambda. */
    public static final void _set_menuLevel_$lambda$0(int i4, MyPlayerSettingView this$0) {
        Intrinsics.checkNotNullParameter(this$0, "this$0");
        if (i4 > 1) {
            AppCompatImageView appCompatImageView = this$0.iconBack;
            if (appCompatImageView != null) {
                appCompatImageView.setImageResource(com.xx.blbl.R.drawable.icon_back);
                return;
            }
            return;
        }
        AppCompatImageView appCompatImageView2 = this$0.iconBack;
        if (appCompatImageView2 != null) {
            appCompatImageView2.setImageResource(com.xx.blbl.R.drawable.icon_close);
        }
        PlayerSettingAdapter gVar = this$0.mainAdapter;
        if (gVar == null) {
            return;
        }
        gVar.itemClickListener = this$0.mainClickListener;
    }

    private final void buildDmSetting() {
        ArrayList<PlayerSettingModel> arrayList = this.dmSettingList;
        PlayerSettingModel playerSettingModel = new PlayerSettingModel();
        String string = getContext().getString(com.xx.blbl.R.string.dm_setting);
        Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
        playerSettingModel.setTitle(string);
        playerSettingModel.setType(1);
        arrayList.add(playerSettingModel);
        ArrayList<PlayerSettingModel> arrayList2 = this.dmSettingList;
        PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
        String string2 = getContext().getString(com.xx.blbl.R.string.dm_switch);
        Intrinsics.checkNotNullExpressionValue(string2, "getString(...)");
        playerSettingModel2.setTitle(string2);
        playerSettingModel2.setShowValue("开");
        arrayList2.add(playerSettingModel2);
        SharedPreferences preferences = getContext().getSharedPreferences("BLBL", 0);
        setDmEnable(preferences.getInt("dmSwitch", 1) == 1);
        ArrayList<PlayerSettingModel> arrayList3 = this.dmSettingList;
        PlayerSettingModel playerSettingModel3 = new PlayerSettingModel();
        String string3 = getContext().getString(com.xx.blbl.R.string.dm_alpha);
        Intrinsics.checkNotNullExpressionValue(string3, "getString(...)");
        playerSettingModel3.setTitle(string3);
        playerSettingModel3.setShowValue("1.0");
        arrayList3.add(playerSettingModel3);
        setDmAlpha(preferences.getFloat("dmAlpha", 1.0f));
        ArrayList<PlayerSettingModel> arrayList4 = this.dmSettingList;
        PlayerSettingModel playerSettingModel4 = new PlayerSettingModel();
        String string4 = getContext().getString(com.xx.blbl.R.string.dm_text_size);
        Intrinsics.checkNotNullExpressionValue(string4, "getString(...)");
        playerSettingModel4.setTitle(string4);
        playerSettingModel4.setShowValue("40");
        arrayList4.add(playerSettingModel4);
        setDmTextScaleParam(preferences.getInt("dmTextSize", 40));
        ArrayList<PlayerSettingModel> arrayList5 = this.dmSettingList;
        PlayerSettingModel playerSettingModel5 = new PlayerSettingModel();
        String string5 = getContext().getString(com.xx.blbl.R.string.dm_screen_area);
        Intrinsics.checkNotNullExpressionValue(string5, "getString(...)");
        playerSettingModel5.setTitle(string5);
        playerSettingModel5.setShowValue("全屏");
        arrayList5.add(playerSettingModel5);
        setScreenPartParam(preferences.getInt("dmScreenArea", 3));
        ArrayList<PlayerSettingModel> arrayList6 = this.dmSettingList;
        PlayerSettingModel playerSettingModel6 = new PlayerSettingModel();
        String string6 = getContext().getString(com.xx.blbl.R.string.dm_speed);
        Intrinsics.checkNotNullExpressionValue(string6, "getString(...)");
        playerSettingModel6.setTitle(string6);
        playerSettingModel6.setShowValue("4");
        arrayList6.add(playerSettingModel6);
        setDmSpeedParam(preferences.getInt("dmSpeed", 4));
        ArrayList<PlayerSettingModel> arrayList7 = this.dmSettingList;
        PlayerSettingModel playerSettingModel7 = new PlayerSettingModel();
        String string7 = getContext().getString(com.xx.blbl.R.string.dm_allow_top);
        Intrinsics.checkNotNullExpressionValue(string7, "getString(...)");
        playerSettingModel7.setTitle(string7);
        playerSettingModel7.setShowValue("关");
        arrayList7.add(playerSettingModel7);
        setDmAllowTop(preferences.getBoolean("dmAllowTop", false));
        ArrayList<PlayerSettingModel> arrayList8 = this.dmSettingList;
        PlayerSettingModel playerSettingModel8 = new PlayerSettingModel();
        String string8 = getContext().getString(com.xx.blbl.R.string.dm_allow_bottom);
        Intrinsics.checkNotNullExpressionValue(string8, "getString(...)");
        playerSettingModel8.setTitle(string8);
        playerSettingModel8.setShowValue("关");
        arrayList8.add(playerSettingModel8);
        setDmAllowBottom(preferences.getBoolean("dmAllowBottom", false));
        dmSettingList.add(menuAction(com.xx.blbl.R.string.danmaku_display_options_menu,
                0, formatDanmakuDisplaySummary()));
    }

    private final void init() {
        setOrientation(0);
        setGravity(8388613);
        View viewInflate = LayoutInflater.from(getContext()).inflate(com.xx.blbl.R.layout.view_back, (ViewGroup) this, false);
        AppCompatImageView appCompatImageView = (AppCompatImageView) viewInflate.findViewById(com.xx.blbl.R.id.icon_back);
        this.iconBack = appCompatImageView;
        if (appCompatImageView != null) {
            appCompatImageView.setImageResource(com.xx.blbl.R.drawable.icon_close);
        }
        viewInflate.findViewById(com.xx.blbl.R.id.view_button).setOnClickListener(this);
        addView(viewInflate);
        View viewInflate2 = LayoutInflater.from(getContext()).inflate(com.xx.blbl.R.layout.view_recycler_view, (ViewGroup) this, false);
        viewInflate2.setBackgroundColor(ContextCompat.getColor(getContext(), com.xx.blbl.R.color.divideColor));
        viewInflate2.setNextFocusLeftId(com.xx.blbl.R.id.view_button);
        this.recyclerView = (RecyclerView) viewInflate2.findViewById(com.xx.blbl.R.id.recyclerView);
        addView(viewInflate2, new android.widget.LinearLayout.LayoutParams((int) getResources().getDimension(com.xx.blbl.R.dimen.px650), -1));
        setupMainSettings();
        buildDmSetting();
    }

    private final void initSettings() {
        this.mainSettingList.clear();
        // The rows start with the neutral label: nothing is installed yet, and the request
        // preference must not be shown as if it were the track on screen.
        String unknown = getContext().getString(com.xx.blbl.R.string.exo_track_unknown);
        Intrinsics.checkNotNullExpressionValue(unknown, "getString(...)");
        ArrayList<PlayerSettingModel> arrayList = this.mainSettingList;
        PlayerSettingModel playerSettingModel = new PlayerSettingModel();
        String string = getContext().getString(com.xx.blbl.R.string.setting);
        Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
        playerSettingModel.setTitle(string);
        playerSettingModel.setType(1);
        arrayList.add(playerSettingModel);
        ArrayList<PlayerSettingModel> arrayList2 = this.mainSettingList;
        PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
        String string2 = getContext().getString(com.xx.blbl.R.string.video_quality);
        Intrinsics.checkNotNullExpressionValue(string2, "getString(...)");
        playerSettingModel2.setTitle(string2);
        playerSettingModel2.setShowValue(unknown);
        playerSettingModel2.setIcon(com.xx.blbl.R.drawable.icon_video_play_count);
        arrayList2.add(playerSettingModel2);
        ArrayList<PlayerSettingModel> arrayList3 = this.mainSettingList;
        PlayerSettingModel playerSettingModel3 = new PlayerSettingModel();
        String string3 = getContext().getString(com.xx.blbl.R.string.playSpeed);
        Intrinsics.checkNotNullExpressionValue(string3, "getString(...)");
        playerSettingModel3.setTitle(string3);
        playerSettingModel3.setShowValue("Normal");
        playerSettingModel3.setIcon(com.xx.blbl.R.drawable.exo_styled_controls_speed);
        arrayList3.add(playerSettingModel3);
        ArrayList<PlayerSettingModel> arrayList4 = this.mainSettingList;
        PlayerSettingModel playerSettingModel4 = new PlayerSettingModel();
        String string4 = getContext().getString(com.xx.blbl.R.string.subtitle);
        Intrinsics.checkNotNullExpressionValue(string4, "getString(...)");
        playerSettingModel4.setTitle(string4);
        playerSettingModel4.setShowValue("不可用");
        playerSettingModel4.setIcon(com.xx.blbl.R.drawable.icon_subtitles);
        arrayList4.add(playerSettingModel4);
        ArrayList<PlayerSettingModel> arrayList5 = this.mainSettingList;
        PlayerSettingModel playerSettingModel5 = new PlayerSettingModel();
        String string5 = getContext().getString(com.xx.blbl.R.string.video_codec);
        Intrinsics.checkNotNullExpressionValue(string5, "getString(...)");
        playerSettingModel5.setTitle(string5);
        playerSettingModel5.setShowValue(unknown);
        playerSettingModel5.setIcon(com.xx.blbl.R.drawable.icon_setting);
        arrayList5.add(playerSettingModel5);
        ArrayList<PlayerSettingModel> arrayList6 = this.mainSettingList;
        PlayerSettingModel playerSettingModel6 = new PlayerSettingModel();
        String string6 = getContext().getString(com.xx.blbl.R.string.audioTrack);
        Intrinsics.checkNotNullExpressionValue(string6, "getString(...)");
        playerSettingModel6.setTitle(string6);
        playerSettingModel6.setShowValue("192kbps");
        playerSettingModel6.setIcon(com.xx.blbl.R.drawable.exo_styled_controls_audiotrack);
        arrayList6.add(playerSettingModel6);
        ArrayList<PlayerSettingModel> arrayList7 = this.mainSettingList;
        PlayerSettingModel playerSettingModel7 = new PlayerSettingModel();
        String string7 = getContext().getString(com.xx.blbl.R.string.screen_ratio);
        Intrinsics.checkNotNullExpressionValue(string7, "getString(...)");
        playerSettingModel7.setTitle(string7);
        playerSettingModel7.setShowValue("自适应");
        playerSettingModel7.setIcon(com.xx.blbl.R.drawable.icon_screen_ratio);
        arrayList7.add(playerSettingModel7);
        ArrayList<PlayerSettingModel> arrayList8 = this.mainSettingList;
        PlayerSettingModel playerSettingModel8 = new PlayerSettingModel();
        String string8 = getContext().getString(com.xx.blbl.R.string.dm_setting);
        Intrinsics.checkNotNullExpressionValue(string8, "getString(...)");
        playerSettingModel8.setTitle(string8);
        playerSettingModel8.setIcon(com.xx.blbl.R.drawable.icon_dm_enable);
        arrayList8.add(playerSettingModel8);
        mainSettingList.add(menuAction(com.xx.blbl.R.string.reload_current_quality,
                com.xx.blbl.R.drawable.icon_loop_one_play, null));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.playback_diagnostics,
                com.xx.blbl.R.drawable.icon_about, formatDiagnosticsSummary()));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.subtitle_appearance_menu,
                com.xx.blbl.R.drawable.icon_subtitles, formatSubtitleAppearanceSummary()));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.skip_settings_menu,
                com.xx.blbl.R.drawable.exo_styled_controls_speed, formatSkipSummaryValue()));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.sleep_timer_menu,
                com.xx.blbl.R.drawable.icon_about, formatSleepTimerSummaryValue()));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.incognito_menu,
                com.xx.blbl.R.drawable.icon_setting, formatIncognitoSummaryValue()));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.audio_control_menu,
                com.xx.blbl.R.drawable.exo_styled_controls_audiotrack, formatAudioControlSummaryValue()));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.comments_sidebar_title,
                com.xx.blbl.R.drawable.icon_dm_enable, null));
        mainSettingList.add(menuAction(com.xx.blbl.R.string.chapters_ai_menu_title,
                com.xx.blbl.R.drawable.icon_about, formatChaptersSummaryValue()));
        setMenuLevel(1);
        PlayerSettingAdapter gVar = this.mainAdapter;
        if (gVar != null) {
            gVar.submitItems(this.mainSettingList);
        }
        PlayerSettingAdapter gVar2 = this.mainAdapter;
        if (gVar2 == null) {
            return;
        }
        gVar2.itemClickListener = this.mainClickListener;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void setMenuLevel(int i4) {
        this.menuLevel = i4;
        AppCompatImageView appCompatImageView = this.iconBack;
        if (appCompatImageView != null) {
            appCompatImageView.post(() -> _set_menuLevel_$lambda$0(i4, this));
        }
    }

    private final void setupMainSettings() {
        RecyclerView recyclerView = this.recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext(), 1, false));
        }
        PlayerSettingAdapter gVar = new PlayerSettingAdapter();
        this.mainAdapter = gVar;
        RecyclerView recyclerView2 = this.recyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(gVar);
        }
        initSettings();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showAudioQuality() {
        List<? extends AudioQuality> list = this.audioQualities;
        if (list != null) {
            final ArrayList<PlayerSettingModel> arrayList = new ArrayList<>();
            PlayerSettingModel playerSettingModel = new PlayerSettingModel();
            String string = getContext().getString(com.xx.blbl.R.string.audioTrack);
            Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
            playerSettingModel.setTitle(string);
            playerSettingModel.setType(1);
            arrayList.add(playerSettingModel);
            for (AudioQuality audioQuality : list) {
                PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
                playerSettingModel2.setTitle(audioQuality.getShowName());
                playerSettingModel2.setType(2);
                playerSettingModel2.setCheck(audioQuality.getCode() == this.currentAudioQuality.getCode());
                arrayList.add(playerSettingModel2);
            }
            setMenuLevel(2);
            PlayerSettingAdapter gVar = this.mainAdapter;
            if (gVar != null) {
                gVar.submitItems(arrayList);
            }
            PlayerSettingAdapter gVar2 = this.mainAdapter;
            if (gVar2 == null) {
                return;
            }
            gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showAudioQuality$1$3
                @Override // a5.c
                public void onClick(View view, int i4) {
                    OnPlayerSettingChange onPlayerSettingChange = MyPlayerSettingView.this.getOnPlayerSettingChange();
                    if (onPlayerSettingChange != null) {
                        onPlayerSettingChange.onAudioChange(i4 - 1);
                    }
                    ((PlayerSettingModel) MyPlayerSettingView.this.mainSettingList.get(5)).setShowValue(arrayList.get(i4).getTitle());
                    MyPlayerSettingView.this.onBack();
                }
            };
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showDmSetting() {
        refreshDynamicMenuValues();
        setMenuLevel(2);
        PlayerSettingAdapter gVar = this.mainAdapter;
        if (gVar != null) {
            gVar.submitItems(this.dmSettingList);
        }
        PlayerSettingAdapter gVar2 = this.mainAdapter;
        if (gVar2 == null) {
            return;
        }
        gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView.showDmSetting.1
            @Override // a5.c
            public void onClick(View view, int i4) {
                switch (i4) {
                    case DM_SETTING_DISPLAY_OPTIONS:
                        if (onPlayerSettingChange != null) onPlayerSettingChange.onDanmakuDisplayOptions();
                        break;
                    case 1:
                        ArrayList arrayList = new ArrayList();
                        PlayerSettingModel playerSettingModel = new PlayerSettingModel();
                        String string = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_switch);
                        Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
                        playerSettingModel.setTitle(string);
                        playerSettingModel.setType(1);
                        arrayList.add(playerSettingModel);
                        PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
                        MyPlayerSettingView myPlayerSettingView = MyPlayerSettingView.this;
                        String string2 = myPlayerSettingView.getContext().getString(com.xx.blbl.R.string.on);
                        Intrinsics.checkNotNullExpressionValue(string2, "getString(...)");
                        playerSettingModel2.setTitle(string2);
                        playerSettingModel2.setType(2);
                        playerSettingModel2.setCheck(myPlayerSettingView.getDmEnable());
                        arrayList.add(playerSettingModel2);
                        PlayerSettingModel playerSettingModel3 = new PlayerSettingModel();
                        MyPlayerSettingView myPlayerSettingView2 = MyPlayerSettingView.this;
                        String string3 = myPlayerSettingView2.getContext().getString(com.xx.blbl.R.string.off);
                        Intrinsics.checkNotNullExpressionValue(string3, "getString(...)");
                        playerSettingModel3.setTitle(string3);
                        playerSettingModel3.setType(2);
                        playerSettingModel3.setCheck(!myPlayerSettingView2.getDmEnable());
                        arrayList.add(playerSettingModel3);
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar3 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar3 != null) {
                            gVar3.submitItems(arrayList);
                        }
                        PlayerSettingAdapter gVar4 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar4 != null) {
                            final MyPlayerSettingView myPlayerSettingView3 = MyPlayerSettingView.this;
                            gVar4.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$4
                                @Override // a5.c
                                public void onClick(View view2, int i7) {
                                    myPlayerSettingView3.setDmEnable(i7 == 1);
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView3.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmEnableChange(i7 == 1);
                                    }
                                    myPlayerSettingView3.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                    case 2:
                        ArrayList arrayList2 = new ArrayList();
                        PlayerSettingModel playerSettingModel4 = new PlayerSettingModel();
                        String string4 = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_alpha);
                        Intrinsics.checkNotNullExpressionValue(string4, "getString(...)");
                        playerSettingModel4.setTitle(string4);
                        playerSettingModel4.setType(1);
                        arrayList2.add(playerSettingModel4);
                        float[] fArr = MyPlayerSettingView.DM_ALPHA_VALUES;
                        int length = fArr.length;
                        for (int i7 = 0; i7 < length; i7++) {
                            float f7 = fArr[i7];
                            PlayerSettingModel playerSettingModel5 = new PlayerSettingModel();
                            MyPlayerSettingView myPlayerSettingView4 = MyPlayerSettingView.this;
                            playerSettingModel5.setTitle(String.valueOf(f7));
                            playerSettingModel5.setType(2);
                            playerSettingModel5.setCheck(f7 == myPlayerSettingView4.getDmAlpha());
                            arrayList2.add(playerSettingModel5);
                        }
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar5 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar5 != null) {
                            gVar5.submitItems(arrayList2);
                        }
                        PlayerSettingAdapter gVar6 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar6 != null) {
                            final MyPlayerSettingView myPlayerSettingView5 = MyPlayerSettingView.this;
                            gVar6.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$7
                                @Override // a5.c
                                public void onClick(View view2, int i8) {
                                    int i9 = i8 - 1;
                                    myPlayerSettingView5.setDmAlpha(MyPlayerSettingView.DM_ALPHA_VALUES[i9]);
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView5.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmAlpha(MyPlayerSettingView.DM_ALPHA_VALUES[i9]);
                                    }
                                    myPlayerSettingView5.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                    case 3:
                        ArrayList arrayList3 = new ArrayList();
                        PlayerSettingModel playerSettingModel6 = new PlayerSettingModel();
                        String string5 = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_text_size);
                        Intrinsics.checkNotNullExpressionValue(string5, "getString(...)");
                        playerSettingModel6.setTitle(string5);
                        playerSettingModel6.setType(1);
                        arrayList3.add(playerSettingModel6);
                        int[] iArr = MyPlayerSettingView.DM_TEXT_SIZE_VALUES;
                        int length2 = iArr.length;
                        for (int i8 = 0; i8 < length2; i8++) {
                            int i9 = iArr[i8];
                            PlayerSettingModel playerSettingModel7 = new PlayerSettingModel();
                            MyPlayerSettingView myPlayerSettingView6 = MyPlayerSettingView.this;
                            playerSettingModel7.setTitle(String.valueOf(i9));
                            playerSettingModel7.setType(2);
                            playerSettingModel7.setCheck(i9 == myPlayerSettingView6.getDmTextScaleParam());
                            arrayList3.add(playerSettingModel7);
                        }
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar7 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar7 != null) {
                            gVar7.submitItems(arrayList3);
                        }
                        PlayerSettingAdapter gVar8 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar8 != null) {
                            final MyPlayerSettingView myPlayerSettingView7 = MyPlayerSettingView.this;
                            gVar8.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$10
                                @Override // a5.c
                                public void onClick(View view2, int i10) {
                                    int i11 = i10 - 1;
                                    myPlayerSettingView7.setDmTextScaleParam(MyPlayerSettingView.DM_TEXT_SIZE_VALUES[i11]);
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView7.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmTextSize(MyPlayerSettingView.DM_TEXT_SIZE_VALUES[i11]);
                                    }
                                    myPlayerSettingView7.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                    case 4:
                        ArrayList arrayList4 = new ArrayList();
                        PlayerSettingModel playerSettingModel8 = new PlayerSettingModel();
                        String string6 = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_screen_area);
                        Intrinsics.checkNotNullExpressionValue(string6, "getString(...)");
                        playerSettingModel8.setTitle(string6);
                        playerSettingModel8.setType(1);
                        arrayList4.add(playerSettingModel8);
                        for (DmScreenArea dmScreenArea : MyPlayerSettingView.DM_AREA_VALUES) {
                            PlayerSettingModel playerSettingModel9 = new PlayerSettingModel();
                            MyPlayerSettingView myPlayerSettingView8 = MyPlayerSettingView.this;
                            playerSettingModel9.setTitle(dmScreenArea.getShowName());
                            playerSettingModel9.setType(2);
                            playerSettingModel9.setCheck(dmScreenArea.getArea() == myPlayerSettingView8.getScreenPartParam());
                            arrayList4.add(playerSettingModel9);
                        }
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar9 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar9 != null) {
                            gVar9.submitItems(arrayList4);
                        }
                        PlayerSettingAdapter gVar10 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar10 != null) {
                            final MyPlayerSettingView myPlayerSettingView9 = MyPlayerSettingView.this;
                            gVar10.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$13
                                @Override // a5.c
                                public void onClick(View view2, int i10) {
                                    int i11 = i10 - 1;
                                    myPlayerSettingView9.setScreenPartParam(MyPlayerSettingView.DM_AREA_VALUES[i11].getArea());
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView9.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmScreenArea(MyPlayerSettingView.DM_AREA_VALUES[i11].getArea());
                                    }
                                    myPlayerSettingView9.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                    case 5:
                        ArrayList arrayList5 = new ArrayList();
                        PlayerSettingModel playerSettingModel10 = new PlayerSettingModel();
                        String string7 = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_speed);
                        Intrinsics.checkNotNullExpressionValue(string7, "getString(...)");
                        playerSettingModel10.setTitle(string7);
                        playerSettingModel10.setType(1);
                        arrayList5.add(playerSettingModel10);
                        int[] iArr2 = MyPlayerSettingView.DM_SPEED_VALUES;
                        int length3 = iArr2.length;
                        for (int i10 = 0; i10 < length3; i10++) {
                            int i11 = iArr2[i10];
                            PlayerSettingModel playerSettingModel11 = new PlayerSettingModel();
                            MyPlayerSettingView myPlayerSettingView10 = MyPlayerSettingView.this;
                            playerSettingModel11.setTitle(String.valueOf(i11));
                            playerSettingModel11.setType(2);
                            playerSettingModel11.setCheck(i11 == myPlayerSettingView10.getDmSpeedParam());
                            arrayList5.add(playerSettingModel11);
                        }
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar11 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar11 != null) {
                            gVar11.submitItems(arrayList5);
                        }
                        PlayerSettingAdapter gVar12 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar12 != null) {
                            final MyPlayerSettingView myPlayerSettingView11 = MyPlayerSettingView.this;
                            gVar12.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$16
                                @Override // a5.c
                                public void onClick(View view2, int i12) {
                                    int i13 = i12 - 1;
                                    myPlayerSettingView11.setDmSpeedParam(MyPlayerSettingView.DM_SPEED_VALUES[i13]);
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView11.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmSpeed(MyPlayerSettingView.DM_SPEED_VALUES[i13]);
                                    }
                                    myPlayerSettingView11.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                    case 6:
                        ArrayList arrayList6 = new ArrayList();
                        PlayerSettingModel playerSettingModel12 = new PlayerSettingModel();
                        String string8 = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_allow_top);
                        Intrinsics.checkNotNullExpressionValue(string8, "getString(...)");
                        playerSettingModel12.setTitle(string8);
                        playerSettingModel12.setType(1);
                        arrayList6.add(playerSettingModel12);
                        PlayerSettingModel playerSettingModel13 = new PlayerSettingModel();
                        MyPlayerSettingView myPlayerSettingView12 = MyPlayerSettingView.this;
                        String string9 = myPlayerSettingView12.getContext().getString(com.xx.blbl.R.string.on);
                        Intrinsics.checkNotNullExpressionValue(string9, "getString(...)");
                        playerSettingModel13.setTitle(string9);
                        playerSettingModel13.setType(2);
                        playerSettingModel13.setCheck(myPlayerSettingView12.getDmAllowTop());
                        arrayList6.add(playerSettingModel13);
                        PlayerSettingModel playerSettingModel14 = new PlayerSettingModel();
                        MyPlayerSettingView myPlayerSettingView13 = MyPlayerSettingView.this;
                        String string10 = myPlayerSettingView13.getContext().getString(com.xx.blbl.R.string.off);
                        Intrinsics.checkNotNullExpressionValue(string10, "getString(...)");
                        playerSettingModel14.setTitle(string10);
                        playerSettingModel14.setType(2);
                        playerSettingModel14.setCheck(!myPlayerSettingView13.getDmAllowTop());
                        arrayList6.add(playerSettingModel14);
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar13 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar13 != null) {
                            gVar13.submitItems(arrayList6);
                        }
                        PlayerSettingAdapter gVar14 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar14 != null) {
                            final MyPlayerSettingView myPlayerSettingView14 = MyPlayerSettingView.this;
                            gVar14.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$20
                                @Override // a5.c
                                public void onClick(View view2, int i12) {
                                    myPlayerSettingView14.setDmAllowTop(i12 == 1);
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView14.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmAllowTop(i12 == 1);
                                    }
                                    myPlayerSettingView14.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                    case 7:
                        ArrayList arrayList7 = new ArrayList();
                        PlayerSettingModel playerSettingModel15 = new PlayerSettingModel();
                        String string11 = MyPlayerSettingView.this.getContext().getString(com.xx.blbl.R.string.dm_allow_bottom);
                        Intrinsics.checkNotNullExpressionValue(string11, "getString(...)");
                        playerSettingModel15.setTitle(string11);
                        playerSettingModel15.setType(1);
                        arrayList7.add(playerSettingModel15);
                        PlayerSettingModel playerSettingModel16 = new PlayerSettingModel();
                        MyPlayerSettingView myPlayerSettingView15 = MyPlayerSettingView.this;
                        String string12 = myPlayerSettingView15.getContext().getString(com.xx.blbl.R.string.on);
                        Intrinsics.checkNotNullExpressionValue(string12, "getString(...)");
                        playerSettingModel16.setTitle(string12);
                        playerSettingModel16.setType(2);
                        playerSettingModel16.setCheck(myPlayerSettingView15.getDmAllowBottom());
                        arrayList7.add(playerSettingModel16);
                        PlayerSettingModel playerSettingModel17 = new PlayerSettingModel();
                        MyPlayerSettingView myPlayerSettingView16 = MyPlayerSettingView.this;
                        String string13 = myPlayerSettingView16.getContext().getString(com.xx.blbl.R.string.off);
                        Intrinsics.checkNotNullExpressionValue(string13, "getString(...)");
                        playerSettingModel17.setTitle(string13);
                        playerSettingModel17.setType(2);
                        playerSettingModel17.setCheck(!myPlayerSettingView16.getDmAllowBottom());
                        arrayList7.add(playerSettingModel17);
                        MyPlayerSettingView.this.setMenuLevel(3);
                        PlayerSettingAdapter gVar15 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar15 != null) {
                            gVar15.submitItems(arrayList7);
                        }
                        PlayerSettingAdapter gVar16 = MyPlayerSettingView.this.mainAdapter;
                        if (gVar16 != null) {
                            final MyPlayerSettingView myPlayerSettingView17 = MyPlayerSettingView.this;
                            gVar16.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showDmSetting$1$onClick$24
                                @Override // a5.c
                                public void onClick(View view2, int i12) {
                                    myPlayerSettingView17.setDmAllowBottom(i12 == 1);
                                    OnPlayerSettingInnerChange onPlayerSettingInnerChange = myPlayerSettingView17.getOnPlayerSettingInnerChange();
                                    if (onPlayerSettingInnerChange != null) {
                                        onPlayerSettingInnerChange.onDmAllowBottom(i12 == 1);
                                    }
                                    myPlayerSettingView17.showDmSetting();
                                }
                            };
                            break;
                        }
                        break;
                }
            }
        };
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showPlaybackSpeed() {
        final ArrayList<PlayerSettingModel> arrayList = new ArrayList<>();
        PlayerSettingModel playerSettingModel = new PlayerSettingModel();
        String string = getContext().getString(com.xx.blbl.R.string.playSpeed);
        Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
        playerSettingModel.setTitle(string);
        playerSettingModel.setType(1);
        arrayList.add(playerSettingModel);
        float[] fArr = PLAYBACK_SPEEDS;
        int length = fArr.length;
        for (int i4 = 0; i4 < length; i4++) {
            float f7 = fArr[i4];
            PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
            StringBuilder sb = new StringBuilder();
            sb.append(f7);
            sb.append('x');
            playerSettingModel2.setTitle(sb.toString());
            playerSettingModel2.setType(2);
            playerSettingModel2.setCheck(f7 == this.currentSpeed);
            arrayList.add(playerSettingModel2);
        }
        setMenuLevel(2);
        PlayerSettingAdapter gVar = this.mainAdapter;
        if (gVar != null) {
            gVar.submitItems(arrayList);
        }
        PlayerSettingAdapter gVar2 = this.mainAdapter;
        if (gVar2 == null) {
            return;
        }
        gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView.showPlaybackSpeed.3
            @Override // a5.c
            public void onClick(View view, int i7) {
                int i8;
                if (i7 <= 0 || (i8 = i7 - 1) >= MyPlayerSettingView.PLAYBACK_SPEEDS.length || i7 >= arrayList.size()) {
                    return;
                }
                OnPlayerSettingInnerChange onPlayerSettingInnerChange = MyPlayerSettingView.this.getOnPlayerSettingInnerChange();
                if (onPlayerSettingInnerChange != null) {
                    onPlayerSettingInnerChange.onPlaybackSpeedChange(MyPlayerSettingView.PLAYBACK_SPEEDS[i8]);
                }
                ((PlayerSettingModel) MyPlayerSettingView.this.mainSettingList.get(2)).setShowValue(arrayList.get(i7).getTitle());
                MyPlayerSettingView.this.onBack();
            }
        };
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showScreenRatio() {
        String[] stringArray = getResources().getStringArray(com.xx.blbl.R.array.screen_ratios);
        Intrinsics.checkNotNullExpressionValue(stringArray, "getStringArray(...)");
        final ArrayList<PlayerSettingModel> arrayList = new ArrayList<>();
        PlayerSettingModel playerSettingModel = new PlayerSettingModel();
        String string = getContext().getString(com.xx.blbl.R.string.screen_ratio);
        Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
        playerSettingModel.setTitle(string);
        playerSettingModel.setType(1);
        arrayList.add(playerSettingModel);
        int length = stringArray.length;
        int i4 = 0;
        while (i4 < length) {
            String str = stringArray[i4];
            PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
            Intrinsics.checkNotNull(str);
            playerSettingModel2.setTitle(str);
            playerSettingModel2.setType(2);
            playerSettingModel2.setCheck(i4 == this.currentScreenRatio);
            arrayList.add(playerSettingModel2);
            i4++;
        }
        setMenuLevel(2);
        PlayerSettingAdapter gVar = this.mainAdapter;
        if (gVar != null) {
            gVar.submitItems(arrayList);
        }
        PlayerSettingAdapter gVar2 = this.mainAdapter;
        if (gVar2 == null) {
            return;
        }
        gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView.showScreenRatio.3
            @Override // a5.c
            public void onClick(View view, int i7) {
                OnPlayerSettingInnerChange onPlayerSettingInnerChange = MyPlayerSettingView.this.getOnPlayerSettingInnerChange();
                if (onPlayerSettingInnerChange != null) {
                    onPlayerSettingInnerChange.onAspectRatioChange(i7 - 1);
                }
                MyPlayerSettingView.this.setCurrentScreenRatio(i7 - 1);
                ((PlayerSettingModel) MyPlayerSettingView.this.mainSettingList.get(6)).setShowValue(arrayList.get(i7).getTitle());
                MyPlayerSettingView.this.onBack();
            }
        };
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showSubtitles() {
        List<SubtitleInfoModel> list = this.subtitles;
        if (list != null) {
            final ArrayList<PlayerSettingModel> arrayList = new ArrayList<>();
            PlayerSettingModel playerSettingModel = new PlayerSettingModel();
            String string = getContext().getString(com.xx.blbl.R.string.subtitle);
            Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
            playerSettingModel.setTitle(string);
            playerSettingModel.setType(1);
            arrayList.add(playerSettingModel);
            int safePos = (this.currentSubtitlePosition >= 0 && this.currentSubtitlePosition < list.size())
                    ? this.currentSubtitlePosition : -1;
            String selectedId = safePos >= 0 ? list.get(safePos).getId() : null;
            for (SubtitleInfoModel subtitleInfoModel : list) {
                PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
                playerSettingModel2.setTitle(formatSubtitleLabel(subtitleInfoModel));
                playerSettingModel2.setType(2);
                playerSettingModel2.setCheck(selectedId != null && Intrinsics.areEqual(subtitleInfoModel.getId(), selectedId));
                arrayList.add(playerSettingModel2);
            }
            setMenuLevel(2);
            PlayerSettingAdapter gVar = this.mainAdapter;
            if (gVar != null) {
                gVar.submitItems(arrayList);
            }
            PlayerSettingAdapter gVar2 = this.mainAdapter;
            if (gVar2 == null) {
                return;
            }
            gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showSubtitles$1$3
                @Override // a5.c
                public void onClick(View view, int i4) {
                    if (i4 <= 0 || i4 >= arrayList.size()) {
                        return;
                    }
                    MyPlayerSettingView.this.currentSubtitlePosition = i4 - 1;
                    OnPlayerSettingChange onPlayerSettingChange = MyPlayerSettingView.this.getOnPlayerSettingChange();
                    if (onPlayerSettingChange != null) {
                        onPlayerSettingChange.onSubtitleChange(i4 - 1);
                    }
                    ((PlayerSettingModel) MyPlayerSettingView.this.mainSettingList.get(3)).setShowValue(arrayList.get(i4).getTitle());
                    MyPlayerSettingView.this.onBack();
                }
            };
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showVideoCodec() {
        List<? extends VideoCodecEnum> list = this.videoCodecs;
        if (list != null) {
            final ArrayList<PlayerSettingModel> arrayList = new ArrayList<>();
            PlayerSettingModel playerSettingModel = new PlayerSettingModel();
            String string = getContext().getString(com.xx.blbl.R.string.video_codec);
            Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
            playerSettingModel.setTitle(string);
            playerSettingModel.setType(1);
            arrayList.add(playerSettingModel);
            for (VideoCodecEnum videoCodecEnum : list) {
                PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
                playerSettingModel2.setTitle(videoCodecEnum.getShowName());
                playerSettingModel2.setType(2);
                // No highlight when the installed source names no codec, so a cleared row
                // cannot keep the previous episode's codec looking selected.
                playerSettingModel2.setCheck(
                        PlaybackLabels.highlights(this.currentVideoCodec, videoCodecEnum));
                arrayList.add(playerSettingModel2);
            }
            setMenuLevel(2);
            PlayerSettingAdapter gVar = this.mainAdapter;
            if (gVar != null) {
                gVar.submitItems(arrayList);
            }
            PlayerSettingAdapter gVar2 = this.mainAdapter;
            if (gVar2 == null) {
                return;
            }
            gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showVideoCodec$1$3
                @Override // a5.c
                public void onClick(View view, int i4) {
                    OnPlayerSettingChange onPlayerSettingChange = MyPlayerSettingView.this.getOnPlayerSettingChange();
                    if (onPlayerSettingChange != null) {
                        onPlayerSettingChange.onVideoCodecChange(i4 - 1);
                    }
                    // Same as the quality menu: the click is a request, and the track that is
                    // actually installed (which can fall back to another codec) writes the row.
                    MyPlayerSettingView.this.onBack();
                }
            };
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void showVideoQualityMenu() {
        String string;
        List<? extends VideoQuality> list = this.videoQualities;
        if (list != null) {
            final ArrayList<PlayerSettingModel> arrayList = new ArrayList<>();
            int i4 = getContext().getSharedPreferences("BLBL", 0).getInt("defaultResolution", 64);
            PlayerSettingModel playerSettingModel = new PlayerSettingModel();
            String string2 = getContext().getString(com.xx.blbl.R.string.video_quality);
            Intrinsics.checkNotNullExpressionValue(string2, "getString(...)");
            playerSettingModel.setTitle(string2);
            if (i4 == 80 && this.tempManager.isVip) {
                string = getContext().getString(com.xx.blbl.R.string.more_quality_tip);
                Intrinsics.checkNotNullExpressionValue(string, "getString(...)");
            } else {
                string = "";
            }
            playerSettingModel.setShowValue(string);
            playerSettingModel.setType(1);
            arrayList.add(playerSettingModel);
            for (VideoQuality videoQuality : list) {
                PlayerSettingModel playerSettingModel2 = new PlayerSettingModel();
                playerSettingModel2.setTitle(videoQuality.getShowName());
                playerSettingModel2.setShowValue(String.valueOf(videoQuality.getCode()));
                playerSettingModel2.setType(2);
                // A null applied tier highlights nothing, matching the cleared row.
                playerSettingModel2.setCheck(
                        PlaybackLabels.highlights(this.currentVideoQuality, videoQuality));
                arrayList.add(playerSettingModel2);
            }
            setMenuLevel(2);
            PlayerSettingAdapter gVar = this.mainAdapter;
            if (gVar != null) {
                gVar.submitItems(arrayList);
            }
            PlayerSettingAdapter gVar2 = this.mainAdapter;
            if (gVar2 == null) {
                return;
            }
            gVar2.itemClickListener = new com.xx.blbl.ui.adapter.OnItemClickListener() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView$showVideoQualityMenu$1$3
                @Override // a5.c
                public void onClick(View view, int i7) {
                    OnPlayerSettingChange onPlayerSettingChange = MyPlayerSettingView.this.getOnPlayerSettingChange();
                    if (onPlayerSettingChange != null) {
                        onPlayerSettingChange.onVideoQualityChange(i7 - 1);
                    }
                    // Do not write the clicked title here: the tier is a request, and the
                    // response may serve another one (DURL answers with its own quality).
                    // The row is updated from the installed source once u.Y succeeds, so a
                    // stale or unserved menu entry cannot show itself as the active tier.
                    MyPlayerSettingView.this.onBack();
                }
            };
        }
    }

    public final void dmEnableClick() {
        setDmEnable(!this.dmEnable);
        OnPlayerSettingInnerChange onPlayerSettingInnerChange = this.onPlayerSettingInnerChange;
        if (onPlayerSettingInnerChange != null) {
            onPlayerSettingInnerChange.onDmEnableChange(this.dmEnable);
        }
    }

    public final List<AudioQuality> getAudioQualities() {
        return (List<AudioQuality>) this.audioQualities;
    }

    public final AudioQuality getCurrentAudioQuality() {
        return this.currentAudioQuality;
    }

    public final int getCurrentScreenRatio() {
        return this.currentScreenRatio;
    }

    public final float getCurrentSpeed() {
        return this.currentSpeed;
    }

    public final int getCurrentSubtitlePosition() {
        return this.currentSubtitlePosition;
    }

    public final VideoCodecEnum getCurrentVideoCodec() {
        return this.currentVideoCodec;
    }

    public final VideoQuality getCurrentVideoQuality() {
        return this.currentVideoQuality;
    }

    public final boolean getDmAllowBottom() {
        return this.dmAllowBottom;
    }

    public final boolean getDmAllowTop() {
        return this.dmAllowTop;
    }

    public final float getDmAlpha() {
        return this.dmAlpha;
    }

    public final boolean getDmEnable() {
        return this.dmEnable;
    }

    public final int getDmSpeedParam() {
        return this.dmSpeedParam;
    }

    public final int getDmTextScaleParam() {
        return this.dmTextScaleParam;
    }

    @Override // org.koin.core.component.KoinComponent
    public Koin getKoin() {
        return GlobalContext.INSTANCE.get();
    }

    public final OnPlayerSettingChange getOnPlayerSettingChange() {
        return this.onPlayerSettingChange;
    }

    public final OnPlayerSettingInnerChange getOnPlayerSettingInnerChange() {
        return this.onPlayerSettingInnerChange;
    }

    public final int getScreenPartParam() {
        return this.screenPartParam;
    }

    public final List<SubtitleInfoModel> getSubtitles() {
        return this.subtitles;
    }

    public final List<VideoCodecEnum> getVideoCodecs() {
        return (List<VideoCodecEnum>) this.videoCodecs;
    }

    public final List<VideoQuality> getVideoQualities() {
        return (List<VideoQuality>) this.videoQualities;
    }

    public final boolean isShowing() {
        return getVisibility() == 0;
    }

    public final void onBack() {
        int i4 = this.menuLevel;
        if (i4 <= 1) {
            showHide(false);
            return;
        }
        if (i4 == 3) {
            setMenuLevel(2);
            showDmSetting();
            return;
        }
        setMenuLevel(1);
        refreshDynamicMenuValues();
        PlayerSettingAdapter gVar = this.mainAdapter;
        if (gVar != null) {
            gVar.submitItems(this.mainSettingList);
        }
    }

    @Override // android.view.View.OnClickListener
    public void onClick(View view) {
        if (view == null || view.getId() != com.xx.blbl.R.id.view_button) {
            return;
        }
        onBack();
    }

    public final void setAudioQualities(List<? extends AudioQuality> list) {
        this.audioQualities = list;
    }

    public final void setCurrentAudioQuality(AudioQuality value) {
        PlayerSettingAdapter gVar;
        Intrinsics.checkNotNullParameter(value, "value");
        this.currentAudioQuality = value;
        if (this.mainSettingList.size() > 5) {
            this.mainSettingList.get(5).setShowValue(value.getShowName());
            if (this.menuLevel != 1 || (gVar = this.mainAdapter) == null) {
                return;
            }
            gVar.updateItemValue(5, value.getShowName());
        }
    }

    public final void setCurrentScreenRatio(int i4) {
        PlayerSettingAdapter gVar;
        this.currentScreenRatio = i4;
        String[] stringArray = getResources().getStringArray(com.xx.blbl.R.array.screen_ratios);
        Intrinsics.checkNotNullExpressionValue(stringArray, "getStringArray(...)");
        if (this.mainSettingList.size() > 6) {
            PlayerSettingModel playerSettingModel = this.mainSettingList.get(6);
            String str = stringArray[i4];
            Intrinsics.checkNotNullExpressionValue(str, "get(...)");
            playerSettingModel.setShowValue(str);
            if (this.menuLevel != 1 || (gVar = this.mainAdapter) == null) {
                return;
            }
            String str2 = stringArray[i4];
            Intrinsics.checkNotNullExpressionValue(str2, "get(...)");
            gVar.updateItemValue(6, str2);
        }
    }

    public final void setCurrentSpeed(float f7) {
        PlayerSettingAdapter gVar;
        this.currentSpeed = f7;
        if (this.mainSettingList.size() > 2) {
            PlayerSettingModel playerSettingModel = this.mainSettingList.get(2);
            StringBuilder sb = new StringBuilder();
            sb.append(f7);
            sb.append('x');
            playerSettingModel.setShowValue(sb.toString());
            if (this.menuLevel != 1 || (gVar = this.mainAdapter) == null) {
                return;
            }
            StringBuilder sb2 = new StringBuilder();
            sb2.append(f7);
            sb2.append('x');
            gVar.updateItemValue(2, sb2.toString());
        }
    }

    public final void setCurrentSubtitlePosition(int i4) {
        List<SubtitleInfoModel> list;
        PlayerSettingAdapter gVar;
        this.currentSubtitlePosition = i4;
        if (this.mainSettingList.size() <= 3 || (list = this.subtitles) == null) {
            return;
        }
        Intrinsics.checkNotNull(list);
        if (this.currentSubtitlePosition >= 0 && list.size() > this.currentSubtitlePosition) {
            String label = formatSubtitleLabel(list.get(this.currentSubtitlePosition));
            PlayerSettingModel playerSettingModel = this.mainSettingList.get(3);
            playerSettingModel.setShowValue(label);
            if (this.menuLevel != 1 || (gVar = this.mainAdapter) == null) {
                return;
            }
            gVar.updateItemValue(3, label);
        }
    }

    private String formatSubtitleLabel(SubtitleInfoModel item) {
        return com.xx.blbl.playback.SubtitleSelector.formatLabel(
                item,
                getContext().getString(com.xx.blbl.R.string.subtitle_ai_suffix),
                getContext().getString(com.xx.blbl.R.string.subtitle_ai_translate_suffix));
    }

    public final void setCurrentVideoCodec(VideoCodecEnum value) {
        PlayerSettingAdapter gVar;
        this.currentVideoCodec = value;
        if (this.mainSettingList.size() > 4) {
            // A null codec means the installed source does not name one (DURL, or an unknown
            // track codec): show the neutral label and drop the previous episode's value.
            String text = PlaybackLabels.codec(value,
                    getContext().getString(com.xx.blbl.R.string.exo_track_unknown));
            this.mainSettingList.get(4).setShowValue(text);
            if (this.menuLevel != 1 || (gVar = this.mainAdapter) == null) {
                return;
            }
            gVar.updateItemValue(4, text);
        }
    }

    public final void setCurrentVideoQuality(VideoQuality videoQuality) {
        PlayerSettingAdapter gVar;
        this.currentVideoQuality = videoQuality;
        if (this.mainSettingList.size() <= 1) {
            return;
        }
        // A null tier means the installed source does not name one: show the neutral label
        // instead of leaving the previous episode's tier in the row. A null current value also
        // means the quality menu highlights no entry, so a cleared row cannot look selected.
        String value = PlaybackLabels.quality(videoQuality,
                getContext().getString(com.xx.blbl.R.string.exo_track_unknown));
        this.mainSettingList.get(1).setShowValue(value);
        if (this.menuLevel != 1 || (gVar = this.mainAdapter) == null) {
            return;
        }
        gVar.updateItemValue(1, value);
    }

    public final void setDmAllowBottom(boolean z7) {
        this.dmAllowBottom = z7;
        if (this.dmSettingList.size() > 7) {
            this.dmSettingList.get(7).setShowValue(z7 ? "开" : "关");
        }
    }

    public final void setDmAllowTop(boolean z7) {
        this.dmAllowTop = z7;
        if (this.dmSettingList.size() > 6) {
            this.dmSettingList.get(6).setShowValue(z7 ? "开" : "关");
        }
    }

    public final void setDmAlpha(float f7) {
        this.dmAlpha = f7;
        if (this.dmSettingList.size() > 2) {
            this.dmSettingList.get(2).setShowValue(String.valueOf(f7));
        }
    }

    public final void setDmEnable(boolean z7) {
        this.dmEnable = z7;
        if (this.dmSettingList.size() > 1) {
            this.dmSettingList.get(1).setShowValue(z7 ? "开" : "关");
        }
    }

    public final void setDmSpeedParam(int i4) {
        this.dmSpeedParam = i4;
        if (this.dmSettingList.size() > 5) {
            this.dmSettingList.get(5).setShowValue(String.valueOf(i4));
        }
    }

    public final void setDmTextScaleParam(int i4) {
        this.dmTextScaleParam = i4;
        if (this.dmSettingList.size() > 3) {
            this.dmSettingList.get(3).setShowValue(String.valueOf(i4));
        }
    }

    public final void setOnPlayerSettingChange(OnPlayerSettingChange onPlayerSettingChange) {
        this.onPlayerSettingChange = onPlayerSettingChange;
    }

    public final void setOnPlayerSettingInnerChange(OnPlayerSettingInnerChange onPlayerSettingInnerChange) {
        this.onPlayerSettingInnerChange = onPlayerSettingInnerChange;
    }

    public final void setScreenPartParam(int i4) {
        this.screenPartParam = i4;
        if (this.dmSettingList.size() > 4) {
            for (DmScreenArea dmScreenArea : DmScreenArea.values()) {
                if (dmScreenArea.getArea() == i4) {
                    this.dmSettingList.get(4).setShowValue(dmScreenArea.getShowName());
                }
            }
        }
    }

    public final void setSubtitles(List<SubtitleInfoModel> list) {
        this.subtitles = list;
    }

    public final void setVideoCodecs(List<? extends VideoCodecEnum> list) {
        this.videoCodecs = list;
    }

    public final void setVideoQualities(List<? extends VideoQuality> list) {
        this.videoQualities = list;
    }

    public final void showHide(boolean z7) {
        if (!z7) {
            animate().translationX(getWidth()).alpha(0.0f).setListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView.showHide.2
                @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
                public void onAnimationEnd(Animator animation) {
                    Intrinsics.checkNotNullParameter(animation, "animation");
                    super.onAnimationEnd(animation);
                    MyPlayerSettingView.this.setVisibility(8);
                }
            });
            return;
        }
        refreshDynamicMenuValues();
        setVisibility(0);
        setAlpha(0.0f);
        animate().translationX(0.0f).alpha(1.0f).setListener(new AnimatorListenerAdapter() { // from class: com.xx.blbl.ui.view.exoplayer.MyPlayerSettingView.showHide.1
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animation) {
                Intrinsics.checkNotNullParameter(animation, "animation");
                super.onAnimationEnd(animation);
                MyPlayerSettingView.this.setMenuLevel(1);
                PlayerSettingAdapter gVar = MyPlayerSettingView.this.mainAdapter;
                if (gVar != null) {
                    gVar.submitItems(MyPlayerSettingView.this.mainSettingList);
                }
                RecyclerView recyclerView = MyPlayerSettingView.this.recyclerView;
                if (recyclerView != null) {
                    recyclerView.requestFocus();
                }
            }
        });
    }
}
