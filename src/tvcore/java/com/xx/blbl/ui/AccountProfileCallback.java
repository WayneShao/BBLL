package com.xx.blbl.ui;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import com.microsoft.appcenter.AppCenter;
import com.xx.blbl.model.favorite.FavoriteFolderModel;
import com.xx.blbl.model.user.UserDetailInfoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.FavoriteFoldersWrapper;
import com.xx.blbl.ui.view.InAppToast;
import java.util.List;
import kotlin.jvm.internal.Intrinsics;
import org.greenrobot.eventbus.EventBus;

final class AccountProfileCallback implements NetResultCallback<BaseResponse<UserDetailInfoModel>> {
    private final MainActivity activity;

    AccountProfileCallback(MainActivity activity) {
        this.activity = activity;
    }

    @Override
    public void onFailure(Throwable error) {
        if (!activity.isFinishing()) {
            InAppToast.show(activity, String.valueOf(error == null ? null : error.getMessage()), 0);
        }
    }

    @Override
    public void onResponse(BaseResponse<UserDetailInfoModel> response) {
        UserDetailInfoModel profile = response == null ? null : response.getData();
        if (profile == null) {
            return;
        }

        NetworkManager network = activity.networkManager.getValue();
        if (profile.getWbi_img() != null) {
            network.setWbiInfo(profile.getWbi_img());
        }
        com.xx.blbl.session.SessionState session = activity.getSession();
        if (!profile.isLogin()) {
            InAppToast.show(activity, response.getMessage(), 0);
            session.clearSession();
            EventBus.getDefault().post("signOut");
            return;
        }

        SharedPreferences preferences = activity.getSharedPreferences("BLBL", Context.MODE_PRIVATE);
        AccountProfileState.store(preferences, session, profile);

        String userId = Long.toString(session.userMid);
        FirebaseAnalytics.getInstance(activity.getApplication()).setUserId(userId);
        FirebaseCrashlytics.getInstance().setUserId(userId);
        AppCenter.setUserId(userId);

        EventBus.getDefault().post("updateUserInfo");
        network.getMainPage();
        network.getFavoriteFolders(session.userMid, new FavoriteFoldersCallback(session, preferences));
        if (activity.leftTabView == null) {
            Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
        }
        activity.leftTabView.refreshAvatar();
    }

    private static final class FavoriteFoldersCallback implements NetResultCallback<BaseResponse<FavoriteFoldersWrapper>> {
        private final com.xx.blbl.session.SessionState session;
        private final SharedPreferences preferences;

        FavoriteFoldersCallback(com.xx.blbl.session.SessionState session, SharedPreferences preferences) {
            this.session = session;
            this.preferences = preferences;
        }

        @Override
        public void onResponse(BaseResponse<FavoriteFoldersWrapper> response) {
            FavoriteFoldersWrapper folders = response == null ? null : response.getData();
            List<FavoriteFolderModel> list = folders == null ? null : folders.getList();
            if (list != null && !list.isEmpty()) {
                session.defaultFavoriteId = list.get(0).getId();
                preferences.edit().putLong("defaultFavoriteId", session.defaultFavoriteId).apply();
            }
        }

        @Override
        public void onFailure(Throwable error) {
            // The profile remains usable when the folder request fails.
        }
    }
}
