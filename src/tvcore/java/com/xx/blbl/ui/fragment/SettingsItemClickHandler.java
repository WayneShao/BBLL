package com.xx.blbl.ui.fragment;

import android.content.DialogInterface;
import android.view.View;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.xx.blbl.AppController;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.SettingModel;
import com.xx.blbl.model.common.ZoneModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.settings.SettingsAdapter;
import kotlin.Lazy;

/* JADX INFO: loaded from: classes.dex */
public final class SettingsItemClickHandler implements NetResultCallback, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int actionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ SettingsFragment fragment;

    public /* synthetic */ SettingsItemClickHandler(SettingsFragment kVar, int i4) {
        this.actionType = i4;
        this.fragment = kVar;
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        switch (this.actionType) {
            case 1:
                if (view == null) {
                    return;
                }
                if (i4 == 5) {
                    SettingsFragment kVar = this.fragment;
                    Lazy<NetworkManager> r7 = kVar.networkManager;
                    ((NetworkManager) r7.getValue()).refreshUA();
                    ((SettingModel) kVar.deviceSettings.get(5)).setInfo(((NetworkManager) r7.getValue()).getCurrentUA());
                    SettingsAdapter jVar = kVar.settingsAdapter;
                    if (jVar != null) {
                        jVar.notifyItemChanged(5);
                        return;
                    } else {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                }
                return;
            default:
                if (view == null) {
                    return;
                }
                final SettingsFragment kVar2 = this.fragment;
                switch (i4) {
                    case 0:
                        String[] strArr = {VideoQuality.Q720P.getShowName(), VideoQuality.Q1080P.getShowName(), VideoQuality.Q1080PLUS.getShowName(), VideoQuality.Q1080P60.getShowName(), VideoQuality.Q4K.getShowName(), VideoQuality.HDR.getShowName(), VideoQuality.Dolby.getShowName(), VideoQuality.Q8K.getShowName()};
                        androidx.appcompat.app.AlertDialog.Builder kVar3 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar3.setTitle(com.xx.blbl.R.string.default_video_quality);
                        kVar3.setItems(strArr, new SettingsOptionPickHandler(kVar2, strArr, 14));
                        Presentation.show(kVar3.create());
                        return;
                    case 1:
                        final String[] strArr2 = {AudioQuality.Q192K.getShowName(), AudioQuality.Q132K.getShowName(), AudioQuality.Q64K.getShowName(), AudioQuality.DolbyAtoms.getShowName(), AudioQuality.Lossless.getShowName()};
                        androidx.appcompat.app.AlertDialog.Builder kVar4 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar4.setTitle(com.xx.blbl.R.string.default_audio_track);
                        final int i7 = 1;
                        kVar4.setItems(strArr2, new DialogInterface.OnClickListener() { // from class: com.xx.blbl.ui.fragment.j
                            @Override // android.content.DialogInterface.OnClickListener
                            public final void onClick(DialogInterface dialogInterface, int i8) {
                                switch (i7) {
                                    case 0:
                                        SettingsFragment kVar5 = kVar2;
                                        String[] strArr3 = strArr2;
                                        kVar5.session.continuationPlayType = i8;
                                        AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("continuationPlayType", i8).apply();
                                        SettingsFragment.updateSettingValue(kVar5, 1, 3, strArr3[i8]);
                                        dialogInterface.dismiss();
                                        break;
                                    default:
                                        SettingsFragment kVar6 = kVar2;
                                        String[] strArr4 = strArr2;
                                        AudioQuality audioQuality = AudioQuality.Q192K;
                                        int code = audioQuality.getCode();
                                        if (i8 == 0) {
                                            code = audioQuality.getCode();
                                        } else if (i8 == 1) {
                                            code = AudioQuality.Q132K.getCode();
                                        } else if (i8 == 2) {
                                            code = AudioQuality.Q64K.getCode();
                                        } else if (i8 == 3) {
                                            code = AudioQuality.DolbyAtoms.getCode();
                                        } else if (i8 == 4) {
                                            code = AudioQuality.Lossless.getCode();
                                        }
                                        AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("defaultAudioTrack", code).apply();
                                        SettingsFragment.updateSettingValue(kVar6, 1, 1, strArr4[i8]);
                                        dialogInterface.dismiss();
                                        break;
                                }
                            }
                        });
                        Presentation.show(kVar4.create());
                        return;
                    case 2:
                        String[] strArr3 = {"0.25", "0.5", "0.75", "1.0", "1.25", "1.5", "2.0"};
                        androidx.appcompat.app.AlertDialog.Builder kVar5 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar5.setTitle(com.xx.blbl.R.string.default_play_speed);
                        kVar5.setItems(strArr3, new SettingsOptionPickHandler(strArr3, kVar2, 21));
                        Presentation.show(kVar5.create());
                        return;
                    case 3:
                        final String[] strArr4 = {ContinuationPlayEnum.Disable.getShowName(), ContinuationPlayEnum.Recommend.getShowName(), ContinuationPlayEnum.CurrentList.getShowName(), ContinuationPlayEnum.PlayEpisode.getShowName(), ContinuationPlayEnum.SingleLoop.getShowName(), ContinuationPlayEnum.ListLoop.getShowName()};
                        androidx.appcompat.app.AlertDialog.Builder kVar6 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar6.setTitle(com.xx.blbl.R.string.after_play);
                        final int i8 = 0;
                        kVar6.setItems(strArr4, new DialogInterface.OnClickListener() { // from class: com.xx.blbl.ui.fragment.j
                            @Override // android.content.DialogInterface.OnClickListener
                            public final void onClick(DialogInterface dialogInterface, int i9) {
                                switch (i8) {
                                    case 0:
                                        SettingsFragment kVar7 = kVar2;
                                        String[] strArr5 = strArr4;
                                        kVar7.session.continuationPlayType = i9;
                                        AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("continuationPlayType", i9).apply();
                                        SettingsFragment.updateSettingValue(kVar7, 1, 3, strArr5[i9]);
                                        dialogInterface.dismiss();
                                        break;
                                    default:
                                        SettingsFragment kVar8 = kVar2;
                                        String[] strArr6 = strArr4;
                                        AudioQuality audioQuality = AudioQuality.Q192K;
                                        int code = audioQuality.getCode();
                                        if (i9 == 0) {
                                            code = audioQuality.getCode();
                                        } else if (i9 == 1) {
                                            code = AudioQuality.Q132K.getCode();
                                        } else if (i9 == 2) {
                                            code = AudioQuality.Q64K.getCode();
                                        } else if (i9 == 3) {
                                            code = AudioQuality.DolbyAtoms.getCode();
                                        } else if (i9 == 4) {
                                            code = AudioQuality.Lossless.getCode();
                                        }
                                        AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putInt("defaultAudioTrack", code).apply();
                                        SettingsFragment.updateSettingValue(kVar8, 1, 1, strArr6[i9]);
                                        dialogInterface.dismiss();
                                        break;
                                }
                            }
                        });
                        Presentation.show(kVar6.create());
                        return;
                    case 4:
                        String[] strArr5 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar7 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar7.setTitle(com.xx.blbl.R.string.play_finish_exit_player);
                        kVar7.setItems(strArr5, new SettingsOptionPickHandler(kVar2, strArr5, 24));
                        Presentation.show(kVar7.create());
                        return;
                    case 5:
                        String[] strArr6 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar8 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar8.setTitle(com.xx.blbl.R.string.show_re_ff);
                        kVar8.setItems(strArr6, new SettingsOptionPickHandler(kVar2, strArr6, 15));
                        Presentation.show(kVar8.create());
                        return;
                    case 6:
                        String[] strArr7 = {VideoCodecEnum.AVC.getShowName(), VideoCodecEnum.HEVC.getShowName(), VideoCodecEnum.AV1.getShowName()};
                        androidx.appcompat.app.AlertDialog.Builder kVar9 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar9.setTitle(com.xx.blbl.R.string.video_codec);
                        kVar9.setItems(strArr7, new SettingsOptionPickHandler(kVar2, strArr7, 16));
                        Presentation.show(kVar9.create());
                        return;
                    case 7:
                        String[] strArr8 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar10 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar10.setTitle(com.xx.blbl.R.string.show_subtitle_default);
                        kVar10.setItems(strArr8, new SettingsOptionPickHandler(kVar2, strArr8, 17));
                        Presentation.show(kVar10.create());
                        return;
                    case 8:
                        String[] strArr9 = {"35", "36", "37", "38", "39", "40", "41", "42", "43", "44", "45", "46", "47", "48", "49", "50", "51", "52", "53", "54", "55", "56", "57", "58", "59", "60"};
                        androidx.appcompat.app.AlertDialog.Builder kVar11 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar11.setTitle(com.xx.blbl.R.string.subtitle_text_size);
                        kVar11.setItems(strArr9, new SettingsOptionPickHandler(strArr9, kVar2, 18));
                        Presentation.show(kVar11.create());
                        return;
                    case 9:
                        String[] strArr10 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar12 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar12.setTitle(com.xx.blbl.R.string.show_debug);
                        kVar12.setItems(strArr10, new SettingsOptionPickHandler(kVar2, strArr10, 19));
                        Presentation.show(kVar12.create());
                        return;
                    case 10:
                        String[] strArr11 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar13 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar13.setTitle(com.xx.blbl.R.string.show_video_detail);
                        kVar13.setItems(strArr11, new SettingsOptionPickHandler(kVar2, strArr11, 20));
                        Presentation.show(kVar13.create());
                        return;
                    case 11:
                        String[] strArr12 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar14 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar14.setTitle(com.xx.blbl.R.string.show_bottom_progress_bar);
                        kVar14.setItems(strArr12, new SettingsOptionPickHandler(kVar2, strArr12, 22));
                        Presentation.show(kVar14.create());
                        return;
                    case 12:
                        String[] strArr13 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar15 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar15.setTitle(com.xx.blbl.R.string.simple_key_press_tip);
                        kVar15.setItems(strArr13, new SettingsOptionPickHandler(kVar2, strArr13, 23));
                        Presentation.show(kVar15.create());
                        return;
                    case 13:
                        String[] strArr14 = {"1", "2"};
                        androidx.appcompat.app.AlertDialog.Builder kVar16 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar16.setTitle(com.xx.blbl.R.string.give_coin_number_tip);
                        kVar16.setItems(strArr14, new SettingsOptionPickHandler(kVar2, strArr14, 25));
                        Presentation.show(kVar16.create());
                        return;
                    case 14:
                        String[] strArr15 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar17 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar17.setTitle(com.xx.blbl.R.string.show_next_previous);
                        kVar17.setItems(strArr15, new SettingsOptionPickHandler(kVar2, strArr15, 26));
                        Presentation.show(kVar17.create());
                        return;
                    case 15:
                        String[] strArr16 = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder kVar18 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar18.setTitle(com.xx.blbl.R.string.show_dm_switch);
                        kVar18.setItems(strArr16, new SettingsOptionPickHandler(kVar2, strArr16, 27));
                        Presentation.show(kVar18.create());
                        return;
                    case 16:
                        String[] strArr17 = {"10", "15", "20", "25", "30", "35", "40", "45", "50", "55", "60"};
                        androidx.appcompat.app.AlertDialog.Builder kVar19 = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        kVar19.setTitle(com.xx.blbl.R.string.ff_duration);
                        kVar19.setItems(strArr17, new SettingsOptionPickHandler(strArr17, kVar2, 28));
                        Presentation.show(kVar19.create());
                        return;
                    case 17:
                        final String[] incognitoLabels = {"开", "关"};
                        androidx.appcompat.app.AlertDialog.Builder incognitoDialog = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        incognitoDialog.setTitle(com.xx.blbl.R.string.incognito_menu);
                        incognitoDialog.setItems(incognitoLabels, (dialogInterface, which) -> {
                            boolean on = which == 0;
                            com.xx.blbl.player.IncognitoPreferences.setEnabled(view.getContext(), on);
                            SettingsFragment.updateSettingValue(kVar2, 1, 17, incognitoLabels[which]);
                            dialogInterface.dismiss();
                        });
                        Presentation.show(incognitoDialog.create());
                        return;
                    case 18:
                        final String[] bufferLabels = {
                                view.getContext().getString(com.xx.blbl.R.string.buffer_preset_fast),
                                view.getContext().getString(com.xx.blbl.R.string.buffer_preset_balanced),
                                view.getContext().getString(com.xx.blbl.R.string.buffer_preset_stable)
                        };
                        final com.xx.blbl.playback.BufferPreset[] bufferValues = {
                                com.xx.blbl.playback.BufferPreset.FAST,
                                com.xx.blbl.playback.BufferPreset.BALANCED,
                                com.xx.blbl.playback.BufferPreset.STABLE
                        };
                        androidx.appcompat.app.AlertDialog.Builder bufferDialog = new androidx.appcompat.app.AlertDialog.Builder(view.getContext());
                        bufferDialog.setTitle(com.xx.blbl.R.string.buffer_preset_menu);
                        bufferDialog.setItems(bufferLabels, (dialogInterface, which) -> {
                            if (which >= 0 && which < bufferValues.length) {
                                com.xx.blbl.player.BufferPresetPreferences.save(view.getContext(), bufferValues[which]);
                                com.xx.blbl.player.BufferPresetPreferences.applyToRuntime(view.getContext());
                                SettingsFragment.updateSettingValue(kVar2, 1, 18, bufferLabels[which]);
                            }
                            dialogInterface.dismiss();
                        });
                        Presentation.show(bufferDialog.create());
                        return;
                    default:
                        return;
                }
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(Object obj) {
        ZoneModel zoneModel;
        BaseResponse baseResponse = (BaseResponse) obj;
        if (baseResponse == null || (zoneModel = (ZoneModel) baseResponse.getData()) == null) {
            return;
        }
        SettingsFragment kVar = this.fragment;
        if (kVar.deviceSettings.size() > 4) {
            ((SettingModel) kVar.deviceSettings.get(4)).setInfo(zoneModel.toString());
            SettingsAdapter jVar = kVar.settingsAdapter;
            if (jVar == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                throw null;
            }
            jVar.notifyItemChanged(4);
            if (zoneModel.getCountry().length() > 0) {
                FirebaseAnalytics.getInstance(AppController.accessor.get()).setUserProperty("country", zoneModel.getCountry());
            }
            if (zoneModel.getCity().length() > 0) {
                FirebaseAnalytics.getInstance(AppController.accessor.get()).setUserProperty("city", zoneModel.getCity());
            }
            if (zoneModel.getProvince().length() > 0) {
                FirebaseAnalytics.getInstance(AppController.accessor.get()).setUserProperty("province", zoneModel.getProvince());
            }
            if (zoneModel.getIsp().length() > 0) {
                FirebaseAnalytics.getInstance(AppController.accessor.get()).setUserProperty("isp", zoneModel.getIsp());
            }
        }
    }
}
