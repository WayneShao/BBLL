package com.xx.blbl.ui.fragment;

import android.view.View;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.model.SettingModel;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.settings.SettingsAdapter;
import com.xx.blbl.ui.settings.SettingsDivider;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineStart;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class SettingsFragment extends com.xx.blbl.ui.BaseFragment implements View.OnClickListener {

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public LinearLayoutCompat commonTabButton;
    public LinearLayoutCompat playTabButton;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public LinearLayoutCompat danmakuTabButton;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public LinearLayoutCompat aboutTabButton;
    public LinearLayoutCompat deviceTabButton;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public RecyclerView settingsRecyclerView;
    public LinearLayoutCompat aboutContainer;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public SettingsAdapter settingsAdapter;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public int currentSection;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public List commonSettings;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public List playerSettings;
    public List danmakuSettings;

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final SettingsMenuActionHandler danmakuClickListener;

    /* JADX INFO: renamed from: Y0, reason: collision with root package name */
    public final SettingsItemClickHandler zoneCallback;

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public final com.xx.blbl.session.SessionState session = (com.xx.blbl.session.SessionState) KoinJavaComponent.get(com.xx.blbl.session.SessionState.class);

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public final ArrayList deviceSettings = new ArrayList();

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public final SettingsMenuActionHandler commonClickListener = new SettingsMenuActionHandler(this, 0);

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public final SettingsItemClickHandler playerClickListener = new SettingsItemClickHandler(this, 2);

    public SettingsFragment() {
        int i4 = 1;
        this.danmakuClickListener = new SettingsMenuActionHandler(this, i4);
        this.zoneCallback = new SettingsItemClickHandler(this, i4);
    }

    public static final void updateSettingValue(SettingsFragment kVar, int i4, int i7, String text) {
        if (i4 == 0) {
            List list = kVar.commonSettings;
            if (list == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourceCommon");
                throw null;
            }
            ((SettingModel) list.get(i7)).setInfo(text);
        } else if (i4 == 1) {
            List list2 = kVar.playerSettings;
            if (list2 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourcePlayer");
                throw null;
            }
            ((SettingModel) list2.get(i7)).setInfo(text);
        } else if (i4 == 2) {
            List list3 = kVar.danmakuSettings;
            if (list3 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourceDm");
                throw null;
            }
            ((SettingModel) list3.get(i7)).setInfo(text);
        } else if (i4 == 4) {
            ((SettingModel) kVar.deviceSettings.get(i7)).setInfo(text);
        }
        if (kVar.currentSection == i4) {
            SettingsAdapter jVar = kVar.settingsAdapter;
            if (jVar == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            kotlin.jvm.internal.Intrinsics.checkNotNullParameter(text, "text");
            if (i7 >= 0) {
                ArrayList arrayList = (ArrayList) jVar.items;
                if (i7 < arrayList.size()) {
                    ((SettingModel) arrayList.get(i7)).setInfo(text);
                    jVar.notifyItemChanged(i7);
                }
            }
        }
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_settings;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        Presentation.settings(view);
        String strN = getString(com.xx.blbl.R.string.setting);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN, "getString(...)");
        setTitle(strN);
        View viewFindViewById = view.findViewById(com.xx.blbl.R.id.recyclerViewSetting);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        RecyclerView recyclerView = (RecyclerView) viewFindViewById;
        this.settingsRecyclerView = recyclerView;
        recyclerView.setLayoutManager(new LinearLayoutManager(view.getContext(), 1, false));
        SettingsAdapter jVar = new SettingsAdapter();
        this.settingsAdapter = jVar;
        RecyclerView recyclerView2 = this.settingsRecyclerView;
        if (recyclerView2 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
            throw null;
        }
        recyclerView2.setAdapter(jVar);
        RecyclerView recyclerView3 = this.settingsRecyclerView;
        if (recyclerView3 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
            throw null;
        }
        recyclerView3.addItemDecoration(new SettingsDivider(view.getContext()));
        String strN2 = getString(com.xx.blbl.R.string.clear_cache);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN2, "getString(...)");
        SettingModel settingModel = new SettingModel(strN2, "0.0kb");
        String strN3 = getString(com.xx.blbl.R.string.cache_limit);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN3, "getString(...)");
        SettingModel settingModel2 = new SettingModel(strN3, "不限制");
        String strN4 = getString(com.xx.blbl.R.string.check_version);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN4, "getString(...)");
        SettingModel settingModel3 = new SettingModel(strN4, com.xx.blbl.BuildConfig.VERSION_NAME);
        String strN5 = getString(com.xx.blbl.R.string.default_start_page);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN5, "getString(...)");
        SettingModel settingModel4 = new SettingModel(strN5, "热门");
        String strN6 = getString(com.xx.blbl.R.string.image_quality);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN6, "getString(...)");
        SettingModel settingModel5 = new SettingModel(strN6, "中尺寸");
        String strN7 = getString(com.xx.blbl.R.string.theme);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN7, "getString(...)");
        SettingModel settingModel6 = new SettingModel(strN7, "黑色");
        String strN8 = getString(com.xx.blbl.R.string.fullscreen_app);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN8, "getString(...)");
        this.commonSettings = kotlin.collections.CollectionsKt.listOf(settingModel, settingModel2, settingModel3, settingModel4, settingModel5, settingModel6, new SettingModel(strN8, "开"));
        String strN9 = getString(com.xx.blbl.R.string.default_video_quality);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN9, "getString(...)");
        SettingModel settingModel7 = new SettingModel(strN9, "1080P");
        String strN10 = getString(com.xx.blbl.R.string.default_audio_track);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN10, "getString(...)");
        SettingModel settingModel8 = new SettingModel(strN10, "192kbps");
        String strN11 = getString(com.xx.blbl.R.string.default_play_speed);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN11, "getString(...)");
        SettingModel settingModel9 = new SettingModel(strN11, "1.0");
        String strN12 = getString(com.xx.blbl.R.string.after_play);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN12, "getString(...)");
        SettingModel settingModel10 = new SettingModel(strN12, "开");
        String strN13 = getString(com.xx.blbl.R.string.play_finish_exit_player);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN13, "getString(...)");
        SettingModel settingModel11 = new SettingModel(strN13, "开");
        String strN14 = getString(com.xx.blbl.R.string.show_re_ff);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN14, "getString(...)");
        SettingModel settingModel12 = new SettingModel(strN14, "关");
        String strN15 = getString(com.xx.blbl.R.string.video_codec);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN15, "getString(...)");
        SettingModel settingModel13 = new SettingModel(strN15, "AVC");
        String strN16 = getString(com.xx.blbl.R.string.show_subtitle_default);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN16, "getString(...)");
        SettingModel settingModel14 = new SettingModel(strN16, "关");
        String strN17 = getString(com.xx.blbl.R.string.subtitle_text_size);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN17, "getString(...)");
        SettingModel settingModel15 = new SettingModel(strN17, "40");
        String strN18 = getString(com.xx.blbl.R.string.show_debug);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN18, "getString(...)");
        SettingModel settingModel16 = new SettingModel(strN18, "关");
        String strN19 = getString(com.xx.blbl.R.string.show_video_detail);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN19, "getString(...)");
        SettingModel settingModel17 = new SettingModel(strN19, "关");
        String strN20 = getString(com.xx.blbl.R.string.show_bottom_progress_bar);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN20, "getString(...)");
        SettingModel settingModel18 = new SettingModel(strN20, "关");
        String strN21 = getString(com.xx.blbl.R.string.simple_key_press);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN21, "getString(...)");
        SettingModel settingModel19 = new SettingModel(strN21, "关");
        String strN22 = getString(com.xx.blbl.R.string.give_coin_number);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN22, "getString(...)");
        SettingModel settingModel20 = new SettingModel(strN22, "2");
        String strN23 = getString(com.xx.blbl.R.string.show_next_previous);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN23, "getString(...)");
        SettingModel settingModel21 = new SettingModel(strN23, "关");
        String strN24 = getString(com.xx.blbl.R.string.show_dm_switch);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN24, "getString(...)");
        SettingModel settingModel22 = new SettingModel(strN24, "关");
        String strN25 = getString(com.xx.blbl.R.string.ff_seek_second);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN25, "getString(...)");
        String incognitoTitle = getString(com.xx.blbl.R.string.incognito_menu);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(incognitoTitle, "getString(...)");
        String bufferPresetTitle = getString(com.xx.blbl.R.string.buffer_preset_menu);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(bufferPresetTitle, "getString(...)");
        this.playerSettings = kotlin.collections.CollectionsKt.listOf(settingModel7, settingModel8, settingModel9, settingModel10, settingModel11, settingModel12, settingModel13, settingModel14, settingModel15, settingModel16, settingModel17, settingModel18, settingModel19, settingModel20, settingModel21, settingModel22, new SettingModel(strN25, "10s"), new SettingModel(incognitoTitle, "关"), new SettingModel(bufferPresetTitle, getString(com.xx.blbl.R.string.buffer_preset_balanced)));
        String strN26 = getString(com.xx.blbl.R.string.dm_switch);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN26, "getString(...)");
        SettingModel settingModel23 = new SettingModel(strN26, "开");
        String strN27 = getString(com.xx.blbl.R.string.dm_alpha);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN27, "getString(...)");
        SettingModel settingModel24 = new SettingModel(strN27, "0.8");
        String strN28 = getString(com.xx.blbl.R.string.dm_text_size);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN28, "getString(...)");
        SettingModel settingModel25 = new SettingModel(strN28, "中号");
        String strN29 = getString(com.xx.blbl.R.string.dm_screen_area);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN29, "getString(...)");
        SettingModel settingModel26 = new SettingModel(strN29, "1/2");
        String strN30 = getString(com.xx.blbl.R.string.dm_speed);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN30, "getString(...)");
        SettingModel settingModel27 = new SettingModel(strN30, "4");
        String strN31 = getString(com.xx.blbl.R.string.dm_allow_top);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN31, "getString(...)");
        SettingModel settingModel28 = new SettingModel(strN31, "关");
        String strN32 = getString(com.xx.blbl.R.string.dm_allow_bottom);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN32, "getString(...)");
        SettingModel settingModel29 = new SettingModel(strN32, "关");
        String strN33 = getString(com.xx.blbl.R.string.dm_filter_weight);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN33, "getString(...)");
        SettingModel settingModel30 = new SettingModel(strN33, "关");
        String strN34 = getString(com.xx.blbl.R.string.allow_vip_colorful_dm);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN34, "getString(...)");
        this.danmakuSettings = kotlin.collections.CollectionsKt.listOf(settingModel23, settingModel24, settingModel25, settingModel26, settingModel27, settingModel28, settingModel29, settingModel30, new SettingModel(strN34, "关"));
        SettingsAdapter jVar2 = this.settingsAdapter;
        if (jVar2 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
            throw null;
        }
        List list = this.commonSettings;
        if (list == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourceCommon");
            throw null;
        }
        jVar2.submitItems(list);
        SettingsAdapter jVar3 = this.settingsAdapter;
        if (jVar3 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
            throw null;
        }
        jVar3.itemClickListener = this.commonClickListener;
        View viewFindViewById2 = view.findViewById(com.xx.blbl.R.id.container_about);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        this.aboutContainer = (LinearLayoutCompat) viewFindViewById2;
        View viewFindViewById3 = view.findViewById(com.xx.blbl.R.id.button_setting_common);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById3, "findViewById(...)");
        LinearLayoutCompat linearLayoutCompat = (LinearLayoutCompat) viewFindViewById3;
        this.commonTabButton = linearLayoutCompat;
        linearLayoutCompat.setOnClickListener(this);
        LinearLayoutCompat linearLayoutCompat2 = this.commonTabButton;
        if (linearLayoutCompat2 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
            throw null;
        }
        linearLayoutCompat2.setSelected(true);
        View viewFindViewById4 = view.findViewById(com.xx.blbl.R.id.button_setting_play);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById4, "findViewById(...)");
        LinearLayoutCompat linearLayoutCompat3 = (LinearLayoutCompat) viewFindViewById4;
        this.playTabButton = linearLayoutCompat3;
        linearLayoutCompat3.setOnClickListener(this);
        View viewFindViewById5 = view.findViewById(com.xx.blbl.R.id.button_setting_dm);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById5, "findViewById(...)");
        LinearLayoutCompat linearLayoutCompat4 = (LinearLayoutCompat) viewFindViewById5;
        this.danmakuTabButton = linearLayoutCompat4;
        linearLayoutCompat4.setOnClickListener(this);
        View viewFindViewById6 = view.findViewById(com.xx.blbl.R.id.button_setting_about);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById6, "findViewById(...)");
        LinearLayoutCompat linearLayoutCompat5 = (LinearLayoutCompat) viewFindViewById6;
        this.aboutTabButton = linearLayoutCompat5;
        linearLayoutCompat5.setOnClickListener(this);
        View viewFindViewById7 = view.findViewById(com.xx.blbl.R.id.button_setting_device);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(viewFindViewById7, "findViewById(...)");
        LinearLayoutCompat linearLayoutCompat6 = (LinearLayoutCompat) viewFindViewById7;
        this.deviceTabButton = linearLayoutCompat6;
        linearLayoutCompat6.setOnClickListener(this);
        try {
            SettingsWork.load(getIoScope(), this, view);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    @Override // android.view.View.OnClickListener
    public final void onClick(View view) {
        LinearLayoutCompat linearLayoutCompat = this.commonTabButton;
        if (linearLayoutCompat == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
            throw null;
        }
        if (kotlin.jvm.internal.Intrinsics.areEqual(view, linearLayoutCompat)) {
            RecyclerView recyclerView = this.settingsRecyclerView;
            if (recyclerView == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
                throw null;
            }
            recyclerView.setVisibility(0);
            LinearLayoutCompat linearLayoutCompat2 = this.aboutContainer;
            if (linearLayoutCompat2 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewAbout");
                throw null;
            }
            linearLayoutCompat2.setVisibility(8);
            this.currentSection = 0;
            SettingsAdapter jVar = this.settingsAdapter;
            if (jVar == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            List list = this.commonSettings;
            if (list == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourceCommon");
                throw null;
            }
            jVar.submitItems(list);
            SettingsAdapter jVar2 = this.settingsAdapter;
            if (jVar2 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            jVar2.itemClickListener = this.commonClickListener;
            LinearLayoutCompat linearLayoutCompat3 = this.commonTabButton;
            if (linearLayoutCompat3 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
                throw null;
            }
            linearLayoutCompat3.setSelected(true);
            LinearLayoutCompat linearLayoutCompat4 = this.playTabButton;
            if (linearLayoutCompat4 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryPlayer");
                throw null;
            }
            linearLayoutCompat4.setSelected(false);
            LinearLayoutCompat linearLayoutCompat5 = this.danmakuTabButton;
            if (linearLayoutCompat5 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDm");
                throw null;
            }
            linearLayoutCompat5.setSelected(false);
            LinearLayoutCompat linearLayoutCompat6 = this.aboutTabButton;
            if (linearLayoutCompat6 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryAbout");
                throw null;
            }
            linearLayoutCompat6.setSelected(false);
            LinearLayoutCompat linearLayoutCompat7 = this.deviceTabButton;
            if (linearLayoutCompat7 != null) {
                linearLayoutCompat7.setSelected(false);
                return;
            } else {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDeviceInfo");
                throw null;
            }
        }
        LinearLayoutCompat linearLayoutCompat8 = this.playTabButton;
        if (linearLayoutCompat8 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryPlayer");
            throw null;
        }
        if (kotlin.jvm.internal.Intrinsics.areEqual(view, linearLayoutCompat8)) {
            RecyclerView recyclerView2 = this.settingsRecyclerView;
            if (recyclerView2 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
                throw null;
            }
            recyclerView2.setVisibility(0);
            LinearLayoutCompat linearLayoutCompat9 = this.aboutContainer;
            if (linearLayoutCompat9 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewAbout");
                throw null;
            }
            linearLayoutCompat9.setVisibility(8);
            this.currentSection = 1;
            SettingsAdapter jVar3 = this.settingsAdapter;
            if (jVar3 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            List list2 = this.playerSettings;
            if (list2 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourcePlayer");
                throw null;
            }
            jVar3.submitItems(list2);
            SettingsAdapter jVar4 = this.settingsAdapter;
            if (jVar4 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            jVar4.itemClickListener = this.playerClickListener;
            LinearLayoutCompat linearLayoutCompat10 = this.commonTabButton;
            if (linearLayoutCompat10 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
                throw null;
            }
            linearLayoutCompat10.setSelected(false);
            LinearLayoutCompat linearLayoutCompat11 = this.playTabButton;
            if (linearLayoutCompat11 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryPlayer");
                throw null;
            }
            linearLayoutCompat11.setSelected(true);
            LinearLayoutCompat linearLayoutCompat12 = this.danmakuTabButton;
            if (linearLayoutCompat12 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDm");
                throw null;
            }
            linearLayoutCompat12.setSelected(false);
            LinearLayoutCompat linearLayoutCompat13 = this.aboutTabButton;
            if (linearLayoutCompat13 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryAbout");
                throw null;
            }
            linearLayoutCompat13.setSelected(false);
            LinearLayoutCompat linearLayoutCompat14 = this.deviceTabButton;
            if (linearLayoutCompat14 != null) {
                linearLayoutCompat14.setSelected(false);
                return;
            } else {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDeviceInfo");
                throw null;
            }
        }
        LinearLayoutCompat linearLayoutCompat15 = this.danmakuTabButton;
        if (linearLayoutCompat15 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDm");
            throw null;
        }
        if (kotlin.jvm.internal.Intrinsics.areEqual(view, linearLayoutCompat15)) {
            RecyclerView recyclerView3 = this.settingsRecyclerView;
            if (recyclerView3 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
                throw null;
            }
            recyclerView3.setVisibility(0);
            LinearLayoutCompat linearLayoutCompat16 = this.aboutContainer;
            if (linearLayoutCompat16 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewAbout");
                throw null;
            }
            linearLayoutCompat16.setVisibility(8);
            this.currentSection = 2;
            SettingsAdapter jVar5 = this.settingsAdapter;
            if (jVar5 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            List list3 = this.danmakuSettings;
            if (list3 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("dataSourceDm");
                throw null;
            }
            jVar5.submitItems(list3);
            SettingsAdapter jVar6 = this.settingsAdapter;
            if (jVar6 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            jVar6.itemClickListener = this.danmakuClickListener;
            LinearLayoutCompat linearLayoutCompat17 = this.commonTabButton;
            if (linearLayoutCompat17 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
                throw null;
            }
            linearLayoutCompat17.setSelected(false);
            LinearLayoutCompat linearLayoutCompat18 = this.playTabButton;
            if (linearLayoutCompat18 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryPlayer");
                throw null;
            }
            linearLayoutCompat18.setSelected(false);
            LinearLayoutCompat linearLayoutCompat19 = this.danmakuTabButton;
            if (linearLayoutCompat19 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDm");
                throw null;
            }
            linearLayoutCompat19.setSelected(true);
            LinearLayoutCompat linearLayoutCompat20 = this.aboutTabButton;
            if (linearLayoutCompat20 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryAbout");
                throw null;
            }
            linearLayoutCompat20.setSelected(false);
            LinearLayoutCompat linearLayoutCompat21 = this.deviceTabButton;
            if (linearLayoutCompat21 != null) {
                linearLayoutCompat21.setSelected(false);
                return;
            } else {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDeviceInfo");
                throw null;
            }
        }
        LinearLayoutCompat linearLayoutCompat22 = this.aboutTabButton;
        if (linearLayoutCompat22 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryAbout");
            throw null;
        }
        if (kotlin.jvm.internal.Intrinsics.areEqual(view, linearLayoutCompat22)) {
            RecyclerView recyclerView4 = this.settingsRecyclerView;
            if (recyclerView4 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
                throw null;
            }
            recyclerView4.setVisibility(8);
            LinearLayoutCompat linearLayoutCompat23 = this.aboutContainer;
            if (linearLayoutCompat23 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewAbout");
                throw null;
            }
            linearLayoutCompat23.setVisibility(0);
            LinearLayoutCompat linearLayoutCompat24 = this.commonTabButton;
            if (linearLayoutCompat24 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
                throw null;
            }
            linearLayoutCompat24.setSelected(false);
            LinearLayoutCompat linearLayoutCompat25 = this.playTabButton;
            if (linearLayoutCompat25 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryPlayer");
                throw null;
            }
            linearLayoutCompat25.setSelected(false);
            LinearLayoutCompat linearLayoutCompat26 = this.danmakuTabButton;
            if (linearLayoutCompat26 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDm");
                throw null;
            }
            linearLayoutCompat26.setSelected(false);
            LinearLayoutCompat linearLayoutCompat27 = this.aboutTabButton;
            if (linearLayoutCompat27 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryAbout");
                throw null;
            }
            linearLayoutCompat27.setSelected(true);
            LinearLayoutCompat linearLayoutCompat28 = this.deviceTabButton;
            if (linearLayoutCompat28 != null) {
                linearLayoutCompat28.setSelected(false);
                return;
            } else {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDeviceInfo");
                throw null;
            }
        }
        LinearLayoutCompat linearLayoutCompat29 = this.deviceTabButton;
        if (linearLayoutCompat29 == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDeviceInfo");
            throw null;
        }
        if (kotlin.jvm.internal.Intrinsics.areEqual(view, linearLayoutCompat29)) {
            RecyclerView recyclerView5 = this.settingsRecyclerView;
            if (recyclerView5 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerViewSettings");
                throw null;
            }
            recyclerView5.setVisibility(0);
            LinearLayoutCompat linearLayoutCompat30 = this.aboutContainer;
            if (linearLayoutCompat30 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewAbout");
                throw null;
            }
            linearLayoutCompat30.setVisibility(8);
            SettingsAdapter jVar7 = this.settingsAdapter;
            if (jVar7 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            jVar7.submitItems(this.deviceSettings);
            SettingsAdapter jVar8 = this.settingsAdapter;
            if (jVar8 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            jVar8.itemClickListener = this.zoneCallback;
            LinearLayoutCompat linearLayoutCompat31 = this.commonTabButton;
            if (linearLayoutCompat31 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryCommon");
                throw null;
            }
            linearLayoutCompat31.setSelected(false);
            LinearLayoutCompat linearLayoutCompat32 = this.playTabButton;
            if (linearLayoutCompat32 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryPlayer");
                throw null;
            }
            linearLayoutCompat32.setSelected(false);
            LinearLayoutCompat linearLayoutCompat33 = this.danmakuTabButton;
            if (linearLayoutCompat33 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDm");
                throw null;
            }
            linearLayoutCompat33.setSelected(false);
            LinearLayoutCompat linearLayoutCompat34 = this.aboutTabButton;
            if (linearLayoutCompat34 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryAbout");
                throw null;
            }
            linearLayoutCompat34.setSelected(false);
            LinearLayoutCompat linearLayoutCompat35 = this.deviceTabButton;
            if (linearLayoutCompat35 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("buttonCategoryDeviceInfo");
                throw null;
            }
            linearLayoutCompat35.setSelected(true);
            ((NetworkManager) this.networkManager.getValue()).getZoneInfo(new SettingsItemClickHandler(this, 0));
        }
    }
}
