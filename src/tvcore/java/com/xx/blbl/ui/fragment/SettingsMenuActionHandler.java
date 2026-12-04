package com.xx.blbl.ui.fragment;

import android.view.View;
import com.xx.blbl.model.StartPageEnum;
import com.xx.blbl.model.dm.DmScreenArea;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.MainActivity;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineStart;

/* JADX INFO: loaded from: classes.dex */
public final class SettingsMenuActionHandler implements com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int sectionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ SettingsFragment fragment;

    public /* synthetic */ SettingsMenuActionHandler(SettingsFragment kVar, int i4) {
        this.sectionType = i4;
        this.fragment = kVar;
    }

    @Override // a5.c
    public final void onClick(View view, int i4) {
        switch (this.sectionType) {
            case 0:
                if (view != null) {
                    SettingsFragment kVar = this.fragment;
                    switch (i4) {
                        case 0:
                            MainActivity mainActivity = kVar.hostActivity;
                            if (mainActivity != null) {
                                SettingsWork.clear(kVar.getIoScope(), kVar, mainActivity);
                            }
                            break;
                        case 1:
                            String[] stringArray = view.getContext().getResources().getStringArray(com.xx.blbl.R.array.cache_limits);
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(stringArray, "getStringArray(...)");
                            androidx.appcompat.app.AlertDialog.Builder kVar2 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar2.setTitle(com.xx.blbl.R.string.cache_limit);
                            kVar2.setItems(stringArray, new SettingsOptionPickHandler(kVar, stringArray, 0));
                            Presentation.show(kVar2.create());
                            break;
                        case 2:
                            MainActivity updateHost = kVar.hostActivity;
                            if (updateHost != null) {
                                updateHost.checkForAppUpdate(view);
                            }
                            break;
                        case 3:
                            String[] strArr = {StartPageEnum.Recommend.getShowName(), StartPageEnum.Hot.getShowName(), StartPageEnum.Category.getShowName(), StartPageEnum.Dynamic.getShowName(), StartPageEnum.History.getShowName(), StartPageEnum.Collection.getShowName(), StartPageEnum.FollowingAnimation.getShowName(), StartPageEnum.FollowingSeries.getShowName(), StartPageEnum.LaterWatch.getShowName()};
                            androidx.appcompat.app.AlertDialog.Builder kVar3 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar3.setTitle(com.xx.blbl.R.string.default_start_page);
                            kVar3.setItems(strArr, new SettingsOptionPickHandler(kVar, strArr, 1));
                            Presentation.show(kVar3.create());
                            break;
                        case 4:
                            String[] stringArray2 = view.getContext().getResources().getStringArray(com.xx.blbl.R.array.image_qualities);
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(stringArray2, "getStringArray(...)");
                            androidx.appcompat.app.AlertDialog.Builder kVar4 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar4.setTitle(com.xx.blbl.R.string.image_quality);
                            kVar4.setItems(stringArray2, new SettingsOptionPickHandler(kVar, stringArray2, 2));
                            Presentation.show(kVar4.create());
                            break;
                        case 5:
                            String[] stringArray3 = view.getContext().getResources().getStringArray(com.xx.blbl.R.array.themes);
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(stringArray3, "getStringArray(...)");
                            androidx.appcompat.app.AlertDialog.Builder kVar5 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar5.setTitle(com.xx.blbl.R.string.theme);
                            kVar5.setItems(stringArray3, new SettingsOptionPickHandler(kVar, stringArray3, 3));
                            Presentation.show(kVar5.create());
                            break;
                        case 6:
                            String[] strArr2 = {"开", "关"};
                            androidx.appcompat.app.AlertDialog.Builder kVar6 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar6.setTitle(com.xx.blbl.R.string.fullscreen_app_tip);
                            kVar6.setItems(strArr2, new SettingsOptionPickHandler(kVar, strArr2, 4));
                            Presentation.show(kVar6.create());
                            break;
                    }
                }
                break;
            default:
                if (view != null) {
                    SettingsFragment kVar7 = this.fragment;
                    switch (i4) {
                        case 0:
                            String[] strArr3 = {"开", "关"};
                            androidx.appcompat.app.AlertDialog.Builder kVar8 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar8.setTitle(com.xx.blbl.R.string.dm_switch);
                            kVar8.setItems(strArr3, new SettingsOptionPickHandler(kVar7, strArr3, 5));
                            Presentation.show(kVar8.create());
                            break;
                        case 1:
                            String[] strArr4 = {"0.1", "0.2", "0.3", "0.4", "0.5", "0.6", "0.7", "0.8", "0.9", "1.0"};
                            androidx.appcompat.app.AlertDialog.Builder kVar9 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar9.setTitle(com.xx.blbl.R.string.dm_alpha);
                            kVar9.setItems(strArr4, new SettingsOptionPickHandler(strArr4, kVar7, 6));
                            Presentation.show(kVar9.create());
                            break;
                        case 2:
                            String[] strArr5 = {"30", "31", "32", "33", "34", "35", "36", "37", "38", "39", "40", "41", "42", "43", "44", "45", "46", "47", "48", "49", "50", "51", "52", "53", "54", "55"};
                            androidx.appcompat.app.AlertDialog.Builder kVar10 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar10.setTitle(com.xx.blbl.R.string.dm_text_size);
                            kVar10.setItems(strArr5, new SettingsOptionPickHandler(strArr5, kVar7, 7));
                            Presentation.show(kVar10.create());
                            break;
                        case 3:
                            String[] strArr6 = {DmScreenArea.OneEighth.getShowName(), DmScreenArea.OneSixth.getShowName(), DmScreenArea.Quarter.getShowName(), DmScreenArea.Half.getShowName(), DmScreenArea.ThreeQuarter.getShowName(), DmScreenArea.Full.getShowName()};
                            androidx.appcompat.app.AlertDialog.Builder kVar11 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar11.setTitle(com.xx.blbl.R.string.dm_screen_area);
                            kVar11.setItems(strArr6, new SettingsOptionPickHandler(kVar7, strArr6, 8));
                            Presentation.show(kVar11.create());
                            break;
                        case 4:
                            String[] strArr7 = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};
                            androidx.appcompat.app.AlertDialog.Builder kVar12 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar12.setTitle(com.xx.blbl.R.string.dm_speed);
                            kVar12.setItems(strArr7, new SettingsOptionPickHandler(strArr7, kVar7, 9));
                            Presentation.show(kVar12.create());
                            break;
                        case 5:
                            String[] strArr8 = {"开", "关"};
                            androidx.appcompat.app.AlertDialog.Builder kVar13 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar13.setTitle(com.xx.blbl.R.string.dm_allow_top);
                            kVar13.setItems(strArr8, new SettingsOptionPickHandler(kVar7, strArr8, 10));
                            Presentation.show(kVar13.create());
                            break;
                        case 6:
                            String[] strArr9 = {"开", "关"};
                            androidx.appcompat.app.AlertDialog.Builder kVar14 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar14.setTitle(com.xx.blbl.R.string.dm_allow_bottom);
                            kVar14.setItems(strArr9, new SettingsOptionPickHandler(kVar7, strArr9, 11));
                            Presentation.show(kVar14.create());
                            break;
                        case 7:
                            String[] strArr10 = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "关"};
                            androidx.appcompat.app.AlertDialog.Builder kVar15 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar15.setTitle(com.xx.blbl.R.string.dm_filter_weight_tip);
                            kVar15.setItems(strArr10, new SettingsOptionPickHandler(strArr10, kVar7, 12));
                            Presentation.show(kVar15.create());
                            break;
                        case 8:
                            String[] strArr11 = {"开", "关"};
                            androidx.appcompat.app.AlertDialog.Builder kVar16 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                            kVar16.setTitle(com.xx.blbl.R.string.allow_vip_colorful_dm);
                            kVar16.setItems(strArr11, new SettingsOptionPickHandler(kVar7, strArr11, 13));
                            Presentation.show(kVar16.create());
                            break;
                    }
                }
                break;
        }
    }
}
