package com.xx.blbl.ui;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.model.user.LevelInfoModel;
import com.xx.blbl.model.user.UserDetailInfoModel;
import com.xx.blbl.model.user.VipInfoModel;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class AccountProfileStateTest {
    @Test public void profileUpdatesSurviveASecondSessionWithoutClearingAbsentFields() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = context.getSharedPreferences("BLBL", Context.MODE_PRIVATE);
        prefs.edit().putInt("user_level", 3).putString("user_vip", "old label").apply();
        SessionState session = new SessionState(context);
        UserDetailInfoModel profile = new UserDetailInfoModel();
        profile.setMid(42L);
        profile.setUname("test profile");
        profile.setFace("test-avatar");
        profile.setMoney(1.25f);
        profile.setVipStatus(1);

        AccountProfileState.store(prefs, session, profile);
        assertTrue(session.isSignedIn);
        assertTrue(session.isVip);
        assertEquals(3, session.userLevel);
        assertEquals("old label", session.vipLabel);

        LevelInfoModel level = new LevelInfoModel();
        level.setCurrent_level(4);
        profile.setLevel_info(level);
        VipInfoModel vip = new VipInfoModel();
        vip.setText("new label");
        profile.setVip_label(vip);
        profile.setVipStatus(0);
        AccountProfileState.store(prefs, session, profile);
        assertFalse(session.isVip);
        SessionState reloaded = new SessionState(context);
        assertEquals(42L, reloaded.userMid);
        assertEquals("test profile", reloaded.nickname);
        assertEquals("test-avatar", reloaded.avatarUrl);
        assertEquals(1.25f, reloaded.coinBalance, 0f);
        assertEquals(4, reloaded.userLevel);
        assertEquals("new label", reloaded.vipLabel);
        assertFalse(reloaded.isSignedIn); // A cached profile alone must not prove a live login.
    }
}
