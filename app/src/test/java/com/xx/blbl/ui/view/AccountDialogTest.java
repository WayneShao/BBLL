package com.xx.blbl.ui.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.widget.TextView;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.R;
import com.xx.blbl.model.user.SignOutModel;
import com.xx.blbl.model.user.UserStatModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/**
 * Guards the dialog's window contract: the shipped dialog extends the public
 * {@code AppCompatDialog}, not {@code AlertDialog}, and the shown window must
 * still contain the inflated {@code dialog_user_info} views.
 *
 * <p>The session and the account network are synthetic: the test never starts
 * an image load or an HTTP request.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class AccountDialogTest {

    @Test
    public void shownDialogKeepsUserInfoLayoutAndSignOutClosesIt() {
        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);

            SessionState session = new SessionState(activity);
            session.isSignedIn = true;
            session.avatarUrl = "";
            session.nickname = "synthetic user";
            session.userMid = 4242L;
            session.userLevel = 6;
            session.vipLabel = "synthetic vip";
            session.coinBalance = 12.5f;

            final List<String> calls = new ArrayList<>();
            AccountDialog.AccountNetwork network = new AccountDialog.AccountNetwork() {
                @Override
                public void loadStats(NetResultCallback<BaseResponse<UserStatModel>> callback) {
                    calls.add("stats");
                    UserStatModel stat = new UserStatModel();
                    stat.setFollowing(7L);
                    stat.setFollower(8L);
                    stat.setDynamic_count(9L);
                    BaseResponse<UserStatModel> response = new BaseResponse<>();
                    response.setCode(0);
                    response.setData(stat);
                    callback.onResponse(response);
                }

                @Override
                public void signOut(NetResultCallback<BaseResponse<SignOutModel>> callback) {
                    calls.add("signOut");
                    BaseResponse<SignOutModel> response = new BaseResponse<>();
                    response.setCode(0);
                    response.setData(new SignOutModel());
                    callback.onResponse(response);
                }
            };

            AccountDialog dialog = new AccountDialog(activity, session, network);
            dialog.show();

            assertTrue("the dialog stays visible after onCreate", dialog.isShowing());
            View decor = dialog.getWindow().getDecorView();
            assertNotNull("the avatar is in the shown window",
                    decor.findViewById(R.id.image_avatar));
            assertEquals("synthetic user",
                    ((TextView) decor.findViewById(R.id.text_name)).getText().toString());
            assertEquals("synthetic vip",
                    ((TextView) decor.findViewById(R.id.text_vip)).getText().toString());
            assertEquals(activity.getString(R.string.level_, 6),
                    ((TextView) decor.findViewById(R.id.text_level)).getText().toString());
            assertEquals(activity.getString(R.string.coin_number_, 12.5f),
                    ((TextView) decor.findViewById(R.id.text_coin)).getText().toString());
            assertEquals(activity.getString(R.string.following_count_, 7L),
                    ((TextView) decor.findViewById(R.id.text_following)).getText().toString());
            assertEquals(activity.getString(R.string.follower_count_, 8L),
                    ((TextView) decor.findViewById(R.id.text_follower)).getText().toString());
            assertEquals(activity.getString(R.string.dynamic_count_, 9L),
                    ((TextView) decor.findViewById(R.id.text_dynamic)).getText().toString());
            assertNotNull("sign out is reachable from the shown layout",
                    decor.findViewById(R.id.button_sign_out));

            assertEquals(Arrays.asList("stats"), calls);
            decor.findViewById(R.id.button_sign_out).performClick();

            assertEquals(Arrays.asList("stats", "signOut"), calls);
            assertFalse("sign out closes the dialog", dialog.isShowing());
            assertFalse("sign out clears the session", session.isSignedIn);
        }
    }
}
