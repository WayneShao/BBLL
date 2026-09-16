package com.xx.blbl.focus.tests;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.ListView;
import com.xx.blbl.rayneo.RayNeoRuntime;
import com.xx.blbl.rayneo.RayNeoSettings;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowViewRootImpl;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1280dp-h480dp-land-mdpi",
        instrumentedPackages={"com.xx.blbl.rayneo"}, shadows=ModePersistenceTest.RayNeoDevice.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class ModePersistenceTest {
    Activity activity;
    @Implements(value=RayNeoRuntime.class, isInAndroidSdk=false)
    public static class RayNeoDevice {
        @Implementation protected static boolean enabled(Context context) { return true; }
    }

    private void openActivity() {
        activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        Button content = new Button(activity); content.setText("Main content"); activity.setContentView(content);
        RayNeoRuntime.installMain(activity);
        View decor = activity.getWindow().getDecorView();
        Object root = ReflectionHelpers.callInstanceMethod(decor, "getViewRootImpl");
        ShadowViewRootImpl shadow = org.robolectric.shadow.api.Shadow.extract(root);
        shadow.callWindowFocusChanged(true);
        ShadowLooper.idleMainLooper();
        // The old runtime may already have opened its chooser during this focus/layout pass.
        AlertDialog automatic = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue("launch/resume/layout must not open mode chooser", automatic == null || !automatic.isShowing());
        assertTrue("real window focus precondition", decor.hasWindowFocus());
        activity.getWindow().getCallback().onWindowFocusChanged(true);
        Object state = decor.getTag(0x7e00bb01);
        ((ViewTreeObserver.OnGlobalLayoutListener) state).onGlobalLayout();
        ShadowLooper.idleMainLooper();
    }
    private void assertNoModeDialog() {
        AlertDialog latest = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue("launch/resume/layout must not open mode chooser", latest == null || !latest.isShowing());
    }
    private void assertInputMode(boolean expected) {
        Object state = activity.getWindow().getDecorView().getTag(0x7e00bb01);
        Object input = ReflectionHelpers.getField(state, "input");
        assertEquals(expected, (boolean) ReflectionHelpers.getField(input, "television"));
    }
    private void closeActivity() {
        if (activity == null) return;
        RayNeoRuntime.destroyMain(activity); activity.finish(); activity = null;
    }
    @After public void cleanup() {
        AlertDialog latest = ShadowAlertDialog.getLatestAlertDialog();
        if (latest != null) latest.dismiss();
        closeActivity(); ShadowLooper.idleMainLooper();
    }

    @Test public void launchKeepsMouseWithoutDialog() {
        Context app = org.robolectric.RuntimeEnvironment.getApplication();
        RayNeoSettings.television(app, false);
        openActivity(); assertNoModeDialog(); assertInputMode(false);
        RayNeoRuntime.pause(activity, true); RayNeoRuntime.pause(activity, false);
        activity.getWindow().getCallback().onWindowFocusChanged(true);
        assertNoModeDialog(); assertInputMode(false);
        closeActivity(); openActivity(); assertNoModeDialog(); assertInputMode(false);
    }
    @Test public void launchKeepsNavigationWithoutDialog() {
        RayNeoSettings.television(org.robolectric.RuntimeEnvironment.getApplication(), true);
        openActivity(); assertNoModeDialog(); assertInputMode(true);
        closeActivity(); openActivity(); assertNoModeDialog(); assertInputMode(true);
    }
    @Test public void firstInstallDefaultsToNavigationWithoutWritingOverPreferences() {
        Context app = org.robolectric.RuntimeEnvironment.getApplication();
        app.getSharedPreferences("rayneo_adaptation", 0).edit().remove("television").commit();
        assertTrue(RayNeoSettings.television(app));
        openActivity(); assertNoModeDialog(); assertInputMode(true);
        assertFalse(app.getSharedPreferences("rayneo_adaptation", 0).contains("television"));
    }
    @Test public void explicitSettingsChoiceSurvivesRecreationAndCancelKeepsValue() {
        RayNeoSettings.television(org.robolectric.RuntimeEnvironment.getApplication(), false);
        openActivity();
        AlertDialog automatic = ShadowAlertDialog.getLatestAlertDialog();
        if (automatic != null) automatic.dismiss();
        for (int choice : new int[]{1, 0}) {
            RayNeoSettings.show(activity); ShadowLooper.idleMainLooper();
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(dialog.isShowing());
            ListView list = dialog.getListView();
            list.performItemClick(list.getChildAt(choice), choice, list.getItemIdAtPosition(choice));
            assertFalse(dialog.isShowing());
            assertEquals(choice == 1, RayNeoSettings.television(activity));
            closeActivity(); openActivity(); assertNoModeDialog(); assertInputMode(choice == 1);
            RayNeoSettings.show(activity); ShadowLooper.idleMainLooper();
            ShadowAlertDialog.getLatestAlertDialog().cancel();
            assertEquals(choice == 1, RayNeoSettings.television(activity));
        }
    }
}
