package com.xx.blbl.ui;

import android.content.SharedPreferences;
import c5.d;
import com.xx.blbl.model.user.LevelInfoModel;
import com.xx.blbl.model.user.UserDetailInfoModel;
import com.xx.blbl.model.user.VipInfoModel;
import java.util.Objects;

final class AccountProfileState {
    private AccountProfileState() {}

    /** Store a server-confirmed login. An omitted level or VIP label leaves the previous value intact. */
    static void store(SharedPreferences prefs, d session, UserDetailInfoModel profile) {
        session.a = true;
        prefs.edit().putLong("user_mid", profile.getMid()).apply();
        prefs.edit().putString("nickname", Objects.requireNonNull(profile.getUname(), "value")).apply();
        prefs.edit().putString("avatar", Objects.requireNonNull(profile.getFace(), "value")).apply();
        LevelInfoModel level = profile.getLevel_info();
        if (level != null) prefs.edit().putInt("user_level", level.getCurrent_level()).apply();
        VipInfoModel vip = profile.getVip_label();
        if (vip != null) prefs.edit().putString("user_vip", Objects.requireNonNull(vip.getText(), "value")).apply();
        prefs.edit().putFloat("coinMoney", profile.getMoney()).apply();

        session.e = profile.getMid();
        session.d = profile.getUname();
        session.c = profile.getFace();
        if (level != null) session.f = level.getCurrent_level();
        if (vip != null) session.g = vip.getText();
        session.b = profile.getVipStatus() == 1;
        session.h = profile.getMoney();
    }
}
