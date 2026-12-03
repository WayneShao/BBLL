package com.xx.blbl.ui.view;

import android.content.Context;
import android.content.ContextWrapper;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import androidx.appcompat.app.AppCompatDialog;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import com.xx.blbl.R;
import com.xx.blbl.model.user.SignOutModel;
import com.xx.blbl.model.user.UserStatModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.MainActivity;
import kotlin.Lazy;
import org.greenrobot.eventbus.EventBus;
import org.koin.java.KoinJavaComponent;

/**
 * Account dialog opened from the avatar.
 *
 * <p>Port of the shipped {@code dialog_user_info} dialog. The shipped
 * {@code m5.j} extends {@code androidx.appcompat.app.B}, the public
 * {@link AppCompatDialog}, not {@code AlertDialog}. That matters: an
 * {@code AlertDialog} owns an {@code AlertController} whose {@code onCreate}
 * can replace the content view, so the inflated {@code dialog_user_info} would
 * be lost after {@code show()}. {@code AppCompatDialog} is a plain dialog
 * window and keeps the view installed by {@code setContentView}.</p>
 *
 * <p>Same layout, session fields, follower statistics from {@code getUserStat},
 * sign-out through {@code signOut}, and the same user-space / following
 * entries as the shipped dialog.</p>
 *
 * <p>Always open it through {@link #show(Context)}. That is the single place
 * that calls {@link Presentation#show(android.app.Dialog)}, which is
 * {@code Dialog.show()} on the TV flavour and {@code Dialog.show()} plus the
 * stereo window on RayNeo. Never override {@link #show()}: it would show the
 * dialog twice.</p>
 */
public final class AccountDialog extends AppCompatDialog {

    /**
     * The two account calls the dialog makes. Production binds
     * {@link NetworkManager}; tests supply an offline implementation.
     */
    interface AccountNetwork {
        void loadStats(NetResultCallback<BaseResponse<UserStatModel>> callback);

        void signOut(NetResultCallback<BaseResponse<SignOutModel>> callback);
    }

    private static final class LiveNetwork implements AccountNetwork {
        private final NetworkManager networkManager;

        LiveNetwork(NetworkManager networkManager) {
            this.networkManager = networkManager;
        }

        @Override
        public void loadStats(NetResultCallback<BaseResponse<UserStatModel>> callback) {
            networkManager.getUserStat(callback);
        }

        @Override
        public void signOut(NetResultCallback<BaseResponse<SignOutModel>> callback) {
            networkManager.signOut(callback);
        }
    }

