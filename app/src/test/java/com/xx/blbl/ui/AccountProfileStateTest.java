package com.xx.blbl.ui;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import c5.d;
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
        d session = new d(context);
        UserDetailInfoModel profile = new UserDetailInfoModel();
        profile.setMid(42L);
        profile.setUname("test profile");
        profile.setFace("test-avatar");
        profile.setMoney(1.25f);
        profile.setVipStatus(1);

        AccountProfileState.store(prefs, session, profile);
        assertTrue(session.a);
        assertTrue(session.b);
        assertEquals(3, session.f);
        assertEquals("old label", session.g);

        LevelInfoModel level = new LevelInfoModel();
        level.setCurrent_level(4);
        profile.setLevel_info(level);
        VipInfoModel vip = new VipInfoModel();
        vip.setText("new label");
        profile.setVip_label(vip);
        profile.setVipStatus(0);
        AccountProfileState.store(prefs, session, profile);
        assertFalse(session.b);
        d reloaded = new d(context);
        assertEquals(42L, reloaded.e);
        assertEquals("test profile", reloaded.d);
        assertEquals("test-avatar", reloaded.c);
        assertEquals(1.25f, reloaded.h, 0f);
        assertEquals(4, reloaded.f);
        assertEquals("new label", reloaded.g);
        assertFalse(reloaded.a); // A cached profile alone must not prove a live login.
    }
}
