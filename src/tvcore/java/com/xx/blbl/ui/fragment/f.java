package com.xx.blbl.ui.fragment;

import android.app.Activity;
import android.content.DialogInterface;
import com.xx.blbl.AppController;
import com.xx.blbl.model.dm.DmScreenArea;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.ui.MainActivity;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class f implements DialogInterface.OnClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ k b;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ String[] c;

    public /* synthetic */ f(k kVar, String[] strArr, int i4) {
        this.a = i4;
        this.b = kVar;
        this.c = strArr;
    }

    public /* synthetic */ f(String[] strArr, k kVar, int i4) {
        this.a = i4;
        this.c = strArr;
        this.b = kVar;
    }

    @Override // android.content.DialogInterface.OnClickListener
    public final void onClick(DialogInterface dialogInterface, int i4) {
        int i7;
        int code;
        switch (this.a) {
            case 0:
                k kVar = this.b;
                String[] strArr = this.c;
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
                k.j0(kVar, 0, 1, str);
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("cacheLimit", i7).apply();
                dialogInterface.dismiss();
                break;
            case 1:
                k kVar2 = this.b;
                String[] strArr2 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("defaultStartPage", i4).apply();
                k.j0(kVar2, 0, 3, strArr2[i4]);
                dialogInterface.dismiss();
                break;
            case 2:
                k kVar3 = this.b;
                String[] strArr3 = this.c;
                kVar3.G0.imageQualityLevel = i4;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("imageQualityLevel", i4).apply();
                String str2 = strArr3[i4];
                Intrinsics.checkNotNullExpressionValue(str2, "get(...)");
                k.j0(kVar3, 0, 4, str2);
                dialogInterface.dismiss();
                break;
            case 3:
                k kVar4 = this.b;
                String[] strArr4 = this.c;
                if (kVar4.getContext() instanceof MainActivity) {
                    MainActivity activity = (MainActivity) kVar4.getContext();
                    activity.onBackPressed();
                    activity.switchTab(0);
                    activity.selectTheme(i4);
                }
                String str3 = strArr4[i4];
                Intrinsics.checkNotNullExpressionValue(str3, "get(...)");
                k.j0(kVar4, 0, 5, str3);
                dialogInterface.dismiss();
                break;
            case 4:
                k kVar5 = this.b;
                String[] strArr5 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("fullscreenEnable", i4 == 0).apply();
                k.j0(kVar5, 0, 6, strArr5[i4]);
                dialogInterface.dismiss();
                break;
            case 5:
                k kVar6 = this.b;
                String[] strArr6 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmSwitch", i4 == 0 ? 1 : 0).apply();
                k.j0(kVar6, 2, 0, strArr6[i4]);
                dialogInterface.dismiss();
                break;
            case 6:
                String[] strArr7 = this.c;
                k kVar7 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putFloat("dmAlpha", Float.parseFloat(strArr7[i4])).apply();
                k.j0(kVar7, 2, 1, strArr7[i4]);
                dialogInterface.dismiss();
                break;
            case 7:
                String[] strArr8 = this.c;
                k kVar8 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmTextSize", Integer.parseInt(strArr8[i4])).apply();
                k.j0(kVar8, 2, 2, strArr8[i4]);
                dialogInterface.dismiss();
                break;
            case 8:
                k kVar9 = this.b;
                String[] strArr9 = this.c;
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
                k.j0(kVar9, 2, 3, strArr9[i4]);
                dialogInterface.dismiss();
                break;
            case 9:
                String[] strArr10 = this.c;
                k kVar10 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmSpeed", Integer.parseInt(strArr10[i4])).apply();
                k.j0(kVar10, 2, 4, strArr10[i4]);
                dialogInterface.dismiss();
                break;
            case 10:
                k kVar11 = this.b;
                String[] strArr11 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("dmAllowTop", i4 == 0).apply();
                k.j0(kVar11, 2, 5, strArr11[i4]);
                dialogInterface.dismiss();
                break;
            case 11:
                k kVar12 = this.b;
                String[] strArr12 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("dmAllowBottom", i4 == 0).apply();
                k.j0(kVar12, 2, 6, strArr12[i4]);
                dialogInterface.dismiss();
                break;
            case 12:
                String[] strArr13 = this.c;
                k kVar13 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("dmFilterWeight", i4 < 10 ? Integer.parseInt(strArr13[i4]) : 12).apply();
                k.j0(kVar13, 2, 7, strArr13[i4]);
                dialogInterface.dismiss();
                break;
            case 13:
                k kVar14 = this.b;
                String[] strArr14 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("allowVipColorfulDm", i4 == 0).apply();
                k.j0(kVar14, 2, 8, strArr14[i4]);
                dialogInterface.dismiss();
                break;
            case 14:
                k kVar15 = this.b;
                String[] strArr15 = this.c;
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
                if (code > 64 && !kVar15.G0.isVip && host != null && !host.isFinishing()) {
                    com.xx.blbl.ui.view.InAppToast.show(kVar15.requireContext(), kVar15.getString(com.xx.blbl.R.string.change_resolution_need_vip), 0);
                }
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("defaultResolution", code).apply();
                k.j0(kVar15, 1, 0, strArr15[i4]);
                dialogInterface.dismiss();
                break;
            case 15:
                k kVar16 = this.b;
                String[] strArr16 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showFfRe", i4 == 0).apply();
                k.j0(kVar16, 1, 5, strArr16[i4]);
                dialogInterface.dismiss();
                break;
            case 16:
                k kVar17 = this.b;
                String[] strArr17 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("videoCodec", i4).apply();
                k.j0(kVar17, 1, 6, strArr17[i4]);
                dialogInterface.dismiss();
                break;
            case 17:
                k kVar18 = this.b;
                String[] strArr18 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("showSubtitle", i4 == 0 ? 1 : 0).apply();
                k.j0(kVar18, 1, 7, strArr18[i4]);
                dialogInterface.dismiss();
                break;
            case 18:
                String[] strArr19 = this.c;
                k kVar19 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("subtitleTextSize", Integer.parseInt(strArr19[i4])).apply();
                k.j0(kVar19, 1, 8, strArr19[i4]);
                dialogInterface.dismiss();
                break;
            case 19:
                k kVar20 = this.b;
                String[] strArr20 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showDebug", i4 == 0).apply();
                k.j0(kVar20, 1, 9, strArr20[i4]);
                dialogInterface.dismiss();
                break;
            case 20:
                k kVar21 = this.b;
                String[] strArr21 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showVideoDetail", i4 == 0).apply();
                kVar21.G0.showVideoDetail = i4 == 0;
                k.j0(kVar21, 1, 10, strArr21[i4]);
                dialogInterface.dismiss();
                break;
            case 21:
                String[] strArr22 = this.c;
                k kVar22 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putFloat("defaultPlaySpeed", Float.parseFloat(strArr22[i4])).apply();
                k.j0(kVar22, 1, 2, strArr22[i4]);
                dialogInterface.dismiss();
                break;
            case 22:
                k kVar23 = this.b;
                String[] strArr23 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showBottomProgressBar", i4 == 0).apply();
                k.j0(kVar23, 1, 11, strArr23[i4]);
                dialogInterface.dismiss();
                break;
            case 23:
                k kVar24 = this.b;
                String[] strArr24 = this.c;
                boolean z7 = i4 == 0;
                kVar24.G0.simpleKeyPress = z7;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("simpleKeyPress", z7).apply();
                k.j0(kVar24, 1, 12, strArr24[i4]);
                dialogInterface.dismiss();
                break;
            case 24:
                k kVar25 = this.b;
                String[] strArr25 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("exitPlayerAfterPlay", i4 == 0).apply();
                k.j0(kVar25, 1, 4, strArr25[i4]);
                dialogInterface.dismiss();
                break;
            case 25:
                k kVar26 = this.b;
                String[] strArr26 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("giveCoinNumber", i4 + 1).apply();
                k.j0(kVar26, 1, 13, strArr26[i4]);
                dialogInterface.dismiss();
                break;
            case 26:
                k kVar27 = this.b;
                String[] strArr27 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showNextPrevious", i4 == 0).apply();
                k.j0(kVar27, 1, 14, strArr27[i4]);
                dialogInterface.dismiss();
                break;
            case 27:
                k kVar28 = this.b;
                String[] strArr28 = this.c;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putBoolean("showDmSwitch", i4 == 0).apply();
                k.j0(kVar28, 1, 15, strArr28[i4]);
                dialogInterface.dismiss();
                break;
            default:
                String[] strArr29 = this.c;
                k kVar29 = this.b;
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("ffSeekSecond", Integer.parseInt(strArr29[i4])).apply();
                k.j0(kVar29, 1, 16, strArr29[i4] + 's');
                dialogInterface.dismiss();
                break;
        }
    }
}