    private static final Lazy<com.xx.blbl.session.SessionState> SESSION =
            KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);

    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);

    private final AppCompatImageView imageAvatar;

    /**
     * Opens the dialog for the signed-in account, or does nothing while signed
     * out. The only show path, shared by the navigation rail and the "me" tab.
     */
    public static void show(Context context) {
        com.xx.blbl.session.SessionState session = SESSION.getValue();
        if (!session.isSignedIn) {
            return;
        }
        AccountDialog dialog = new AccountDialog(context, session, NETWORK.getValue());
        dialog.bindAvatar(session);
        Presentation.show(dialog);
    }

    public AccountDialog(Context context, final com.xx.blbl.session.SessionState session, final NetworkManager networkManager) {
        this(context, session, new LiveNetwork(networkManager));
    }

    AccountDialog(Context context, final com.xx.blbl.session.SessionState session, final AccountNetwork network) {
        super(context, R.style.DialogTheme);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        View content = LayoutInflater.from(getContext()).inflate(R.layout.dialog_user_info, null);
        this.imageAvatar =
                (AppCompatImageView) content.findViewById(R.id.image_avatar);
        AppCompatTextView textName =
                (AppCompatTextView) content.findViewById(R.id.text_name);
        AppCompatTextView textVip =
                (AppCompatTextView) content.findViewById(R.id.text_vip);
        AppCompatTextView textLevel =
                (AppCompatTextView) content.findViewById(R.id.text_level);
        AppCompatTextView textCoin =
                (AppCompatTextView) content.findViewById(R.id.text_coin);
        final AppCompatTextView textFollowing =
                (AppCompatTextView) content.findViewById(R.id.text_following);
        final AppCompatTextView textFollower =
                (AppCompatTextView) content.findViewById(R.id.text_follower);
        final AppCompatTextView textDynamic =
                (AppCompatTextView) content.findViewById(R.id.text_dynamic);
        AppCompatTextView buttonSignOut =
                (AppCompatTextView) content.findViewById(R.id.button_sign_out);
        AppCompatTextView buttonMySpace =
                (AppCompatTextView) content.findViewById(R.id.button_view_space);

        setContentView(content);
        textName.setText(session.nickname);
        textVip.setText(session.vipLabel);
        textLevel.setText(getContext().getString(R.string.level_, session.userLevel));
        textCoin.setText(getContext().getString(R.string.coin_number_, session.coinBalance));

        buttonSignOut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                network.signOut(new NetResultCallback<BaseResponse<SignOutModel>>() {
                    @Override
                    public void onFailure(Throwable th) {
                        MainActivity activity = activityOf(getContext());
                        if (activity != null && !activity.isFinishing()) {
                            InAppToast.show(activity, String.valueOf(th), 0);
                        }
                    }

                    @Override
                    public void onResponse(BaseResponse<SignOutModel> response) {
                        if (response != null && response.getCode() == 0) {
                            session.clearSession();
                            EventBus.getDefault().post("signOut");
                            EventBus.getDefault().post("updateUserInfo");
                            dismiss();
                        }
                    }
                });
            }
        });
        buttonMySpace.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dismiss();
                openUserSpace(getContext(), String.valueOf(session.userMid), session.nickname, session.avatarUrl);
            }
        });
        textFollowing.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dismiss();
                openFollowList(getContext(), 0, String.valueOf(session.userMid));
            }
        });
        textFollower.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dismiss();
                openFollowList(getContext(), 1, String.valueOf(session.userMid));
            }
        });

        network.loadStats(new NetResultCallback<BaseResponse<UserStatModel>>() {
            @Override
            public void onFailure(Throwable th) {
                // Statistics stay at the layout defaults, as shipped.
            }

            @Override
            public void onResponse(BaseResponse<UserStatModel> response) {
                UserStatModel stat = response == null ? null : response.getData();
                if (stat == null) {
                    return;
                }
                textFollowing.setText(getContext().getString(
                        R.string.following_count_, Long.valueOf(stat.getFollowing())));
                textFollower.setText(getContext().getString(
                        R.string.follower_count_, Long.valueOf(stat.getFollower())));
                textDynamic.setText(getContext().getString(
                        R.string.dynamic_count_, Long.valueOf(stat.getDynamic_count())));
            }
        });
        setCanceledOnTouchOutside(true);
    }

    /**
     * Binds the account avatar. Kept out of the constructor so the dialog's
     * window and layout can be exercised without starting an image load.
     */
    private void bindAvatar(com.xx.blbl.session.SessionState session) {
        if (TextUtils.isEmpty(session.avatarUrl)) {
            AccountAvatar.loadDefault(this.imageAvatar);
        } else {
            AccountAvatar.load(session.avatarUrl, this.imageAvatar, AccountAvatar.SIZE_DIALOG);
        }
    }

    /** Walks out of dialog/theme wrappers to the hosting activity. */
    private static MainActivity activityOf(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof MainActivity) {
                return (MainActivity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return current instanceof MainActivity ? (MainActivity) current : null;
    }

    /** Shipped {@code C5.g.g}: open the user space page. */
    private static void openUserSpace(Context context, String mid, String name, String avatar) {
        MainActivity activity = activityOf(context);
        if (activity == null) {
            return;
        }
        com.xx.blbl.ui.fragment.detail.UserSpaceFragment fragment = new com.xx.blbl.ui.fragment.detail.UserSpaceFragment();
        Bundle bundle = new Bundle();
        bundle.putString("mid", mid);
        bundle.putString("name", name);
        bundle.putString("avatar", avatar);
        fragment.setArguments(bundle);
        activity.pushFragment(fragment, "userSpace");
    }

    /** Shipped {@code C5.g.c}: open the following ({@code type 0}) or follower list. */
    private static void openFollowList(Context context, int type, String userId) {
        MainActivity activity = activityOf(context);
        if (activity == null) {
            return;
        }
        com.xx.blbl.ui.fragment.user.UserFollowListFragment fragment = new com.xx.blbl.ui.fragment.user.UserFollowListFragment();
        Bundle bundle = new Bundle();
        bundle.putString("userId", userId);
        bundle.putInt("type", type);
        fragment.setArguments(bundle);
        activity.pushFragment(fragment, "followingFollowerUser");
    }
}
