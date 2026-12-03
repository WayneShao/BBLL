package com.xx.blbl.ui.fragment;

import android.app.Activity;
import android.content.DialogInterface;
import com.xx.blbl.AppController;
import com.xx.blbl.model.dm.DmScreenArea;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.ui.MainActivity;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class SettingsOptionPickHandler implements DialogInterface.OnClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int optionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ SettingsFragment fragment;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ String[] labels;

    public /* synthetic */ SettingsOptionPickHandler(SettingsFragment kVar, String[] strArr, int i4) {
        this.optionType = i4;
        this.fragment = kVar;
        this.labels = strArr;
    }

    public /* synthetic */ SettingsOptionPickHandler(String[] strArr, SettingsFragment kVar, int i4) {
        this.optionType = i4;
        this.labels = strArr;
        this.fragment = kVar;
    }

    @Override // android.content.DialogInterface.OnClickListener
    public final void onClick(DialogInterface dialogInterface, int i4) {
        int i7;
        int code;
        switch (this.optionType) {
            case 0:
                SettingsFragment kVar = this.fragment;
                String[] strArr = this.labels;
                if (i4 == 1) {
                    i7 = 10;
                } else if (i4 == 2) {
                    i7 = 30;
                } else if (i4 != 3) {
                    i7 = i4 != 4 ? 0 : 100;
                } else {
                    i7 = 50;
                }
                String str = strArr[i4];
                Intrinsics.checkNotNullExpressionValue(str, "get(...)");
                SettingsFragment.updateSettingValue(kVar, 0, 1, str);
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("cacheLimit", i7).apply();
                dialogInterface.dismiss();
                break;
            case 1:
                SettingsFragment kVar2 = this.fragment;
                String[] strArr2 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("defaultStartPage", i4).apply();
                SettingsFragment.updateSettingValue(kVar2, 0, 3, strArr2[i4]);
                dialogInterface.dismiss();
                break;
            case 2:
                SettingsFragment kVar3 = this.fragment;
                String[] strArr3 = this.labels;
                kVar3.session.imageQualityLevel = i4;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("imageQualityLevel", i4).apply();
                String str2 = strArr3[i4];
                Intrinsics.checkNotNullExpressionValue(str2, "get(...)");
                SettingsFragment.updateSettingValue(kVar3, 0, 4, str2);
                dialogInterface.dismiss();
                break;
            case 3:
                SettingsFragment kVar4 = this.fragment;
                String[] strArr4 = this.labels;
                if (kVar4.getContext() instanceof MainActivity) {
                    MainActivity activity = (MainActivity) kVar4.getContext();
                    activity.onBackPressed();
                    activity.switchTab(0);
                    activity.selectTheme(i4);
                }
                String str3 = strArr4[i4];
                Intrinsics.checkNotNullExpressionValue(str3, "get(...)");
                SettingsFragment.updateSettingValue(kVar4, 0, 5, str3);
                dialogInterface.dismiss();
                break;
            case 4:
                SettingsFragment kVar5 = this.fragment;
                String[] strArr5 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("fullscreenEnable", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar5, 0, 6, strArr5[i4]);
                dialogInterface.dismiss();
                break;
            case 5:
                SettingsFragment kVar6 = this.fragment;
                String[] strArr6 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmSwitch", i4 == 0 ? 1 : 0).apply();
                SettingsFragment.updateSettingValue(kVar6, 2, 0, strArr6[i4]);
                dialogInterface.dismiss();
                break;
            case 6:
                String[] strArr7 = this.labels;
                SettingsFragment kVar7 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putFloat("dmAlpha", Float.parseFloat(strArr7[i4])).apply();
                SettingsFragment.updateSettingValue(kVar7, 2, 1, strArr7[i4]);
                dialogInterface.dismiss();
                break;
            case 7:
                String[] strArr8 = this.labels;
                SettingsFragment kVar8 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmTextSize", Integer.parseInt(strArr8[i4])).apply();
                SettingsFragment.updateSettingValue(kVar8, 2, 2, strArr8[i4]);
                dialogInterface.dismiss();
                break;
            case 8:
                SettingsFragment kVar9 = this.fragment;
                String[] strArr9 = this.labels;
                DmScreenArea dmScreenArea = DmScreenArea.Half;
                int area = dmScreenArea.getArea();
                if (i4 == 0) {
                    area = DmScreenArea.OneEighth.getArea();
                } else if (i4 == 1) {
                    area = DmScreenArea.OneSixth.getArea();
                } else if (i4 == 2) {
                    area = DmScreenArea.Quarter.getArea();
                } else if (i4 == 3) {
                    area = dmScreenArea.getArea();
                } else if (i4 == 4) {
                    area = DmScreenArea.ThreeQuarter.getArea();
                } else if (i4 == 5) {
                    area = DmScreenArea.Full.getArea();
                }
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmScreenArea", area).apply();
                SettingsFragment.updateSettingValue(kVar9, 2, 3, strArr9[i4]);
                dialogInterface.dismiss();
                break;
            case 9:
                String[] strArr10 = this.labels;
                SettingsFragment kVar10 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmSpeed", Integer.parseInt(strArr10[i4])).apply();
                SettingsFragment.updateSettingValue(kVar10, 2, 4, strArr10[i4]);
                dialogInterface.dismiss();
                break;
            case 10:
                SettingsFragment kVar11 = this.fragment;
                String[] strArr11 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("dmAllowTop", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar11, 2, 5, strArr11[i4]);
                dialogInterface.dismiss();
                break;
            case 11:
                SettingsFragment kVar12 = this.fragment;
                String[] strArr12 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("dmAllowBottom", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar12, 2, 6, strArr12[i4]);
                dialogInterface.dismiss();
                break;
            case 12:
                String[] strArr13 = this.labels;
                SettingsFragment kVar13 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmFilterWeight", i4 < 10 ? Integer.parseInt(strArr13[i4]) : 12).apply();
                SettingsFragment.updateSettingValue(kVar13, 2, 7, strArr13[i4]);
                dialogInterface.dismiss();
                break;
            case 13:
                SettingsFragment kVar14 = this.fragment;
                String[] strArr14 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("allowVipColorfulDm", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar14, 2, 8, strArr14[i4]);
                dialogInterface.dismiss();
                break;
            case 14:
                SettingsFragment kVar15 = this.fragment;
                String[] strArr15 = this.labels;
                switch (i4) {
                    case 0:
                        code = VideoQuality.Q720P.getCode();
                        break;
                    case 1:
                        code = VideoQuality.Q1080P.getCode();
                        break;
                    case 2:
                        code = VideoQuality.Q1080PLUS.getCode();
                        break;
                    case 3:
                        code = VideoQuality.Q1080P60.getCode();
                        break;
                    case 4:
                        code = VideoQuality.Q4K.getCode();
                        break;
                    case 5:
                        code = VideoQuality.HDR.getCode();
                        break;
                    case 6:
                        code = VideoQuality.Dolby.getCode();
                        break;
                    case 7:
                        code = VideoQuality.Q8K.getCode();
                        break;
                    default:
                        code = VideoQuality.Q1080P.getCode();
                        break;
                }
                Activity host = kVar15.getActivity();
                if (code > 64 && !kVar15.session.isVip && host != null && !host.isFinishing()) {
                    com.xx.blbl.ui.view.InAppToast.show(kVar15.requireContext(), kVar15.getString(com.xx.blbl.R.string.change_resolution_need_vip), 0);
                }
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("defaultResolution", code).apply();
                SettingsFragment.updateSettingValue(kVar15, 1, 0, strArr15[i4]);
                dialogInterface.dismiss();
                break;
            case 15:
                SettingsFragment kVar16 = this.fragment;
                String[] strArr16 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showFfRe", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar16, 1, 5, strArr16[i4]);
                dialogInterface.dismiss();
                break;
            case 16:
                SettingsFragment kVar17 = this.fragment;
                String[] strArr17 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("videoCodec", i4).apply();
                SettingsFragment.updateSettingValue(kVar17, 1, 6, strArr17[i4]);
                dialogInterface.dismiss();
                break;
            case 17:
                SettingsFragment kVar18 = this.fragment;
                String[] strArr18 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("showSubtitle", i4 == 0 ? 1 : 0).apply();
                SettingsFragment.updateSettingValue(kVar18, 1, 7, strArr18[i4]);
                dialogInterface.dismiss();
                break;
            case 18:
                String[] strArr19 = this.labels;
                SettingsFragment kVar19 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("subtitleTextSize", Integer.parseInt(strArr19[i4])).apply();
                SettingsFragment.updateSettingValue(kVar19, 1, 8, strArr19[i4]);
                dialogInterface.dismiss();
                break;
            case 19:
                SettingsFragment kVar20 = this.fragment;
                String[] strArr20 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showDebug", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar20, 1, 9, strArr20[i4]);
                dialogInterface.dismiss();
                break;
            case 20:
                SettingsFragment kVar21 = this.fragment;
                String[] strArr21 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showVideoDetail", i4 == 0).apply();
                kVar21.session.showVideoDetail = i4 == 0;
                SettingsFragment.updateSettingValue(kVar21, 1, 10, strArr21[i4]);
                dialogInterface.dismiss();
                break;
            case 21:
                String[] strArr22 = this.labels;
                SettingsFragment kVar22 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putFloat("defaultPlaySpeed", Float.parseFloat(strArr22[i4])).apply();
                SettingsFragment.updateSettingValue(kVar22, 1, 2, strArr22[i4]);
                dialogInterface.dismiss();
                break;
            case 22:
                SettingsFragment kVar23 = this.fragment;
                String[] strArr23 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showBottomProgressBar", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar23, 1, 11, strArr23[i4]);
                dialogInterface.dismiss();
                break;
            case 23:
                SettingsFragment kVar24 = this.fragment;
                String[] strArr24 = this.labels;
                boolean z7 = i4 == 0;
                kVar24.session.simpleKeyPress = z7;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("simpleKeyPress", z7).apply();
                SettingsFragment.updateSettingValue(kVar24, 1, 12, strArr24[i4]);
                dialogInterface.dismiss();
                break;
            case 24:
                SettingsFragment kVar25 = this.fragment;
                String[] strArr25 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("exitPlayerAfterPlay", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar25, 1, 4, strArr25[i4]);
                dialogInterface.dismiss();
                break;
            case 25:
                SettingsFragment kVar26 = this.fragment;
                String[] strArr26 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("giveCoinNumber", i4 + 1).apply();
                SettingsFragment.updateSettingValue(kVar26, 1, 13, strArr26[i4]);
                dialogInterface.dismiss();
                break;
            case 26:
                SettingsFragment kVar27 = this.fragment;
                String[] strArr27 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showNextPrevious", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar27, 1, 14, strArr27[i4]);
                dialogInterface.dismiss();
                break;
            case 27:
                SettingsFragment kVar28 = this.fragment;
                String[] strArr28 = this.labels;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showDmSwitch", i4 == 0).apply();
                SettingsFragment.updateSettingValue(kVar28, 1, 15, strArr28[i4]);
                dialogInterface.dismiss();
                break;
            default:
                String[] strArr29 = this.labels;
                SettingsFragment kVar29 = this.fragment;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("ffSeekSecond", Integer.parseInt(strArr29[i4])).apply();
                SettingsFragment.updateSettingValue(kVar29, 1, 16, strArr29[i4] + 's');
                dialogInterface.dismiss();
                break;
        }
    }
}
